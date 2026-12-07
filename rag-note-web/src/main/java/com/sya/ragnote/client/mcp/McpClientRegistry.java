package com.sya.ragnote.client.mcp;

import com.sya.ragnote.enums.result.ResearchResultEnum;
import com.sya.ragnote.exception.ServiceSystemException;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.mcp.client.DefaultMcpClient;
import dev.langchain4j.mcp.client.McpClient;
import dev.langchain4j.mcp.client.transport.http.StreamableHttpMcpTransport;
import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.time.Duration;
import java.util.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/** 每个平台复用一个客户端；每轮研究持有独立的工具目录，模型无法跨目录调用。 */
@Slf4j
@Component
@EnableConfigurationProperties(McpProperties.class)
public class McpClientRegistry {
    private final McpProperties properties;
    private final Map<String, McpClient> clients = new HashMap<>();

    public McpClientRegistry(McpProperties properties) {
        this.properties = properties;
    }

    public record Binding(String providerId, String remoteName, ToolSpecification specification, McpClient client) {}

    public record Execution(String text, boolean failed) {}

    public record Catalog(List<Binding> bindings, List<String> unavailableProviders) {}

    public Catalog discover(List<String> providerIds) {
        if (providerIds == null || providerIds.isEmpty()) return new Catalog(List.of(), List.of());
        if (!properties.isEnabled() || providerIds.size() > 2) {
            throw new ServiceSystemException(ResearchResultEnum.MCP_PROVIDER_UNAVAILABLE);
        }
        var bindings = new ArrayList<Binding>();
        var unavailable = new ArrayList<String>();
        var aliases = new HashSet<>(List.of("searchNotes", "readWeb"));
        for (String id : new LinkedHashSet<>(providerIds)) {
            var provider = properties.getProviders().get(id);
            if (provider == null || !provider.isEnabled()) {
                throw new ServiceSystemException(ResearchResultEnum.MCP_PROVIDER_UNAVAILABLE);
            }
            for (String alias : provider.getTools().keySet()) {
                if (!alias.matches("[a-zA-Z][a-zA-Z0-9_]{0,63}") || !aliases.add(alias)) {
                    throw new ServiceSystemException(ResearchResultEnum.MCP_PROVIDER_UNAVAILABLE);
                }
            }
            var platformBindings = new ArrayList<Binding>();
            try {
                var client = client(id, provider);
                // 工具参数 schema 来自服务端，平台仅维护允许使用的名称和本地别名。
                var discovered = client.listTools();
                for (var entry : provider.getTools().entrySet()) {
                    var remote = discovered.stream().filter(tool -> tool.name().equals(entry.getValue()))
                            .findFirst().orElseThrow();
                    var specification = ToolSpecification.builder().name(entry.getKey())
                            .description(remote.description()).parameters(remote.parameters()).build();
                    platformBindings.add(new Binding(id, entry.getValue(), specification, client));
                }
                bindings.addAll(platformBindings);
            } catch (RuntimeException failure) {
                // 仅记录平台和异常类型，远端异常可能包含凭证或响应正文。
                log.warn("MCP discovery failed provider={} failureType={}", id, failure.getClass().getSimpleName());
                unavailable.add(id);
            }
        }
        return new Catalog(List.copyOf(bindings), List.copyOf(unavailable));
    }

    private synchronized McpClient client(String id, McpProperties.Provider provider) {
        var existing = clients.get(id);
        if (existing != null) return existing;
        // 仅允许部署配置中的 HTTP(S) 地址，关闭重定向，防止凭证跟随跳转。
        var uri = URI.create(provider.getEndpoint());
        if (!Set.of("http", "https").contains(uri.getScheme()) || uri.getHost() == null
                || uri.getUserInfo() != null || uri.getFragment() != null) {
            throw new ServiceSystemException(ResearchResultEnum.MCP_PROVIDER_UNAVAILABLE);
        }
        var headers = provider.getBearerToken() == null || provider.getBearerToken().isBlank()
                ? Map.<String, String>of() : Map.of("Authorization", "Bearer " + provider.getBearerToken());
        var timeout = Duration.ofSeconds(provider.getTimeoutSeconds());
        var transport = StreamableHttpMcpTransport.builder().url(uri.toString())
                .customHeaders(headers).timeout(timeout).followRedirects(false).build();
        try {
            var client = new DefaultMcpClient.Builder().key(id).transport(transport)
                    .initializationTimeout(timeout).toolExecutionTimeout(timeout).cacheToolList(false).build();
            clients.put(id, client);
            return client;
        } catch (RuntimeException failure) {
            try {
                transport.close();
            } catch (Exception closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    public Execution execute(Binding binding, ToolExecutionRequest request) {
        try {
            // 模型调用别名，远端收到自身工具名，客户端保留本轮原始调用 ID。
            var result = binding.client().executeTool(ToolExecutionRequest.builder()
                    .id(request.id()).name(binding.remoteName()).arguments(request.arguments()).build());
            String text = result.resultText();
            if (text == null || text.length() > 16000) {
                throw new ServiceSystemException(ResearchResultEnum.MCP_RESULT_TOO_LARGE);
            }
            return new Execution(text, result.isError());
        } catch (ServiceSystemException failure) {
            throw failure;
        } catch (RuntimeException failure) {
            throw new ServiceSystemException(ResearchResultEnum.MCP_TOOL_FAILED, failure);
        }
    }

    @PreDestroy
    synchronized void close() {
        for (var client : clients.values()) {
            try {
                client.close();
            } catch (Exception failure) {
                log.warn("MCP close failed failureType={}", failure.getClass().getSimpleName());
            }
        }
        clients.clear();
    }
}

package com.sya.ragnote.client.mcp;

import com.sun.net.httpserver.HttpServer;
import com.sya.ragnote.exception.ServiceSystemException;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

/** 使用本机临时端口验证 HTTP 协议，不访问真实平台、模型或数据库。 */
class McpClientRegistryTest {
    @Test
    void discoversAndRoutesSameRemoteToolAcrossTwoProviders() throws Exception {
        var calls = new AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var json = JsonMapper.builder().build();
        server.createContext("/mcp", exchange -> {
            var request = json.readTree(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            if (!request.has("id")) {
                exchange.sendResponseHeaders(202, -1);
                exchange.close();
                return;
            }
            String result = switch (request.path("method").asString("")) {
                case "initialize" -> """
                    {"protocolVersion":"2025-06-18","capabilities":{"tools":{}},"serverInfo":{"name":"fixture","version":"1"}}
                    """;
                case "tools/list" -> """
                    {"tools":[{"name":"search","description":"search documents",
                    "inputSchema":{"type":"object","properties":{"query":{"type":"string"}},"required":["query"]}}]}
                    """;
                case "tools/call" -> {
                    assertEquals("search", request.path("params").path("name").asString(""));
                    calls.incrementAndGet();
                    yield "{\"content\":[{\"type\":\"text\",\"text\":\"found\"}],\"isError\":false}";
                }
                default -> "{}";
            };
            byte[] response = ("{\"jsonrpc\":\"2.0\",\"id\":" + request.get("id") + ",\"result\":" + result + "}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        var config = new McpProperties();
        config.setEnabled(true);
        String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/mcp";
        for (String id : List.of("spring", "java")) {
            var provider = new McpProperties.Provider();
            provider.setEnabled(true);
            provider.setEndpoint(endpoint);
            provider.getTools().put(id + "_search", "search");
            config.getProviders().put(id, provider);
        }
        var registry = new McpClientRegistry(config);
        try {
            var catalog = registry.discover(List.of("spring", "java"));
            assertTrue(catalog.unavailableProviders().isEmpty());
            assertEquals(List.of("spring_search", "java_search"), catalog.bindings().stream()
                    .map(binding -> binding.specification().name()).toList());
            for (var binding : catalog.bindings()) {
                var result = registry.execute(binding, ToolExecutionRequest.builder()
                        .id("call-" + binding.providerId()).name(binding.specification().name())
                        .arguments("{\"query\":\"transactions\"}").build());
                assertFalse(result.failed());
                assertTrue(result.text().contains("found"));
            }
            assertEquals(2, calls.get());
            var broken = new McpProperties.Provider();
            broken.setEnabled(true);
            broken.setEndpoint("file:///unavailable");
            broken.getTools().put("broken_search", "search");
            config.getProviders().put("broken", broken);
            var partial = registry.discover(List.of("spring", "broken"));
            assertEquals(1, partial.bindings().size());
            assertEquals(List.of("broken"), partial.unavailableProviders());
        } finally {
            registry.close();
            server.stop(0);
        }
    }

    @Test
    void rejectsDisabledAndUnknownProvidersBeforeConnecting() {
        var config = new McpProperties();
        var registry = new McpClientRegistry(config);
        assertTrue(registry.discover(List.of()).bindings().isEmpty());
        assertThrows(ServiceSystemException.class, () -> registry.discover(List.of("unknown")));
        config.setEnabled(true);
        assertThrows(ServiceSystemException.class, () -> registry.discover(List.of("unknown")));
    }
}

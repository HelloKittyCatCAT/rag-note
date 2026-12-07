package com.sya.ragnote.client.mcp;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** 地址和凭证由部署方配置；请求和模型只能选择平台 ID。 */
@Getter
@Setter
@Validated
@ConfigurationProperties("rag.mcp")
public class McpProperties {
    private boolean enabled;
    @Valid private Map<String, Provider> providers = new LinkedHashMap<>();

    @Getter
    @Setter
    public static class Provider {
        private boolean enabled;
        private String endpoint;
        private String bearerToken;
        @Min(1) @Max(10) private int timeoutSeconds = 5;
        /** 本地唯一别名 -> 远端 tools/list 中的名称。只配置审核过的只读工具。 */
        @NotNull private Map<String, String> tools = new LinkedHashMap<>();
    }
}

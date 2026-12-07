package com.sya.ragnote.config;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties("rag.redis-lock")
public class RedisLockProperties {
    /** 单机 Redis 地址。生产环境可用 rediss:// 开启 TLS。 */
    @NotBlank @Pattern(regexp = "rediss?://[^\\s]+")
    private String address = "redis://127.0.0.1:6379";
    private String username;
    private String password;
    @Min(0) @Max(15) private int database = 0;
    /** 获取锁的最长等待时间，毫秒。 */
    @Min(0) @Max(10000) private long waitMillis = 2000;
    /** 未指定固定租期，Redisson 定期续期，客户端失联后此毫秒数内锁过期。 */
    @Min(10000) @Max(300000) private long watchdogMillis = 30000;
}

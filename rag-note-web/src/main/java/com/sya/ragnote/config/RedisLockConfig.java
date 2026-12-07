package com.sya.ragnote.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(RedisLockProperties.class)
public class RedisLockConfig {
    @Bean(destroyMethod = "shutdown")
    RedissonClient redissonClient(RedisLockProperties properties) {
        var config = new Config();
        config.setThreads(2).setNettyThreads(2).setLockWatchdogTimeout(properties.getWatchdogMillis());
        var server = config.useSingleServer().setAddress(properties.getAddress())
                .setDatabase(properties.getDatabase()).setConnectionMinimumIdleSize(1)
                .setConnectionPoolSize(8).setSubscriptionConnectionMinimumIdleSize(1)
                .setSubscriptionConnectionPoolSize(4).setConnectTimeout(3000).setTimeout(3000);
        if (properties.getUsername() != null && !properties.getUsername().isBlank()) {
            server.setUsername(properties.getUsername());
        }
        if (properties.getPassword() != null && !properties.getPassword().isBlank()) {
            server.setPassword(properties.getPassword());
        }
        return Redisson.create(config);
    }
}

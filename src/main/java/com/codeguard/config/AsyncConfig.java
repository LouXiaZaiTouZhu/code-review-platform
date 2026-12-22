package com.codeguard.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean("scanExecutor")
    public Executor scanExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);       // 常驻线程数
        executor.setMaxPoolSize(4);        // 最多扩展到几个线程
        executor.setQueueCapacity(50);     // 排队上限
        executor.setThreadNamePrefix("scan-"); // 线程名前缀，日志里好认
        executor.initialize();
        return executor;
    }
}

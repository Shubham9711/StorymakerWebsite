package com.storymaker.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Async and scheduling configuration.
 *
 * Why a custom Executor (not the default SimpleAsyncTaskExecutor)?
 * Spring's default @Async executor creates a NEW thread for every task — no thread reuse.
 * Under load (many concurrent story generation requests) this means unbounded thread
 * creation, which exhausts OS resources.
 *
 * ThreadPoolTaskExecutor gives us:
 * - corePoolSize: always-running threads (ready instantly, no startup cost)
 * - maxPoolSize: burst capacity (threads created only when queue fills up)
 * - queueCapacity: backpressure buffer before rejecting requests
 * - ThreadNamePrefix: makes AI generation threads identifiable in logs and thread dumps
 *
 * Why separate from the default executor?
 * The bean name "aiTaskExecutor" is used in @Async("aiTaskExecutor") — only
 * AI generation tasks run on this pool. Other @Async tasks use Spring's default.
 * This prevents story generation from starving other async operations.
 *
 * @EnableScheduling activates @Scheduled on the VideoPollingScheduler.
 */
@Configuration
@EnableScheduling
public class AsyncConfig {

    @Bean(name = "aiTaskExecutor")
    public Executor aiTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();

        // 4 core threads — always warm for immediate AI request handling
        executor.setCorePoolSize(4);

        // Up to 10 threads during bursts (each thread blocks on HTTP call to Python)
        executor.setMaxPoolSize(10);

        // Buffer up to 50 requests before rejecting — prevents runaway memory usage
        executor.setQueueCapacity(50);

        executor.setThreadNamePrefix("ai-gen-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}

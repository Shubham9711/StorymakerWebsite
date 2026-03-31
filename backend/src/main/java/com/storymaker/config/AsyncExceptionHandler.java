package com.storymaker.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;

import java.lang.reflect.Method;

/**
 * Handles uncaught exceptions from @Async methods that return void.
 *
 * WHY this is critical:
 * When an @Async method returns void (like our generateStoryAsync), Spring wraps
 * it in a Future internally. If an exception escapes that Future uncaught,
 * it is silently swallowed by default — no log, no alert, no error state set on
 * the entity. The story or video just stays stuck at PENDING/PROCESSING forever.
 *
 * Our async methods already catch all exceptions in try-catch and write FAILED
 * status to the DB. This handler is the final safety net: if somehow an exception
 * escapes (e.g. an OOM error, a framework bug), it gets logged at ERROR level
 * so we know about it rather than silently losing it.
 *
 * This class implements AsyncConfigurer (not just @Bean) so Spring wires it
 * as the default handler for ALL @Async methods in the application.
 */
@Configuration
@Slf4j
public class AsyncExceptionHandler implements AsyncConfigurer {

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (Throwable ex, Method method, Object... params) ->
            log.error(
                "Uncaught exception in @Async method '{}.{}' with params {}: {}",
                method.getDeclaringClass().getSimpleName(),
                method.getName(),
                params,
                ex.getMessage(),
                ex
            );
    }
}

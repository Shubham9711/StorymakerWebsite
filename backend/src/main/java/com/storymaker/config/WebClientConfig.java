package com.storymaker.config;

import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * WebClient configuration for calling the Python AI service.
 *
 * Why WebClient (not RestTemplate)?
 * RestTemplate is in maintenance mode since Spring 5. WebClient supports both
 * blocking (block()) and reactive (Mono/Flux) usage. We use it in blocking mode
 * inside @Async methods — this gives us the non-blocking HTTP transport (Netty)
 * without needing to go fully reactive in the service layer.
 *
 * Timeout configuration:
 * - connectTimeout (5s): How long to wait for TCP handshake with the AI service.
 *   If the AI service is down/unreachable, we fail fast.
 * - responseTimeout (120s): Video generation can take up to 2 minutes (dummy: ~8s).
 *   This is set high to accommodate that. Story generation is much faster (~2-5s).
 *
 * The X-Internal-Secret header is added to EVERY request via a default header.
 * This is the shared secret that authenticates Spring Boot to the Python service.
 * Adding it as a default header here means AiServiceClient never has to remember to add it.
 */
@Configuration
@Slf4j
public class WebClientConfig {

    @Value("${app.ai-service.base-url}")
    private String aiServiceBaseUrl;

    @Value("${app.ai-service.secret}")
    private String aiServiceSecret;

    @Bean(name = "aiWebClient")
    public WebClient aiWebClient() {
        // Configure Netty HTTP client with fine-grained timeout control
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 5_000)
                .responseTimeout(Duration.ofSeconds(120))
                .doOnConnected(conn -> conn
                        .addHandlerLast(new ReadTimeoutHandler(120, TimeUnit.SECONDS))
                        .addHandlerLast(new WriteTimeoutHandler(10, TimeUnit.SECONDS))
                );

        return WebClient.builder()
                .baseUrl(aiServiceBaseUrl)
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                // The shared secret authenticates every request to the AI service
                .defaultHeader("X-Internal-Secret", aiServiceSecret)
                .defaultHeader("Content-Type", "application/json")
                // Log all outbound AI service requests at DEBUG level
                .filter(logRequest())
                .build();
    }

    /**
     * Logs each outbound request to the AI service.
     * Only active at DEBUG level — no performance impact in production.
     */
    private ExchangeFilterFunction logRequest() {
        return ExchangeFilterFunction.ofRequestProcessor(request -> {
            log.debug("AI Service Request: {} {}", request.method(), request.url());
            return Mono.just(request);
        });
    }
}

package com.storymaker.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * OpenAPI / Swagger configuration.
 *
 * @SecurityScheme declares the JWT bearer scheme at the global level.
 * Individual controllers reference it via @SecurityRequirement(name = "bearerAuth").
 * This gives the Swagger UI a single "Authorize" button that injects the JWT
 * into all subsequent API calls — essential for testing protected endpoints.
 */
@Configuration
@SecurityScheme(
    name = "bearerAuth",
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT",
    description = "Paste your JWT access token here (from POST /api/v1/auth/login)"
)
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("StoryMaker API")
                        .version("1.0.0")
                        .description(
                                "REST API for the StoryMaker AI Story & Video Generation Platform. " +
                                "Authenticate via POST /api/v1/auth/login, then use the returned " +
                                "accessToken in the Authorize button above."
                        )
                        .contact(new Contact()
                                .name("StoryMaker Dev Team")
                                .email("dev@storymaker.local")
                        )
                )
                .servers(List.of(
                        new Server().url("http://localhost:8080").description("Local development"),
                        new Server().url("http://localhost:4200").description("Via Nginx proxy")
                ));
    }
}

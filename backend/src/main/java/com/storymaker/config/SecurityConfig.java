package com.storymaker.config;

import com.storymaker.security.JwtAuthFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Spring Security configuration — the single most security-critical file in the backend.
 *
 * Key decisions:
 *
 * 1. STATELESS session management.
 *    We tell Spring Security: never create or use an HttpSession. Every request must be
 *    authenticated via JWT. This means the backend is horizontally scalable with zero
 *    session synchronization between instances.
 *
 * 2. CSRF protection is DISABLED.
 *    CSRF attacks exploit session cookies. Since we use JWT in the Authorization header
 *    (not cookies), CSRF is not applicable. Disabling it is correct and removes
 *    unnecessary complexity. If we ever move to cookie-based auth, we MUST re-enable it.
 *
 * 3. CORS is strictly configured.
 *    Only requests from the Angular origin are allowed. The allowed origin is injected
 *    from application.yml (set via FRONTEND_ORIGIN env var), not hardcoded.
 *
 * 4. @EnableMethodSecurity enables @PreAuthorize("hasRole('ADMIN')") on controller methods.
 *    This is our SECOND layer of RBAC — the first is the URL pattern matcher below,
 *    the second is method-level. Defense in depth.
 *
 * 5. JwtAuthFilter runs BEFORE UsernamePasswordAuthenticationFilter.
 *    The standard filter handles form-based login (not used here). Our filter intercepts
 *    first and populates the SecurityContext from the JWT.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity               // Enables @PreAuthorize, @PostAuthorize
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final UserDetailsService userDetailsService;

    @Value("${app.cors.allowed-origin}")
    private String allowedOrigin;

    /**
     * The main security filter chain — defines what requires auth, what is public,
     * and how authentication is enforced.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // CORS — use our CorsConfigurationSource bean defined below
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))

            // CSRF — disabled because we use stateless JWT (see class JavaDoc)
            .csrf(AbstractHttpConfigurer::disable)

            // Authorization rules — order matters: more specific rules FIRST
            .authorizeHttpRequests(auth -> auth
                // Public endpoints — no token required
                .requestMatchers(
                    "/api/v1/auth/**",          // Register, login, refresh
                    "/api/v1/health",           // Health check (for load balancers)
                    "/v3/api-docs/**",          // OpenAPI spec
                    "/swagger-ui/**",           // Swagger UI
                    "/swagger-ui.html",
                    "/actuator/health"          // Spring Boot health endpoint
                ).permitAll()

                // Admin-only endpoints — ROLE_ADMIN required at URL level
                // (Also enforced at method level with @PreAuthorize for defense-in-depth)
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")

                // Everything else requires a valid JWT
                .anyRequest().authenticated()
            )

            // 401 for unauthenticated, 403 for authenticated-but-unauthorized.
            // Without this, Spring Security 6 returns 403 for both (no httpBasic/formLogin = no default entry point).
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) ->
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized"))
            )

            // Session management — STATELESS means no server-side session
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )

            // Wire our DaoAuthenticationProvider (BCrypt + UserDetailsService)
            .authenticationProvider(authenticationProvider())

            // Our JWT filter runs before the default username/password filter
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * CORS policy — strictly controls which origins, methods, and headers are allowed.
     *
     * Why not use @CrossOrigin on controllers?
     * Centralized CORS config is applied to ALL endpoints including error responses.
     * @CrossOrigin is per-controller and can be accidentally omitted.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // Only the Angular frontend is allowed to call us
        config.setAllowedOrigins(List.of(allowedOrigin));

        // Allow the HTTP methods our API uses
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));

        // Required headers — Authorization carries the JWT, Content-Type is for JSON bodies
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));

        // Expose Authorization header so Angular interceptors can read it
        config.setExposedHeaders(List.of("Authorization"));

        // Allow cookies (needed if we ever use HttpOnly cookie for refresh tokens)
        config.setAllowCredentials(true);

        // Cache preflight for 1 hour — reduces OPTIONS roundtrips in the browser
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    /**
     * Wires our UserDetailsService and BCrypt password encoder into Spring Security's
     * authentication mechanism. Spring Security calls this provider when we call
     * authenticationManager.authenticate() in the login endpoint.
     */
    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    /**
     * BCrypt with strength 12 (2^12 = 4096 hash rounds).
     * This is the modern recommended strength — fast enough that login doesn't feel slow
     * (~300ms per hash), slow enough to make brute-force attacks computationally infeasible.
     * Never use strength < 10 in production.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    /**
     * Exposes the AuthenticationManager bean so AuthService can call authenticate()
     * during the login flow, which in turn calls our AuthenticationProvider.
     */
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}

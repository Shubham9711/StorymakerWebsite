package com.storymaker.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * JWT Authentication Filter — intercepts every HTTP request and validates the Bearer token.
 *
 * Why OncePerRequestFilter?
 * Guarantees this filter runs exactly once per request, even in async or forward scenarios.
 * Spring MVC can dispatch internally which can trigger filters multiple times — this prevents that.
 *
 * Authentication Flow:
 * 1. Extract "Authorization: Bearer <token>" header
 * 2. Parse and validate the JWT
 * 3. Load user from DB to get current authorities/enabled status
 * 4. Set the authentication in the SecurityContext
 * 5. Pass the request down the filter chain
 *
 * Step 3 (DB lookup) is intentional: it ensures a disabled or deleted user is rejected
 * even if their token hasn't expired yet. In high-scale systems this would be cached.
 *
 * If any step fails (no header, invalid token, user not found), we simply don't set
 * the authentication — Spring Security will return 401 Unauthorized automatically.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        final String authHeader = request.getHeader("Authorization");

        // No token present — pass through (Spring Security handles the 401 if route is protected)
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        final String jwt = authHeader.substring(BEARER_PREFIX.length());

        try {
            final String userEmail = jwtService.extractEmail(jwt);

            // Only process if not already authenticated in this request context
            if (userEmail != null && SecurityContextHolder.getContext().getAuthentication() == null) {

                UserDetails userDetails = userDetailsService.loadUserByUsername(userEmail);

                if (jwtService.isTokenValid(jwt, userDetails)) {
                    // Create the authentication token and inject into the SecurityContext.
                    // This is what makes @AuthenticationPrincipal and SecurityContextHolder.getContext()
                    // work in downstream controllers and services.
                    UsernamePasswordAuthenticationToken authToken =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,
                                    null,                           // No credentials needed post-auth
                                    userDetails.getAuthorities()    // Roles from UserDetails
                            );

                    authToken.setDetails(
                            new WebAuthenticationDetailsSource().buildDetails(request)
                    );

                    SecurityContextHolder.getContext().setAuthentication(authToken);
                    log.debug("Authenticated user '{}' for request: {} {}", userEmail,
                            request.getMethod(), request.getRequestURI());
                }
            }
        } catch (Exception e) {
            // Log at DEBUG — JWT failures are expected for unauthenticated users
            log.debug("JWT authentication failed for request {} {}: {}",
                    request.getMethod(), request.getRequestURI(), e.getMessage());
        }

        filterChain.doFilter(request, response);
    }
}

package com.storymaker.service;

import com.storymaker.dto.AuthResponse;
import com.storymaker.dto.LoginRequest;
import com.storymaker.dto.RefreshTokenRequest;
import com.storymaker.dto.RegisterRequest;
import com.storymaker.entity.Role;
import com.storymaker.entity.User;
import com.storymaker.exception.ApiException;
import com.storymaker.repository.UserRepository;
import com.storymaker.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Authentication Service — orchestrates registration and login business logic.
 *
 * Why is all this in a Service (not the Controller)?
 * Controllers should only handle HTTP concerns: routing, request parsing, response shaping.
 * Business rules (duplicate check, password hashing, token generation) belong in the
 * service layer where they can be unit tested without mocking HTTP infrastructure.
 *
 * Transaction boundary: @Transactional on register() ensures that if the DB save fails
 * after the duplicate check passes (race condition), the whole operation rolls back cleanly.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final UserDetailsService userDetailsService;

    /**
     * Registers a new user account.
     *
     * Flow:
     * 1. Validate uniqueness of email and username
     * 2. Hash the password (NEVER store plaintext)
     * 3. Persist the user
     * 4. Generate and return tokens immediately (user is auto-logged in after registration)
     */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        // Check for duplicates — return specific errors so the frontend can give clear feedback
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ApiException("An account with this email already exists.", HttpStatus.CONFLICT);
        }
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new ApiException("This username is already taken.", HttpStatus.CONFLICT);
        }

        // Build and persist the new user
        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword())) // BCrypt hash
                .role(Role.ROLE_USER)   // All self-registered users get USER role
                .enabled(true)
                .build();

        User savedUser = userRepository.save(user);
        log.info("New user registered: {} ({})", savedUser.getUsername(), savedUser.getEmail());

        return buildAuthResponse(savedUser);
    }

    /**
     * Authenticates an existing user.
     *
     * Flow:
     * 1. AuthenticationManager delegates to DaoAuthenticationProvider
     * 2. Provider calls UserDetailsService.loadUserByUsername(email)
     * 3. Provider compares the BCrypt hash — throws BadCredentialsException if wrong
     * 4. On success, we load the full User and generate tokens
     *
     * We do NOT catch BadCredentialsException here — it propagates to GlobalExceptionHandler
     * which maps it to 401 with the deliberately vague "Invalid email or password" message.
     */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        // This call does the heavy lifting: loads user, verifies password, throws on failure
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
        );

        // Authentication succeeded — load user for token generation
        User user = (User) userDetailsService.loadUserByUsername(request.getEmail());
        log.info("User logged in: {} ({})", user.getUsername(), user.getEmail());

        return buildAuthResponse(user);
    }

    /**
     * Issues a new access token using a valid refresh token.
     *
     * Important: we validate the refresh token's signature and expiry, then load
     * the current user from DB. This means if the user was disabled AFTER the
     * refresh token was issued, the refresh will correctly fail.
     */
    @Transactional(readOnly = true)
    public AuthResponse refresh(RefreshTokenRequest request) {
        final String refreshToken = request.getRefreshToken();

        try {
            final String userEmail = jwtService.extractEmail(refreshToken);
            User user = (User) userDetailsService.loadUserByUsername(userEmail);

            if (!jwtService.isTokenValid(refreshToken, user)) {
                throw new ApiException("Refresh token is invalid or expired.", HttpStatus.UNAUTHORIZED);
            }

            // Issue new access token — refresh token is reused (sliding window optional)
            String newAccessToken = jwtService.generateAccessToken(user);
            log.debug("Access token refreshed for user: {}", userEmail);

            return AuthResponse.builder()
                    .accessToken(newAccessToken)
                    .refreshToken(refreshToken)     // Return the same refresh token
                    .tokenType("Bearer")
                    .expiresIn(jwtService.getAccessTokenExpirationMs() / 1000)
                    .userId(user.getId().toString())
                    .username(user.getUsername())
                    .email(user.getEmail())
                    .role(user.getRole().name())
                    .build();

        } catch (ApiException ex) {
            throw ex;   // Re-throw our own exceptions as-is
        } catch (Exception ex) {
            throw new ApiException("Refresh token is invalid or expired.", HttpStatus.UNAUTHORIZED);
        }
    }

    /**
     * Builds the standard AuthResponse for both registration and login.
     * Single method keeps token generation logic DRY.
     */
    private AuthResponse buildAuthResponse(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = jwtService.generateRefreshToken(user);

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(jwtService.getAccessTokenExpirationMs() / 1000)
                .userId(user.getId().toString())
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole().name())
                .build();
    }
}

package com.storymaker.security;

import com.storymaker.entity.Role;
import com.storymaker.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for JwtService.
 *
 * Why unit tests here (not @SpringBootTest)?
 * JwtService has no Spring dependencies — only @Value injected fields.
 * ReflectionTestUtils.setField() injects those values without starting the context.
 * This makes tests fast (< 100ms) and isolated.
 */
@DisplayName("JwtService Tests")
class JwtServiceTest {

    private JwtService jwtService;
    private User testUser;

    // 64+ chars base64 — meets HS256 minimum key length requirement
    private static final String TEST_SECRET = Base64.getEncoder().encodeToString(
            "test-secret-key-that-is-long-enough-for-hmac-sha256-minimum-64bytes!!".getBytes()
    );

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "jwtSecret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtService, "jwtExpirationMs", 900_000L);      // 15 min
        ReflectionTestUtils.setField(jwtService, "refreshExpirationMs", 604_800_000L); // 7 days

        testUser = User.builder()
                .id(UUID.randomUUID())
                .username("testuser")
                .email("test@example.com")
                .password("hashed-password")
                .role(Role.ROLE_USER)
                .enabled(true)
                .build();
    }

    @Test
    @DisplayName("Should generate a valid access token")
    void shouldGenerateValidAccessToken() {
        String token = jwtService.generateAccessToken(testUser);

        assertThat(token).isNotBlank();
        assertThat(jwtService.extractEmail(token)).isEqualTo("test@example.com");
        assertThat(jwtService.extractRole(token)).isEqualTo("ROLE_USER");
        assertThat(jwtService.extractUserId(token)).isEqualTo(testUser.getId().toString());
    }

    @Test
    @DisplayName("Should validate token for the correct user")
    void shouldValidateTokenForCorrectUser() {
        String token = jwtService.generateAccessToken(testUser);
        assertThat(jwtService.isTokenValid(token, testUser)).isTrue();
    }

    @Test
    @DisplayName("Should reject token for a different user's email")
    void shouldRejectTokenForDifferentUser() {
        String token = jwtService.generateAccessToken(testUser);

        User otherUser = User.builder()
                .id(UUID.randomUUID())
                .username("other")
                .email("other@example.com")
                .password("hash")
                .role(Role.ROLE_USER)
                .enabled(true)
                .build();

        assertThat(jwtService.isTokenValid(token, otherUser)).isFalse();
    }

    @Test
    @DisplayName("Should generate refresh token without role claims")
    void shouldGenerateRefreshTokenWithoutRoleClaims() {
        String refreshToken = jwtService.generateRefreshToken(testUser);

        assertThat(jwtService.extractEmail(refreshToken)).isEqualTo("test@example.com");
        // Refresh tokens don't carry role claims
        assertThat(jwtService.extractRole(refreshToken)).isNull();
    }

    @Test
    @DisplayName("Should detect an expired token")
    void shouldDetectExpiredToken() {
        // Set expiration to -1ms (immediately expired)
        ReflectionTestUtils.setField(jwtService, "jwtExpirationMs", -1L);
        String expiredToken = jwtService.generateAccessToken(testUser);

        assertThat(jwtService.isTokenExpired(expiredToken)).isTrue();
        assertThat(jwtService.isTokenValid(expiredToken, testUser)).isFalse();
    }
}

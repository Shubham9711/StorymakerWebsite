package com.storymaker.controller;

import com.storymaker.config.SecurityConfig;
import com.storymaker.dto.AdminUserResponse;
import com.storymaker.dto.PlatformStatsResponse;
import com.storymaker.entity.Role;
import com.storymaker.entity.User;
import com.storymaker.service.AdminService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Security-focused tests for AdminController.
 *
 * Key scenarios validated:
 * 1. All endpoints return 403 for ROLE_USER (not just unauthenticated users)
 * 2. All endpoints return 200/204 for ROLE_ADMIN
 * 3. Stats, user list, and delete operations behave correctly
 *
 * @WithMockUser(roles = "ADMIN") injects an authenticated principal with ROLE_ADMIN
 * into the SecurityContext without going through the JWT filter — fast and clean.
 */
@WebMvcTest(AdminController.class)
@Import(SecurityConfig.class)
@DisplayName("AdminController Security Tests")
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AdminService adminService;

    @MockBean
    private com.storymaker.security.JwtService jwtService;

    @MockBean
    private org.springframework.security.core.userdetails.UserDetailsService userDetailsService;

    /**
     * Builds a real User entity with ROLE_ADMIN so that @AuthenticationPrincipal
     * resolves to our User type (not Spring Security's built-in User).
     * @WithMockUser would inject Spring Security's built-in User, causing
     * callingAdmin.getId() to throw NPE in controller methods that use @AuthenticationPrincipal.
     */
    private User adminPrincipal() {
        return User.builder()
                .id(UUID.randomUUID())
                .username("admin")
                .email("admin@storymaker.local")
                .password("irrelevant")
                .role(Role.ROLE_ADMIN)
                .build();
    }

    private final PlatformStatsResponse mockStats = PlatformStatsResponse.builder()
            .totalUsers(42).activeUsers(40).disabledUsers(2)
            .totalStories(150).completedStories(140).failedStories(5).pendingStories(5)
            .totalVideos(60).completedVideos(50).failedVideos(4).processingVideos(6)
            .build();

    private final AdminUserResponse mockUser = AdminUserResponse.builder()
            .id(UUID.randomUUID()).username("testuser").email("test@example.com")
            .role("ROLE_USER").enabled(true).createdAt(Instant.now()).updatedAt(Instant.now())
            .storyCount(5).videoCount(2)
            .build();

    // =========================================================================
    // Access control — ROLE_USER must be rejected from ALL admin endpoints
    // =========================================================================

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("GET /admin/stats — returns 403 for ROLE_USER")
    void stats_asUser_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/stats"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("GET /admin/users — returns 403 for ROLE_USER")
    void listUsers_asUser_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("DELETE /admin/users/{id} — returns 403 for ROLE_USER")
    void deleteUser_asUser_returns403() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/users/" + UUID.randomUUID()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /admin/stats — returns 401 for unauthenticated request")
    void stats_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/stats"))
                .andExpect(status().isUnauthorized());
    }

    // =========================================================================
    // Happy path — ROLE_ADMIN
    // =========================================================================

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("GET /admin/stats — returns 200 with stats for ROLE_ADMIN")
    void stats_asAdmin_returns200() throws Exception {
        when(adminService.getPlatformStats()).thenReturn(mockStats);

        mockMvc.perform(get("/api/v1/admin/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(42))
                .andExpect(jsonPath("$.completedStories").value(140))
                .andExpect(jsonPath("$.totalVideos").value(60));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("GET /admin/users — returns paginated user list")
    void listUsers_asAdmin_returns200() throws Exception {
        when(adminService.getAllUsers(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(mockUser)));

        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].username").value("testuser"))
                .andExpect(jsonPath("$.content[0].storyCount").value(5));
    }

    @Test
    @DisplayName("DELETE /admin/users/{id} — returns 204 on success")
    void deleteUser_asAdmin_returns204() throws Exception {
        UUID targetId = UUID.randomUUID();
        doNothing().when(adminService).deleteUser(any(), any());

        mockMvc.perform(delete("/api/v1/admin/users/" + targetId)
                        .with(user(adminPrincipal())))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("DELETE /admin/stories/{id} — returns 204 on success")
    void deleteStory_asAdmin_returns204() throws Exception {
        doNothing().when(adminService).deleteStory(any(), any());

        mockMvc.perform(delete("/api/v1/admin/stories/" + UUID.randomUUID())
                        .with(user(adminPrincipal())))
                .andExpect(status().isNoContent());
    }
}

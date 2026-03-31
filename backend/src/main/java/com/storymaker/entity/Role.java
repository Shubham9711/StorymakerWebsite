package com.storymaker.entity;

/**
 * User roles for Role-Based Access Control (RBAC).
 *
 * Why an enum (not a separate Role table)?
 * For this platform, roles are fixed business concepts — not user-generated data.
 * A separate DB table would add complexity (join on every auth check) with zero benefit.
 * Spring Security's @PreAuthorize("hasRole('ADMIN')") works directly with this enum's name.
 *
 * The "ROLE_" prefix is a Spring Security convention. When you store "ROLE_ADMIN" and
 * call hasRole('ADMIN'), Spring automatically prepends the prefix for comparison.
 */
public enum Role {
    ROLE_USER,
    ROLE_ADMIN
}

package com.storymaker.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * User entity — the central security principal of the platform.
 *
 * Design decisions:
 *
 * 1. Implements UserDetails directly on the entity (not a separate adapter class).
 *    This is the "lean" approach — the entity IS the principal. It avoids a mapping
 *    class that adds no logic, only boilerplate. The trade-off: JPA and Spring Security
 *    concerns coexist, but they are clearly separated by method grouping.
 *
 * 2. UUID primary key (not auto-increment Long).
 *    UUIDs are non-guessable — an attacker cannot enumerate users via sequential IDs.
 *    PostgreSQL's gen_random_uuid() generates them DB-side (see Flyway V1 migration).
 *
 * 3. Password is NEVER stored in plaintext. BCrypt hashing is enforced in the
 *    AuthService before any call to userRepository.save().
 *
 * 4. @Column(updatable = false) on createdAt — once set, it must never change.
 *    updatedAt is managed by the Postgres trigger defined in V2 migration.
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    /**
     * BCrypt hash of the user's password.
     * The raw password is NEVER persisted — only the hash reaches here.
     */
    @Column(nullable = false, length = 255)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Role role = Role.ROLE_USER;

    @Column(nullable = false)
    @Builder.Default
    private boolean enabled = true;

    @Column(nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    // =========================================================================
    // UserDetails implementation
    // Spring Security calls these methods to enforce authentication rules.
    // =========================================================================

    /**
     * Returns the user's role as a GrantedAuthority.
     * Spring Security uses this to evaluate @PreAuthorize and antMatchers.
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(role.name()));
    }

    /** Account expiry is not modeled in this platform — always valid. */
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    /** Account locking is not modeled — always unlocked. */
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    /** Credentials expiry is handled via JWT expiration, not entity state. */
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = Instant.now();
    }
}

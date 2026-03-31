package com.storymaker.repository;

import com.storymaker.entity.Role;
import com.storymaker.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * User data access layer.
 *
 * Why extend JpaRepository (not CrudRepository)?
 * JpaRepository adds pagination, sorting, and flush control on top of CrudRepository.
 * The admin "list all users" endpoint needs pagination — JpaRepository covers that
 * without additional dependencies.
 *
 * Spring Data JPA generates the SQL for these query methods at startup from the method
 * names — no @Query needed for simple lookups. This keeps the repository declarative
 * and avoids hand-written JPQL that can go stale when entities change.
 */
@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    /**
     * Used by Spring Security's UserDetailsService to load a user at login.
     * We authenticate by email (not username) because emails are globally unique
     * and users always remember their email.
     */
    Optional<User> findByEmail(String email);

    /**
     * Used during registration to prevent duplicate accounts.
     */
    boolean existsByEmail(String email);

    /**
     * Used during registration to prevent duplicate usernames.
     */
    boolean existsByUsername(String username);

    // =========================================================================
    // Admin queries
    // =========================================================================

    /** Admin: paginated list of all users, sorted by registration date. */
    Page<User> findAllByOrderByCreatedAtDesc(Pageable pageable);

    /** Admin: filter users by enabled status. */
    Page<User> findByEnabledOrderByCreatedAtDesc(boolean enabled, Pageable pageable);

    /** Admin: count by enabled state (for stats dashboard). */
    long countByEnabled(boolean enabled);

    /** Admin: count users with a specific role. */
    long countByRole(Role role);

    /** Admin: count stories per user (used to populate storyCount on AdminUserResponse). */
    long countByIdAndRole(UUID id, Role role);
}

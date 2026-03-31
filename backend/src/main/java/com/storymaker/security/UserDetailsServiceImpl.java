package com.storymaker.security;

import com.storymaker.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bridges Spring Security's UserDetailsService with our UserRepository.
 *
 * Spring Security calls loadUserByUsername() during:
 *   1. The login process (via AuthenticationManager)
 *   2. Every JWT-authenticated request (in JwtAuthFilter to verify user still exists/enabled)
 *
 * The "username" parameter is the email address — Spring Security uses the method name
 * "loadUserByUsername" as a generic term; what we pass as the "username" is our choice.
 * We use email because it's globally unique, unlike usernames.
 *
 * @Transactional is needed because User.getAuthorities() accesses the role field.
 * Without it, accessing any lazy field outside an open Session would throw LazyInitializationException.
 * Since Role is a simple @Column (not a @OneToMany), this is defensive but correct.
 */
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "User not found with email: " + email
                ));
    }
}

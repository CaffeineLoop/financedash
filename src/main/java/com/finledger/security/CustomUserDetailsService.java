package com.finledger.security;

import com.finledger.entity.User;
import com.finledger.entity.enums.UserStatus;
import com.finledger.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Bridges the FinLedger {@link User} entity with Spring Security's
 * {@link UserDetailsService} contract.
 *
 * <h3>Authority convention</h3>
 * <p>Roles are stored as {@code ROLE_ADMIN}, {@code ROLE_ANALYST}, and
 * {@code ROLE_VIEWER} — the standard Spring Security {@code ROLE_} prefix
 * is prepended automatically. This lets {@code @PreAuthorize("hasRole('ADMIN')")}
 * and {@code .hasRole("ADMIN")} work without further configuration.
 *
 * <h3>Account status</h3>
 * <p>Inactive users are mapped to a disabled {@link UserDetails} account.
 * Spring Security's {@code DaoAuthenticationProvider} rejects disabled accounts
 * with a {@code DisabledException} before the password is even checked.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    /**
     * Loads a Spring Security {@link UserDetails} by email address.
     *
     * @param email the user's email (used as the principal name throughout the app)
     * @return a populated {@link UserDetails} object
     * @throws UsernameNotFoundException if no user with that email exists
     */
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> {
                    log.debug("Authentication attempt for unknown email: {}", email);
                    return new UsernameNotFoundException(
                            "No user found with email: " + email);
                });

        log.debug("Loaded UserDetails for email={}, role={}, status={}",
                user.getEmail(), user.getRole(), user.getStatus());

        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getEmail())
                .password(user.getPasswordHash())
                .authorities(List.of(new SimpleGrantedAuthority(
                        "ROLE_" + user.getRole().name())))
                .disabled(user.getStatus() == UserStatus.INACTIVE)
                .accountExpired(false)
                .accountLocked(false)
                .credentialsExpired(false)
                .build();
    }
}

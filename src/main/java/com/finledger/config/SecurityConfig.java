package com.finledger.config;

import com.finledger.security.CustomUserDetailsService;
import com.finledger.security.JwtAuthenticationFilter;
import com.finledger.security.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Central Spring Security configuration for FinLedger.
 *
 * <h3>Key decisions</h3>
 * <ul>
 *   <li><b>Stateless sessions</b> – no {@code HttpSession} is created or used;
 *       every request must carry a valid JWT.</li>
 *   <li><b>CSRF disabled</b> – safe for a pure REST API with no browser-based
 *       session cookies.</li>
 *   <li><b>Method-level security</b> – {@code @EnableMethodSecurity} activates
 *       {@code @PreAuthorize}, {@code @PostAuthorize}, and {@code @Secured}
 *       on service and controller methods.</li>
 *   <li><b>BCrypt</b> – strength 12 is the current OWASP recommended minimum.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

    /** Public paths that do not require a valid JWT. */
    private static final String[] PUBLIC_ENDPOINTS = {
            "/auth/**"
    };

    private final JwtAuthenticationFilter  jwtAuthenticationFilter;
    private final CustomUserDetailsService  userDetailsService;

    // ── Security filter chain ─────────────────────────────────────────────────

    /**
     * Defines the HTTP security rules applied to every incoming request.
     *
     * <p>Request matching order:
     * <ol>
     *   <li>{@code /api/auth/**} — permitted without authentication</li>
     *   <li>All other paths — require a valid JWT (any authenticated principal)</li>
     * </ol>
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                // ── Disable CSRF (stateless REST API) ────────────────────────
                .csrf(AbstractHttpConfigurer::disable)

                // ── Stateless session ────────────────────────────────────────
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // ── Authorization rules ──────────────────────────────────────
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        .anyRequest().authenticated())

                // ── Authentication provider ──────────────────────────────────
                .authenticationProvider(authenticationProvider())

                // ── JWT filter before username/password filter ───────────────
                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class)

                .build();
    }

    // ── Authentication infrastructure ────────────────────────────────────────

    /**
     * Wires the {@link CustomUserDetailsService} and {@link PasswordEncoder} into
     * a {@link DaoAuthenticationProvider} that Spring Security uses for credential
     * verification during login.
     */
    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    /**
     * Exposes the {@link AuthenticationManager} so that {@code AuthService}
     * can programmatically authenticate a username/password pair.
     */
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    // ── Password encoding ─────────────────────────────────────────────────────

    /**
     * BCrypt with strength 12 — balances security and latency for login flows.
     * A strength increase can be applied as a Flyway migration in the future.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}

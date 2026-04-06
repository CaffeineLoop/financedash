package com.finledger.security;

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
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Intercepts every HTTP request exactly once and validates the Bearer JWT,
 * populating the {@link SecurityContextHolder} when the token is valid.
 *
 * <h3>Flow</h3>
 * <ol>
 *   <li>Read the {@code Authorization} header.</li>
 *   <li>Reject anything that does not start with {@code Bearer }.</li>
 *   <li>Extract the email from the token claims.</li>
 *   <li>Skip if the {@link SecurityContextHolder} already holds an authentication
 *       (e.g. set by an earlier filter in the same request).</li>
 *   <li>Load {@link UserDetails} from the database and validate the token.</li>
 *   <li>On success, build a fully authenticated
 *       {@link UsernamePasswordAuthenticationToken} and store it in the context.</li>
 *   <li>On any failure, log at DEBUG and continue the chain with no authentication —
 *       the downstream security rules then reject the request with 401/403.</li>
 * </ol>
 *
 * <p>This filter is intentionally side-effect-free on failure: it never writes
 * an error response itself, allowing Spring Security's
 * {@link org.springframework.security.web.AuthenticationEntryPoint} to handle it
 * consistently.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX         = "Bearer ";

    private final JwtUtil                  jwtUtil;
    private final CustomUserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest  request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain         filterChain
    ) throws ServletException, IOException {
        String path = request.getServletPath();
        if (path.startsWith("/api/auth")) {
            filterChain.doFilter(request, response);
            return;
        }

        final String authHeader = request.getHeader(AUTHORIZATION_HEADER);

        // ── 1. Skip if no Bearer token present ────────────────────────────
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        final String token = authHeader.substring(BEARER_PREFIX.length());

        // ── 2. Extract email from token ────────────────────────────────────
        String email;
        try {
            email = jwtUtil.extractEmail(token);
        } catch (Exception e) {
            log.debug("Could not extract email from JWT: {}", e.getMessage());
            filterChain.doFilter(request, response);
            return;
        }

        // ── 3. Skip if already authenticated in this request ───────────────
        if (email == null || SecurityContextHolder.getContext().getAuthentication() != null) {
            filterChain.doFilter(request, response);
            return;
        }

        // ── 4. Load user and validate token ────────────────────────────────
        UserDetails userDetails = userDetailsService.loadUserByUsername(email);

        if (!jwtUtil.isTokenValid(token, userDetails.getUsername())) {
            log.debug("JWT validation failed for email={}", email);
            filterChain.doFilter(request, response);
            return;
        }

        // ── 5. Build authenticated token and set in SecurityContext ─────────
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        userDetails,
                        null,                          // credentials cleared after auth
                        userDetails.getAuthorities()
                );
        authentication.setDetails(
                new WebAuthenticationDetailsSource().buildDetails(request));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        log.debug("Authenticated request for email={}, path={}",
                email, request.getRequestURI());

        filterChain.doFilter(request, response);
    }
}

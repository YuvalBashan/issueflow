package com.att.tdp.issueflow.security;

import com.att.tdp.issueflow.service.JwtService;
import com.att.tdp.issueflow.service.TokenDenyListService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

// Intercepts every request and populates the SecurityContext from a valid Bearer token.
// OncePerRequestFilter guarantees single execution per request (guards against forward dispatches).
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final TokenDenyListService denyListService;
    private final UserDetailsServiceImpl userDetailsService;

    public JwtAuthenticationFilter(JwtService jwtService,
                                   TokenDenyListService denyListService,
                                   UserDetailsServiceImpl userDetailsService) {
        this.jwtService = jwtService;
        this.denyListService = denyListService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        // Public endpoints don't carry a JWT — skip so we don't touch the SecurityContext for them
        return path.equals("/auth/login")
                || (path.equals("/users") && "POST".equalsIgnoreCase(request.getMethod()));
    }

    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        // Run the JWT filter on ERROR dispatches too (Spring Boot forwards unhandled errors to
        // /error via an ERROR dispatch). Without this, OncePerRequestFilter skips on error
        // dispatches, leaving an empty SecurityContext that triggers a spurious 401.
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            // No token — continue; SecurityConfig rejects protected endpoints downstream.
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);
        try {
            Claims claims = jwtService.parseToken(token);

            if (denyListService.isDenied(claims.getId())) {
                // Token was revoked via /auth/logout — treat as missing, 401 downstream
                filterChain.doFilter(request, response);
                return;
            }

            // Only populate if empty — avoids overwriting authentication on forward dispatches
            if (claims.getSubject() != null
                    && SecurityContextHolder.getContext().getAuthentication() == null) {
                UserDetails userDetails = userDetailsService.loadUserByUsername(claims.getSubject());
                UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken(
                                userDetails, null, userDetails.getAuthorities());
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        } catch (JwtException e) {
            // Expired, malformed, or tampered token — clear context so the entry point returns 401.
            // We don't write the response here; error formatting stays in SecurityConfig's entry point.
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }
}

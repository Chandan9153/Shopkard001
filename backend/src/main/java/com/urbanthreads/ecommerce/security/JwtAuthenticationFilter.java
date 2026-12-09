package com.urbanthreads.ecommerce.security;

import com.urbanthreads.ecommerce.entity.JwtToken;
import com.urbanthreads.ecommerce.entity.User;
import com.urbanthreads.ecommerce.repository.JwtTokenRepository;
import com.urbanthreads.ecommerce.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Optional;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final JwtTokenRepository jwtTokenRepository;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtUtil jwtUtil,
                                   JwtTokenRepository jwtTokenRepository,
                                   UserRepository userRepository) {
        this.jwtUtil = jwtUtil;
        this.jwtTokenRepository = jwtTokenRepository;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String token = null;

        // 1. Look for authToken cookie
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("authToken".equals(cookie.getName())) {
                    token = cookie.getValue();
                    break;
                }
            }
        }

        // 2. Also support Authorization header: Bearer <token>
        if (token == null) {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                token = authHeader.substring(7);
            }
        }

        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                // Must not be expired
                if (!jwtUtil.isTokenExpired(token)) {
                    // Must exist in jwt_tokens table (stateful check as required by PRD)
                    Optional<JwtToken> dbTokenOpt = jwtTokenRepository.findFirstByToken(token);
                    if (dbTokenOpt.isPresent()) {
                        String username = jwtUtil.extractUsername(token);
                        Optional<User> userOpt = userRepository.findByUsername(username);

                        if (userOpt.isPresent()) {
                            User user = userOpt.get();
                            String roleAuthority = "ROLE_" + user.getRole().name();
                            UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                                    user.getUsername(),
                                    null,
                                    Collections.singletonList(new SimpleGrantedAuthority(roleAuthority))
                            );
                            authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                            SecurityContextHolder.getContext().setAuthentication(authToken);
                        }
                    }
                }
            } catch (Exception e) {
                // Invalid token - do not set authentication
            }
        }

        filterChain.doFilter(request, response);
    }
}

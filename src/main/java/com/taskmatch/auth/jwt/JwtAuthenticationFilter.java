package com.taskmatch.auth.jwt;

import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(
            @Autowired(required = false) JwtService jwtService,
            @Autowired(required = false) UserRepository userRepository
    ) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        if (jwtService == null || userRepository == null) {
            filterChain.doFilter(request, response);
            return;
        }

        final String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        final String jwt = authHeader.substring(7);

        try {
            final String userEmail = jwtService.extractEmail(jwt);

            if (userEmail != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                Optional<User> userOptional = userRepository.findByEmail(userEmail);

                if (userOptional.isPresent()) {
                    User user = userOptional.get();

                    if (!user.isEnabled()) {
                        log.warn("JWT authentication rejected: user account is disabled for userId={}", user.getId());
                        filterChain.doFilter(request, response);
                        return;
                    }

                    if (jwtService.isTokenValid(jwt, user)) {
                        List<SimpleGrantedAuthority> authorities = user.getRole() != null
                                ? List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
                                : List.of();

                        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                                user,
                                null,
                                authorities
                        );
                        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authToken);
                        log.debug("JWT authentication successful: userId={}, role={}", user.getId(), user.getRole());
                    } else {
                        log.warn("JWT authentication failed: token is expired or invalid");
                    }
                } else {
                    log.warn("JWT authentication failed: subject user not found");
                }
            }
        } catch (Exception e) {
            log.warn("JWT authentication processing error: {}", e.getMessage());
        }

        filterChain.doFilter(request, response);
    }
}

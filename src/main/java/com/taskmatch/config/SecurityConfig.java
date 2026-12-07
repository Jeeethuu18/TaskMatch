package com.taskmatch.config;

import com.taskmatch.auth.jwt.JwtAuthenticationFilter;
import com.taskmatch.common.CorrelationIdHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

@Configuration
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final List<String> allowedOrigins;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this(jwtAuthenticationFilter, "http://localhost:5173,http://127.0.0.1:5173");
    }

    @Autowired
    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            @Value("${cors.allowed-origins:http://localhost:5173,http://127.0.0.1:5173}") String allowedOriginsRaw
    ) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.allowedOrigins = Arrays.stream(allowedOriginsRaw.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
        if (this.allowedOrigins.stream().anyMatch(origin -> origin.contains("*"))) {
            throw new IllegalStateException("Wildcard CORS origins are not permitted when allowCredentials is enabled.");
        }
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "X-Requested-With", "X-Correlation-ID"));
        configuration.setExposedHeaders(List.of("Authorization", "X-Correlation-ID"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf.disable())
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                )
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) -> {
                            log.warn("Unauthorized access attempt: method={}, URI={}", request.getMethod(), request.getRequestURI());
                            writeJsonErrorResponse(
                                    request,
                                    response,
                                    HttpStatus.UNAUTHORIZED,
                                    "Unauthorized",
                                    "Full authentication is required to access this resource"
                            );
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            log.warn("Access denied: method={}, URI={}, reason={}", request.getMethod(), request.getRequestURI(), accessDeniedException.getMessage());
                            writeJsonErrorResponse(
                                    request,
                                    response,
                                    HttpStatus.FORBIDDEN,
                                    "Forbidden",
                                    "Access denied: insufficient permissions"
                            );
                        })
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/register", "/api/auth/login", "/api/health", "/api/health/**", "/error").permitAll()
                        .requestMatchers("/api/auth/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/jobs/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/jobs").hasAnyRole("HR", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/jobs/**").hasAnyRole("HR", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/applications").hasRole("CANDIDATE")
                        .requestMatchers(HttpMethod.GET, "/api/applications/my", "/api/applications/my/**").hasRole("CANDIDATE")
                        .requestMatchers(HttpMethod.PUT, "/api/applications/*/withdraw").hasRole("CANDIDATE")
                        .requestMatchers(HttpMethod.PUT, "/api/applications/*/status").hasAnyRole("HR", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/applications/job/**", "/api/applications/status/**").hasAnyRole("HR", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/applications/*").hasAnyRole("HR", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/tasks/my", "/api/tasks/my/**").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.PUT, "/api/tasks/my/*/status", "/api/tasks/my/**").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.GET,
                                "/api/tasks/workload", "/api/tasks/workload/**", "/api/tasks/employee/*/workload",
                                "/api/tasks/employee/*/overdue", "/api/tasks/employee/*/matches",
                                "/api/tasks/employee/*/suitability",
                                "/api/tasks/employee/*/rebalance-recommendations",
                                "/api/tasks/rebalance", "/api/tasks/rebalance/**",
                                "/api/tasks/skills/coverage", "/api/tasks/skills/coverage/**",
                                "/api/tasks/unstaffable",
                                "/api/tasks/overdue", "/api/tasks/due-soon",
                                "/api/tasks/summary",
                                "/api/tasks/delivery-risk", "/api/tasks/delivery-risk/**",
                                "/api/tasks/capacity/forecast", "/api/tasks/capacity/forecast/**",
                                "/api/tasks/employee/*/capacity/forecast"
                        ).hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/tasks/*/skills").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/tasks/*/skills/*").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/tasks/*/skills/*").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/tasks/*/skills").hasAnyRole("EMPLOYEE", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/tasks/*/match/my").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.GET,
                                "/api/tasks/*/match/*",
                                "/api/tasks/*/match/employee/*",
                                "/api/tasks/*/match/candidates",
                                "/api/tasks/*/matches"
                        ).hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/tasks/*/suitability/my").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.GET,
                                "/api/tasks/*/suitability",
                                "/api/tasks/*/suitability/candidates",
                                "/api/tasks/*/suitability/*",
                                "/api/tasks/*/reassignment-candidates",
                                "/api/tasks/*/delivery-risk",
                                "/api/tasks/*/delivery-risk/remediation",
                                "/api/tasks/*/delivery-risk/simulate"
                        ).hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/tasks/*/execution").hasAnyRole("EMPLOYEE", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/tasks", "/api/tasks/**").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/tasks/**").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/tasks/**").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/tasks",
                                "/api/tasks/filter",
                                "/api/tasks/unassigned",
                                "/api/tasks/status/**",
                                "/api/tasks/priority/**"
                        ).hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/tasks/**").hasAnyRole("EMPLOYEE", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/task-assignments", "/api/task-assignments/**").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/task-assignments/**").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/task-assignments").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/task-assignments/**").hasAnyRole("EMPLOYEE", "MANAGER", "ADMIN")
                        .requestMatchers("/api/projects/*/team-formation", "/api/projects/*/team-formation/**").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/projects").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/projects/my").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.GET, "/api/projects/managed/summary").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/projects/*/overview").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/projects").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/projects/*").hasAnyRole("EMPLOYEE", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/projects/*/status").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/projects/*").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/projects/*").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/projects/*/members").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/projects/*/members").hasAnyRole("EMPLOYEE", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/projects/*/members/*").hasAnyRole("EMPLOYEE", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/projects/*/members/*").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/projects/*/members/*").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/projects/*/tasks").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/projects/*/tasks").hasAnyRole("EMPLOYEE", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/recommendations/jobs/my").hasRole("CANDIDATE")
                        .requestMatchers(HttpMethod.GET, "/api/recommendations/jobs/**").hasAnyRole("HR", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/recommendations/readiness").hasAnyRole("HR", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/recommendations/tasks/**").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers("/api/recommendations/**").hasAnyRole("HR", "MANAGER", "ADMIN")
                        .requestMatchers("/api/workload/**").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/analytics/workforce", "/api/analytics/jobs", "/api/analytics/applications").hasAnyRole("HR", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/analytics/projects", "/api/analytics/tasks", "/api/analytics/workload").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/analytics/overview").hasAnyRole("HR", "MANAGER", "ADMIN")
                        .requestMatchers("/api/analytics", "/api/analytics/**").hasAnyRole("HR", "MANAGER", "ADMIN")
                        .requestMatchers("/api/notifications", "/api/notifications/**").authenticated()
                        .requestMatchers("/api/profile", "/api/profile/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/skills", "/api/skills/**").authenticated()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/test/candidate").hasRole("CANDIDATE")
                        .requestMatchers("/api/test/employee").hasRole("EMPLOYEE")
                        .requestMatchers("/api/test/hr").hasRole("HR")
                        .requestMatchers("/api/test/manager").hasRole("MANAGER")
                        .requestMatchers("/api/test/admin").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private static void writeJsonErrorResponse(
            jakarta.servlet.http.HttpServletRequest request,
            jakarta.servlet.http.HttpServletResponse response,
            HttpStatus status,
            String error,
            String message
    ) throws java.io.IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        String correlationId = CorrelationIdHandler.getCurrentCorrelationId();
        if (!CorrelationIdHandler.isValid(correlationId)) {
            Object attr = request.getAttribute(CorrelationIdHandler.MDC_KEY);
            correlationId = attr instanceof String s && CorrelationIdHandler.isValid(s) ? s : null;
        }
        if (correlationId == null) {
            String headerVal = request.getHeader(CorrelationIdHandler.CORRELATION_ID_HEADER);
            correlationId = CorrelationIdHandler.isValid(headerVal) ? headerVal : "unknown";
        }

        String json = "{"
                + "\"timestamp\":\"" + escapeJson(Instant.now().toString()) + "\","
                + "\"status\":" + status.value() + ","
                + "\"error\":\"" + escapeJson(error) + "\","
                + "\"message\":\"" + escapeJson(message) + "\","
                + "\"path\":\"" + escapeJson(request.getRequestURI()) + "\","
                + "\"correlationId\":\"" + escapeJson(correlationId) + "\""
                + "}";
        response.getWriter().write(json);
    }

    private static String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}

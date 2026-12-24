package com.chatbot.config;

import com.chatbot.core.identity.security.JwtFilter;
import com.chatbot.shared.dto.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableWebMvc
public class SecurityConfig {

    @org.springframework.beans.factory.annotation.Value("${ALLOWED_ORIGINS:http://localhost:3003,http://localhost:8080}")
    private String rawAllowedOrigins;

    // ===================== PASSWORD =====================
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // ===================== AUTH PROVIDER =====================
    // Spring sẽ tự động configure AuthenticationManager với UserDetailsService
    // Không cần custom AuthenticationProvider khi chỉ dùng JWT + UserDetailsService

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config
    ) throws Exception {
        return config.getAuthenticationManager();
    }

    // ===================== CORS =====================
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        List<String> origins = java.util.Arrays.stream(rawAllowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(java.util.stream.Collectors.toList());
        if (origins.isEmpty() || origins.stream().anyMatch(origin -> origin.contains("*"))) {
            throw new IllegalStateException("ALLOWED_ORIGINS must contain explicit origins when credentials are enabled");
        }

        config.setAllowedOriginPatterns(origins);
        config.setAllowedMethods(List.of(
                "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"
        ));
        config.setAllowedHeaders(List.of(
                "Authorization",
                "Content-Type",
                "X-Tenant-Key",
                "X-API-Key",
                "Accept-Language",
                "Cache-Control"
        ));
        config.setExposedHeaders(List.of("X-Tenant-Key", "X-Total-Count"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    // ===================== SECURITY ERROR RESPONSES =====================
    // 401/403 must use the shared ErrorResponse schema instead of Spring's
    // default error body.
    @Bean
    public AuthenticationEntryPoint authenticationEntryPoint(ObjectMapper objectMapper) {
        return (request, response, authException) -> {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            ErrorResponse error = ErrorResponse.fromUnauthorized("Authentication required");
            error.withPath(request.getRequestURI());
            objectMapper.writeValue(response.getWriter(), error);
        };
    }

    @Bean
    public AccessDeniedHandler accessDeniedHandler(ObjectMapper objectMapper) {
        return (request, response, accessDeniedException) -> {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            ErrorResponse error = ErrorResponse.fromForbidden("Access denied");
            error.withPath(request.getRequestURI());
            objectMapper.writeValue(response.getWriter(), error);
        };
    }

    // ===================== SECURITY FILTER CHAIN =====================
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtFilter jwtFilter,
            AuthenticationEntryPoint authenticationEntryPoint,
            AccessDeniedHandler accessDeniedHandler
    ) throws Exception {

        http
            // ❌ Không dùng CSRF cho API stateless
            .csrf(AbstractHttpConfigurer::disable)

            // ✅ Enable CORS
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))

            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )

            .headers(headers -> headers
                .frameOptions(frameOptions -> frameOptions.sameOrigin())
                .httpStrictTransportSecurity(hsts -> hsts
                    .maxAgeInSeconds(31536000)
                    .includeSubDomains(true)
                )
            )

            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(authenticationEntryPoint)
                .accessDeniedHandler(accessDeniedHandler)
            )

            .authorizeHttpRequests(auth -> auth
                // =================================================
                // ⭐⭐⭐ BẮT BUỘC: CHO PHÉP PREFLIGHT ⭐⭐⭐
                // =================================================
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                // ================= AUTH APIs =================
                .requestMatchers("/auth/change-password", "/api/auth/change-password").authenticated()
                .requestMatchers("/auth/logout", "/api/auth/logout").authenticated()
                .requestMatchers("/auth/logout-simple", "/api/auth/logout-simple",
                        "/auth/logout-by-token", "/api/auth/logout-by-token").authenticated()
                .requestMatchers("/auth/change-role", "/api/auth/change-role").hasRole("ADMIN")
                .requestMatchers(
                    "/auth/register", "/api/auth/register",
                    "/auth/login", "/api/auth/login",
                    "/auth/refresh-token", "/api/auth/refresh-token",
                    "/error"
                ).permitAll()

                // ================= PUBLIC APIs =================
                // Most specific paths first
                .requestMatchers("/actuator/health", "/actuator/health/**", "/api/actuator/health", "/health").permitAll()
                .requestMatchers("/actuator/**", "/api/actuator/**").hasRole("ADMIN")
                .requestMatchers("/penny/bots/*/chat/public").permitAll()
                .requestMatchers(HttpMethod.GET,
                        "/api/connection/facebook/auto-connect/oauth/callback").permitAll()
                .requestMatchers("/webhooks/**", "/api/webhooks/**").permitAll()
                .requestMatchers("/webhooks/facebook/botpress/**").permitAll()
                .requestMatchers("/webhooks/facebook/pennybot/**").permitAll()
                .requestMatchers("/api/v1/facebook/webhook/**").permitAll()
                .requestMatchers("/api/webchat/public/**").permitAll()
                .requestMatchers("/widget.js").permitAll()
                .requestMatchers("/images/public/**", "/api/images/public/**").permitAll()
                .requestMatchers("/ws/**", "/ws/takeover/**", "/ws/presence/**", "/ws/notifications/**").permitAll()
                .requestMatchers("/api/takeover/**").authenticated()
                
                // ================= LOCATION APIs (PUBLIC) =================
                .requestMatchers("/api/locations/**").permitAll()
                
                // ================= SIMPLE PAYMENT & MERCHANT APIs (PUBLIC) =================
                .requestMatchers("/api/public/simple-payment/webhook").permitAll()
                .requestMatchers(HttpMethod.GET,
                        "/api/public/payment/health", "/api/public/simple-payment/health",
                        "/api/public/payment/status/**", "/api/public/simple-payment/status/**").permitAll()
                .requestMatchers("/api/public/payment/**", "/api/public/simple-payment/**").authenticated()
                .requestMatchers("/api/simple-payment/bank-info").permitAll()
                .requestMatchers("/api/simple-payment/health").permitAll()
                .requestMatchers("/api/merchant/payment/**").permitAll()

                // ================= TENANT API KEY SURFACE (X-API-Key auth via TenantApiKeyAuthFilter) =================
                .requestMatchers("/api/tenant-api/**").permitAll()
                
                // ================= PACKAGES APIs (PUBLIC) =================
                .requestMatchers(HttpMethod.GET,
                        "/api/v1/packages/active", "/api/payment/packages/active",
                        "/api/v1/packages/check-initialized", "/api/payment/packages/check-initialized",
                        "/api/v1/packages/*", "/api/payment/packages/*").permitAll()
                
                // ================= SWAGGER UI =================
                .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").hasRole("ADMIN")
                .requestMatchers("/api/swagger-ui/**", "/api/v3/api-docs/**").hasRole("ADMIN")

                // ================= LICENSE ENDPOINTS (SPECIFIC FIRST) =================
                .requestMatchers("/activate", "/api/license/activate", "/api/license/public-key").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/license/me").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/license/check/feature/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/license/check/module/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/license/check/limit/**").authenticated()
                
                // ================= TENANT ENDPOINTS (SPECIFIC FIRST) =================
                .requestMatchers(HttpMethod.GET, "/api/tenants/me").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/tenants").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/tenants").authenticated()

                // ================= TENANT CONTEXT REQUIRED =================
                .requestMatchers("/tenants/create", "/api/tenants/create").authenticated()
                .requestMatchers("/tenants/update", "/api/tenants/update").authenticated()
                .requestMatchers("/tenants/delete", "/api/tenants/delete").authenticated()
                .requestMatchers("/v1/tenant/**", "/api/v1/tenant/**").authenticated()
                .requestMatchers("/v1/user-info/**", "/api/v1/user-info/**", "/api/users/**").authenticated()

                // ================= DEFAULT =================
                .anyRequest().authenticated()
            );

        // JWT filter
        http.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}

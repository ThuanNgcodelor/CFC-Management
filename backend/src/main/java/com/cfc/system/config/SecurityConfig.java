package com.cfc.system.config;

import com.cfc.system.auth.security.JwtAuthFilter;
import com.cfc.system.health.config.HealthSecurityResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

        private final JwtAuthFilter jwtAuthFilter;

        @Bean
        public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                http
                                .cors(Customizer.withDefaults())
                                .csrf(AbstractHttpConfigurer::disable)
                                .sessionManagement(session -> session
                                                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                                .authorizeHttpRequests(auth -> auth
                                                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                                                .requestMatchers(
                                                                "/favicon.ico",
                                                                "/logo*.png",
                                                                "/logotitle.png",
                                                                "/og-image*.png",
                                                                "/robots.txt",
                                                                "/sitemap.xml",
                                                                "/assets/**",
                                                                "/icons/**")
                                                .permitAll()
                                                .requestMatchers(HttpMethod.HEAD,
                                                                "/",
                                                                "/index.html",
                                                                "/offline.html",
                                                                "/manifest.webmanifest",
                                                                "/login",
                                                                "/register",
                                                                "/forgot-password",
                                                                "/manager",
                                                                "/manager/**")
                                                .permitAll()
                                                .requestMatchers(HttpMethod.GET,
                                                                "/",
                                                                "/index.html",
                                                                "/offline.html",
                                                                "/manifest.webmanifest",
                                                                "/sw.js",
                                                                "/login",
                                                                "/register",
                                                                "/forgot-password",
                                                                "/rooms/**",
                                                                "/cars/**",
                                                                "/booking/**",
                                                                "/office/**",
                                                                "/notifications/**",
                                                                "/profile/**",
                                                                "/admin/**",
                                                                "/manager/**")
                                                .permitAll()
                                                .requestMatchers(HttpMethod.GET, "/health-lookup").permitAll()
                                                .requestMatchers(HttpMethod.HEAD, "/health-lookup").permitAll()
                                                .requestMatchers("/api/v1/health-self/**").permitAll()
                                                .requestMatchers("/api/v1/auth/**").permitAll() // Mở endpoint đăng nhập
                                                .requestMatchers(HttpMethod.POST,
                                                                "/api/v1/integrations/telegram/payroll/webhook")
                                                .permitAll()
                                                .requestMatchers("/api/v1/hr/sync/**").permitAll()
                                                .requestMatchers("/ws/**").permitAll()
                                                .requestMatchers("/api/v1/infrastructure/**").hasRole("ADMIN")
                                                // CFCBase HR is an internal management system. Employees receive
                                                // payroll through Telegram and cannot access HR APIs.
                                                .requestMatchers(HttpMethod.GET, "/api/v1/word-editor/*/content").permitAll()
                                                .requestMatchers(HttpMethod.POST, "/api/v1/word-editor/*/callback").permitAll()
                                                .requestMatchers("/api/v1/hr/health", "/api/v1/hr/health/**")
                                                .hasAnyRole("ADMIN", "MANAGER")
                                                // HR staff can read personnel records, but writes belong to
                                                // the attendance/reward modules only. Keep these before the fallback.
                                                .requestMatchers(HttpMethod.GET,
                                                                "/api/v1/hr/overview",
                                                                "/api/v1/hr/reports/**",
                                                                "/api/v1/hr/employees", "/api/v1/hr/employees/**",
                                                                "/api/v1/hr/catalogs/*",
                                                                "/api/v1/hr/employee-documents/**",
                                                                "/api/v1/hr/employment-contract-documents/*/download")
                                                .hasAnyRole("ADMIN", "MANAGER", "HR_STAFF")
                                                .requestMatchers("/api/v1/hr/attendance", "/api/v1/hr/attendance/**")
                                                .hasAnyRole("ADMIN", "MANAGER", "HR_STAFF")
                                                .requestMatchers("/api/v1/hr/**").hasAnyRole("ADMIN", "MANAGER")
                                                .requestMatchers("/api/v1/dashboard/admin").hasRole("ADMIN")
                                                // Booking: only accounts granted Booking access (ADMIN implicitly).
                                                // Room/car approval and resource management are checked per
                                                // permission inside the booking services.
                                                .requestMatchers("/api/v1/bookings/**", "/api/v1/resources/**",
                                                                "/api/v1/approvals/**", "/api/v1/dashboard/client",
                                                                "/api/v1/dashboard/client/**")
                                                .hasAuthority("APP_BOOKING")
                                                // No-login "Mở văn bản" email link; must stay before the APP_OFFICE rule below.
                                                .requestMatchers(HttpMethod.GET, "/api/v1/office-view/**").permitAll()
                                                .requestMatchers("/api/v1/office/**").hasAuthority("APP_OFFICE")
                                                // Department names feed the profile page of every account.
                                                .requestMatchers(HttpMethod.GET, "/api/v1/departments").authenticated()
                                                .requestMatchers("/api/v1/users/me", "/api/v1/users/me/**",
                                                                "/api/v1/notifications/**", "/api/v1/push/**",
                                                                "/api/v1/profile-requests/**").authenticated()
                                                .requestMatchers("/api/v1/**").hasAnyRole("ADMIN", "MANAGER")
                                                .anyRequest().authenticated())
                                .exceptionHandling(exceptions -> exceptions
                                                .authenticationEntryPoint((request, response, exception) -> {
                                                        if (!HealthSecurityResponse.writeIfHealth(request, response, HttpServletResponse.SC_UNAUTHORIZED)
                                                                        && !ApiSecurityResponse.writeIfApi(request, response, HttpServletResponse.SC_UNAUTHORIZED)) {
                                                                response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
                                                        }
                                                })
                                                .accessDeniedHandler((request, response, exception) -> {
                                                        if (!HealthSecurityResponse.writeIfHealth(request, response, HttpServletResponse.SC_FORBIDDEN)
                                                                        && !ApiSecurityResponse.writeIfApi(request, response, HttpServletResponse.SC_FORBIDDEN)) {
                                                                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                                                        }
                                                }));

                http.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

                return http.build();
        }

        @Bean
        public PasswordEncoder passwordEncoder() {
                return new BCryptPasswordEncoder();
        }
}

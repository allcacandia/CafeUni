package com.ca.cafe_uni.config;

import com.ca.cafe_uni.service.LoginAttemptService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${admin.username}")
    private String adminUsername;

    @Value("${admin.password}")
    private String adminPassword;

    private static final String LOGIN_PROCESS_URL = "/gestion-interna/login-process";

    /**
     * Actuator: solo /actuator/health es público (sin detalles para anónimos).
     * El resto (metrics, prometheus, info) exige el usuario ADMIN vía HTTP Basic,
     * para que un scraper de Prometheus pueda autenticarse.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain actuatorFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/actuator/**")
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .anyRequest().hasRole("ADMIN")
                )
                .httpBasic(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable()); // sin sesión ni formularios: solo peticiones GET con Basic

        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain filterChain(HttpSecurity http, LoginAttemptService loginAttemptService) throws Exception {
        http
                .securityMatcher("/gestion-interna/**")
                // CSRF activo: Thymeleaf añade el token automáticamente en los formularios con th:action
                .addFilterBefore(new BloqueoLoginFilter(loginAttemptService), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/gestion-interna/login").permitAll()
                        .requestMatchers("/gestion-interna/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/gestion-interna/login")
                        .loginProcessingUrl(LOGIN_PROCESS_URL)
                        .defaultSuccessUrl("/gestion-interna/dashboard", true)
                        .failureUrl("/gestion-interna/login?error=true")
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/gestion-interna/logout")
                        .logoutSuccessUrl("/gestion-interna/login")
                        .permitAll()
                );

        return http.build();
    }

    /**
     * Resto del sitio (pantallas públicas): sin login, pero con protección CSRF para que otra web
     * no pueda agregar productos al carrito ni confirmar pedidos en nombre del visitante.
     */
    @Bean
    @Order(3)
    public SecurityFilterChain publicoFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/**")
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }

    /**
     * Rechaza el envío de credenciales mientras la IP está bloqueada.
     * Sin este filtro el bloqueo solo se mostraba en la pantalla de login,
     * pero el POST a login-process seguía aceptando intentos.
     */
    private static class BloqueoLoginFilter extends OncePerRequestFilter {

        private final LoginAttemptService loginAttemptService;

        BloqueoLoginFilter(LoginAttemptService loginAttemptService) {
            this.loginAttemptService = loginAttemptService;
        }

        @Override
        protected boolean shouldNotFilter(HttpServletRequest request) {
            return !("POST".equals(request.getMethod())
                    && LOGIN_PROCESS_URL.equals(request.getServletPath()));
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                        FilterChain chain) throws ServletException, IOException {
            if (loginAttemptService.estaBloqueado(request.getRemoteAddr())) {
                response.sendRedirect(request.getContextPath() + "/gestion-interna/login");
                return;
            }
            chain.doFilter(request, response);
        }
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(PasswordEncoder encoder) {
        var admin = User.builder()
                .username(adminUsername)
                .password(encoder.encode(adminPassword))
                .roles("ADMIN")
                .build();

        return new InMemoryUserDetailsManager(admin);
    }
}
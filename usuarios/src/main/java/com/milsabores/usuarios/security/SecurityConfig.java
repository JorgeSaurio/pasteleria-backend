package com.milsabores.usuarios.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.web.cors.CorsConfigurationSource;

import com.milsabores.usuarios.model.Rol;

/**
 * Reglas de acceso del microservicio usuarios.
 * CSRF: las rutas protegidas usan el encabezado Authorization (no cookies). La única cookie es la de
 * renovación, limitada a /api/v1/auth con SameSite=Strict, por lo que otro sitio no puede enviarla.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService, CorsConfigurationSource cors,
            FiltroTamanoRequest filtroTamano,
            @Value("${app.docs.habilitado:false}") boolean docsHabilitado) throws Exception {
        RespuestaErrorSeguridad errores = new RespuestaErrorSeguridad();

        http.csrf(csrf -> csrf.disable())
                .cors(c -> c.configurationSource(cors))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h
                        // X-Frame-Options: DENY. La API no necesita iframes; con Swagger desactivado en
                        // entornos reales no hay consola H2 que requiera sameOrigin.
                        .frameOptions(f -> f.deny())
                        // X-Content-Type-Options: nosniff (no adivinar tipos MIME).
                        .contentTypeOptions(c -> {
                        })
                        // Referrer-Policy: no filtrar la URL completa a otros orígenes.
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        // HSTS: el navegador debe usar HTTPS siempre (solo tiene efecto sobre HTTPS).
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31_536_000))
                        // CSP defensiva: la API no necesita cargar scripts desde otros orígenes.
                        .addHeaderWriter(new StaticHeadersWriter("Content-Security-Policy",
                                "default-src 'none'; frame-ancestors 'none'"))
                        // Cabeceras defensivas adicionales (defensa en profundidad, B4).
                        .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy",
                                "geolocation=(), microphone=(), camera=()"))
                        .addHeaderWriter(new StaticHeadersWriter("Cross-Origin-Opener-Policy", "same-origin"))
                        .addHeaderWriter(new StaticHeadersWriter("Cross-Origin-Resource-Policy", "same-site")))
                .exceptionHandling(e -> e.authenticationEntryPoint(errores).accessDeniedHandler(errores))
                .authorizeHttpRequests(auth -> {
                    // Swagger/OpenAPI y H2 solo se exponen si se habilitan explícitamente (perfil de
                    // desarrollo). Por defecto quedan cerrados: no hay superficie de diagnóstico abierta.
                    if (docsHabilitado) {
                        auth.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
                                "/h2-console/**").permitAll();
                    }
                    auth.requestMatchers("/error").permitAll()
                            .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                            .requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/refresh",
                                    "/api/v1/auth/logout").permitAll()
                            .requestMatchers(HttpMethod.POST, "/api/v1/usuarios/registro").permitAll()
                            .requestMatchers("/api/v1/usuarios/me").authenticated()
                            .requestMatchers("/api/v1/usuarios/**").hasRole(Rol.ADMINISTRADOR.name())
                            .anyRequest().authenticated();
                })
                .addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(filtroTamano, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /** BCrypt agrega una sal aleatoria a cada hash y es lento a propósito, lo que encarece la fuerza bruta. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** El login lo resuelve AuthService; esto evita que Spring Boot cree un usuario en memoria por defecto. */
    @Bean
    public UserDetailsService userDetailsService() {
        return new InMemoryUserDetailsManager();
    }
}

package com.milsabores.productos.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Reglas de acceso por rol: es la autorización real (el front solo oculta opciones).
 * CSRF se desactiva porque la API es stateless y se autentica con el encabezado Authorization,
 * que el navegador nunca adjunta por su cuenta como sí lo haría con una cookie de sesión.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String ADMIN = Rol.ADMINISTRADOR.name();
    private static final String VENDEDOR = Rol.VENDEDOR.name();

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService, CorsConfigurationSource cors,
            FiltroTasaPublica filtroTasa, FiltroTamanoRequest filtroTamano,
            @Value("${app.docs.habilitado:false}") boolean docsHabilitado) throws Exception {
        RespuestaErrorSeguridad errores = new RespuestaErrorSeguridad();

        http.csrf(csrf -> csrf.disable())
                .cors(c -> c.configurationSource(cors))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h
                        .frameOptions(f -> f.deny())
                        .contentTypeOptions(c -> {
                        })
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31_536_000))
                        .addHeaderWriter(new StaticHeadersWriter("Content-Security-Policy",
                                "default-src 'none'; frame-ancestors 'none'"))
                        // Cabeceras defensivas adicionales (defensa en profundidad, B4).
                        .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy",
                                "geolocation=(), microphone=(), camera=()"))
                        .addHeaderWriter(new StaticHeadersWriter("Cross-Origin-Opener-Policy", "same-origin"))
                        .addHeaderWriter(new StaticHeadersWriter("Cross-Origin-Resource-Policy", "same-site")))
                .exceptionHandling(e -> e.authenticationEntryPoint(errores).accessDeniedHandler(errores))
                .authorizeHttpRequests(auth -> {
                    if (docsHabilitado) {
                        auth.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
                                "/h2-console/**").permitAll();
                    }
                    auth.requestMatchers("/error").permitAll()
                            .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                            .requestMatchers(HttpMethod.GET, "/api/v1/productos/criticos").hasRole(ADMIN)
                            .requestMatchers(HttpMethod.GET, "/api/v1/productos/**", "/api/v1/categorias/**",
                                    "/api/v1/cupones/**").permitAll()
                            .requestMatchers(HttpMethod.POST, "/api/v1/boletas").permitAll()
                            .requestMatchers(HttpMethod.GET, "/api/v1/boletas").hasAnyRole(ADMIN, VENDEDOR)
                            .requestMatchers(HttpMethod.GET, "/api/v1/boletas/*").permitAll()
                            .requestMatchers("/api/v1/productos/**", "/api/v1/categorias/**").hasRole(ADMIN)
                            .anyRequest().authenticated();
                })
                .addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(filtroTasa, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(filtroTamano, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /** Evita que Spring Boot cree un usuario en memoria con contraseña generada: este servicio no tiene login. */
    @Bean
    public UserDetailsService userDetailsService() {
        return new InMemoryUserDetailsManager();
    }
}

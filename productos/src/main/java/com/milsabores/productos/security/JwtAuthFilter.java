package com.milsabores.productos.security;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Lee "Authorization: Bearer <token>", lo valida y deja al usuario en el SecurityContext.
 * Si llega un token inválido o expirado se responde 401 de inmediato (aunque la ruta sea pública),
 * para que el front renueve la sesión en lugar de seguir como anónimo sin saberlo.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String PREFIJO = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String cabecera = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (cabecera == null || !cabecera.startsWith(PREFIJO)) {
            chain.doFilter(request, response);
            return;
        }

        UsuarioAutenticado usuario;
        try {
            usuario = jwtService.validar(cabecera.substring(PREFIJO.length()).trim());
        } catch (JwtException | IllegalArgumentException e) {
            SecurityContextHolder.clearContext();
            RespuestaErrorSeguridad.escribir(response, HttpServletResponse.SC_UNAUTHORIZED, "TOKEN_INVALIDO",
                    "Tu sesión expiró o el token no es válido.");
            return;
        }

        var autoridades = List.of(new SimpleGrantedAuthority("ROLE_" + usuario.rol().name()));
        var autenticacion = new UsernamePasswordAuthenticationToken(usuario, null, autoridades);
        SecurityContextHolder.getContext().setAuthentication(autenticacion);
        chain.doFilter(request, response);
    }
}

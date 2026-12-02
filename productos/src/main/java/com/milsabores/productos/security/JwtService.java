package com.milsabores.productos.security;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

/**
 * Verifica los tokens de acceso emitidos por el microservicio usuarios.
 * Ambos servicios comparten el secreto HS256 (variable JWT_SECRET), por lo que la verificación
 * es local: no hay una llamada de red entre microservicios en cada petición.
 */
@Component
public class JwtService {

    private static final int BYTES_MINIMOS_HS256 = 32;

    private final SecretKey clave;
    private final String emisor;

    public JwtService(@Value("${app.jwt.secreto}") String secretoBase64, @Value("${app.jwt.emisor}") String emisor) {
        byte[] bytes = Decoders.BASE64.decode(secretoBase64);
        if (bytes.length < BYTES_MINIMOS_HS256) {
            throw new IllegalStateException("app.jwt.secreto debe tener al menos 256 bits (32 bytes en Base64).");
        }
        this.clave = Keys.hmacShaKeyFor(bytes);
        this.emisor = emisor;
    }

    /** Lanza JwtException si la firma, el emisor, la expiración o el rol no son válidos. */
    public UsuarioAutenticado validar(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(clave)
                .requireIssuer(emisor)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        String rol = claims.get("rol", String.class);
        if (rol == null) {
            throw new JwtException("El token no contiene un rol.");
        }
        try {
            return new UsuarioAutenticado(
                    claims.getSubject(),
                    claims.get("email", String.class),
                    claims.get("nombre", String.class),
                    Rol.valueOf(rol),
                    Boolean.TRUE.equals(claims.get("mayor50", Boolean.class)));
        } catch (IllegalArgumentException e) {
            throw new JwtException("El token contiene un rol desconocido.", e);
        }
    }
}

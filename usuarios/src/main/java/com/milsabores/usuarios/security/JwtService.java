package com.milsabores.usuarios.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.milsabores.usuarios.model.Rol;
import com.milsabores.usuarios.model.Usuario;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

/**
 * Genera y verifica los tokens de acceso (JWT firmado con HS256).
 * Duran poco (5 minutos por defecto) para limitar el daño si alguno se filtra;
 * la sesión se mantiene con el token de renovación (ver AuthService). El token de acceso
 * NO es revocable (diseño stateless); la ventana de exposición aceptada es su TTL. Ver README.
 */
@Component
public class JwtService {

    private static final int BYTES_MINIMOS_HS256 = 32;

    private final SecretKey clave;
    private final String emisor;
    private final Duration duracion;
    private final Clock reloj;

    public JwtService(@Value("${app.jwt.secreto}") String secretoBase64,
            @Value("${app.jwt.emisor}") String emisor,
            @Value("${app.jwt.minutos-acceso}") long minutosAcceso,
            Clock reloj) {
        byte[] bytes = Decoders.BASE64.decode(secretoBase64);
        if (bytes.length < BYTES_MINIMOS_HS256) {
            throw new IllegalStateException("app.jwt.secreto debe tener al menos 256 bits (32 bytes en Base64).");
        }
        this.clave = Keys.hmacShaKeyFor(bytes);
        this.emisor = emisor;
        this.duracion = Duration.ofMinutes(minutosAcceso);
        this.reloj = reloj;
    }

    public record TokenEmitido(String token, Instant expiraEn) {}

    public TokenEmitido generar(Usuario usuario) {
        Instant ahora = reloj.instant();
        Instant expira = ahora.plus(duracion);
        String token = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(emisor)
                .subject(usuario.getRun())
                .claim("email", usuario.getEmail())
                .claim("nombre", usuario.getNombre())
                .claim("rol", usuario.getRol().name())
                .claim("mayor50", usuario.tieneDescuentoPorEdad(LocalDate.now(reloj)))
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(expira))
                .signWith(clave)
                .compact();
        return new TokenEmitido(token, expira);
    }

    /** Lanza JwtException si la firma, el emisor, la expiración o el rol no son válidos. */
    public UsuarioAutenticado validar(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(clave)
                .requireIssuer(emisor)
                .clock(() -> Date.from(reloj.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();
        Rol rol = Rol.desde(claims.get("rol", String.class))
                .orElseThrow(() -> new JwtException("El token no contiene un rol válido."));
        return new UsuarioAutenticado(claims.getSubject(), claims.get("email", String.class),
                claims.get("nombre", String.class), rol);
    }
}

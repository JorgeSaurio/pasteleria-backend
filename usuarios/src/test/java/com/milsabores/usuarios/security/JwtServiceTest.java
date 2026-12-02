package com.milsabores.usuarios.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Date;

import org.junit.jupiter.api.Test;

import com.milsabores.usuarios.model.Rol;
import com.milsabores.usuarios.model.Usuario;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

class JwtServiceTest {

    private static final String SECRETO = Base64.getEncoder().encodeToString(new byte[48]);
    private static final ZoneId ZONA = ZoneId.of("America/Santiago");
    private static final Instant AHORA = Instant.parse("2026-11-29T15:00:00Z");

    private final JwtService servicio = new JwtService(SECRETO, "mil-sabores-usuarios", 15, Clock.fixed(AHORA, ZONA));

    @Test
    void generaUnTokenQueSePuedeValidarConLosDatosDelUsuario() {
        String token = servicio.generar(usuario(null)).token();

        UsuarioAutenticado leido = servicio.validar(token);

        assertThat(leido.run()).isEqualTo("173743882");
        assertThat(leido.rol()).isEqualTo(Rol.ADMINISTRADOR);
    }

    @Test
    void incluyeElDerechoAlDescuentoPorEdad() {
        String token = servicio.generar(usuario(LocalDate.of(1970, 1, 1))).token();
        Claims claims = Jwts.parser().verifyWith(Keys.hmacShaKeyFor(new byte[48]))
                .clock(() -> Date.from(AHORA)).build()
                .parseSignedClaims(token).getPayload();

        assertThat(claims.get("mayor50", Boolean.class)).isTrue();
        assertThat(claims.getExpiration().toInstant()).isEqualTo(AHORA.plusSeconds(15 * 60));
    }

    @Test
    void rechazaUnTokenAlterado() {
        String token = servicio.generar(usuario(null)).token();
        String alterado = token.substring(0, token.length() - 3) + "abc";

        assertThatThrownBy(() -> servicio.validar(alterado)).isInstanceOf(JwtException.class);
    }

    @Test
    void rechazaUnTokenExpirado() {
        String token = servicio.generar(usuario(null)).token();
        JwtService dentroDeUnaHora = new JwtService(SECRETO, "mil-sabores-usuarios", 15,
                Clock.fixed(AHORA.plusSeconds(3600), ZONA));

        assertThatThrownBy(() -> dentroDeUnaHora.validar(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void exigeUnSecretoDeAlMenos256Bits() {
        String corto = Base64.getEncoder().encodeToString(new byte[16]);

        assertThatThrownBy(() -> new JwtService(corto, "x", 15, Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class);
    }

    private static Usuario usuario(LocalDate fechaNacimiento) {
        Usuario u = new Usuario();
        u.setRun("173743882");
        u.setNombre("Jorge");
        u.setEmail("jorgesoto@gmail.com");
        u.setRol(Rol.ADMINISTRADOR);
        u.setFechaNacimiento(fechaNacimiento);
        return u;
    }
}

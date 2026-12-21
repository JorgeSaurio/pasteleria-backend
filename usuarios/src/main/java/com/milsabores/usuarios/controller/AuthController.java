package com.milsabores.usuarios.controller;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.milsabores.usuarios.dto.request.LoginRequestDTO;
import com.milsabores.usuarios.dto.response.SesionResponseDTO;
import com.milsabores.usuarios.service.AuthService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación", description = "Login, renovación y cierre de sesión con JWT")
public class AuthController {

    public static final String COOKIE_RENOVACION = "ms_refresh";
    private static final String RUTA_COOKIE = "/api/v1/auth";

    private final AuthService authService;
    private final boolean cookieSegura;

    public AuthController(AuthService authService,
            @Value("${app.cookie.segura:true}") boolean cookieSegura) {
        this.authService = authService;
        this.cookieSegura = cookieSegura;
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión",
            description = "Devuelve el JWT de acceso y deja el token de renovación en una cookie HttpOnly.")
    public ResponseEntity<SesionResponseDTO> login(@Valid @RequestBody LoginRequestDTO credenciales,
            HttpServletRequest request) {
        return responder(authService.iniciarSesion(credenciales, ipCliente(request)));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renovar la sesión",
            description = "Usa la cookie ms_refresh (la envía el navegador) y la rota. Así la sesión sobrevive a una recarga.")
    public ResponseEntity<SesionResponseDTO> refresh(
            @Parameter(hidden = true) @CookieValue(name = COOKIE_RENOVACION, required = false) String token) {
        return responder(authService.renovar(token));
    }

    @PostMapping("/logout")
    @Operation(summary = "Cerrar sesión", description = "Revoca el token de renovación y borra la cookie.")
    public ResponseEntity<Void> logout(
            @Parameter(hidden = true) @CookieValue(name = COOKIE_RENOVACION, required = false) String token) {
        authService.cerrarSesion(token);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString()).build();
    }

    private ResponseEntity<SesionResponseDTO> responder(AuthService.SesionEmitida sesion) {
        ResponseCookie cookie = cookie(sesion.tokenRenovacion(), sesion.duracionRenovacion());
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie.toString()).body(sesion.respuesta());
    }

    /** HttpOnly: JavaScript no puede leerla (mitiga XSS). SameSite=Strict: no viaja desde otros sitios (mitiga CSRF). */
    private ResponseCookie cookie(String valor, Duration duracion) {
        return ResponseCookie.from(COOKIE_RENOVACION, valor)
                .httpOnly(true)
                .secure(cookieSegura)
                .sameSite("Strict")
                .path(RUTA_COOKIE)
                .maxAge(duracion)
                .build();
    }

    /** IP del cliente para el freno por IP (respeta X-Forwarded-For tras el proxy; primer salto). */
    private static String ipCliente(HttpServletRequest request) {
        String reenviada = request.getHeader("X-Forwarded-For");
        if (reenviada != null && !reenviada.isBlank()) {
            int coma = reenviada.indexOf(',');
            return (coma > 0 ? reenviada.substring(0, coma) : reenviada).trim();
        }
        String real = request.getRemoteAddr();
        return real == null ? "desconocido" : real;
    }
}

package com.milsabores.usuarios.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.milsabores.usuarios.dto.request.LoginRequestDTO;
import com.milsabores.usuarios.dto.response.SesionResponseDTO;
import com.milsabores.usuarios.dto.response.UsuarioResponseDTO;
import com.milsabores.usuarios.exception.DemasiadosIntentosException;
import com.milsabores.usuarios.exception.NoAutorizadoException;
import com.milsabores.usuarios.model.RefreshToken;
import com.milsabores.usuarios.model.Usuario;
import com.milsabores.usuarios.repository.RefreshTokenRepository;
import com.milsabores.usuarios.repository.UsuarioRepository;
import com.milsabores.usuarios.security.JwtService;

/**
 * Inicio de sesión y renovación de tokens.
 * - Token de acceso: JWT de vida corta que el front envía en "Authorization: Bearer".
 * - Token de renovación: valor aleatorio de 256 bits en cookie HttpOnly; en la BD solo queda su hash.
 *   Cada renovación lo revoca y entrega uno nuevo (rotación). Si llega uno ya revocado, se asume robo
 *   y se revocan todas las sesiones del usuario.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private static final int BYTES_TOKEN_RENOVACION = 32;
    private static final String MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos.";
    private static final String MENSAJE_SESION = "Tu sesión expiró. Inicia sesión nuevamente.";

    private final UsuarioRepository usuarioRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LimitadorIntentos limitador;
    private final Clock reloj;
    private final Duration duracionRenovacion;
    private final SecureRandom aleatorio = new SecureRandom();
    private final String hashFicticio;

    public AuthService(UsuarioRepository usuarioRepository, RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder, JwtService jwtService, LimitadorIntentos limitador, Clock reloj,
            @Value("${app.jwt.dias-renovacion}") long diasRenovacion) {
        this.usuarioRepository = usuarioRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.limitador = limitador;
        this.reloj = reloj;
        this.duracionRenovacion = Duration.ofDays(diasRenovacion);
        this.hashFicticio = passwordEncoder.encode("contrasena-ficticia");
    }

    /** Resultado interno: la respuesta JSON más el token de renovación en claro (solo para la cookie). */
    public record SesionEmitida(SesionResponseDTO respuesta, String tokenRenovacion, Duration duracionRenovacion) {}

    @Transactional(noRollbackFor = NoAutorizadoException.class)
    public SesionEmitida iniciarSesion(LoginRequestDTO credenciales, String ip) {
        String email = credenciales.email().trim();

        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(email).orElse(null);
        // Se compara contra un hash ficticio si el correo no existe, para que el tiempo de respuesta
        // no revele qué correos están registrados.
        String hash = usuario == null ? hashFicticio : usuario.getPasswordHash();
        boolean coincide = passwordEncoder.matches(credenciales.password(), hash);

        if (usuario == null || !coincide) {
            // El freno por fuerza bruta SOLO se aplica a intentos fallidos: si llega la contraseña
            // correcta, el dueño inicia sesión igual (un tercero no puede bloquear su cuenta con el correo).
            long esperaSegundos = limitador.segundosBloqueo(email);
            limitador.registrarFallo(email);
            // Freno complementario por IP: limita el credential spraying (muchas cuentas desde una IP).
            long esperaPorIp = limitador.segundosBloqueoPorIp(ip);
            limitador.registrarFalloPorIp(ip);
            long espera = Math.max(esperaSegundos, esperaPorIp);
            if (espera > 0) {
                throw new DemasiadosIntentosException(espera);
            }
            throw new NoAutorizadoException("CREDENCIALES_INVALIDAS", MENSAJE_CREDENCIALES);
        }
        limitador.registrarExito(email);
        limitador.registrarExitoPorIp(ip);
        log.info("[AuthService] Inicio de sesión run={} rol={}", usuario.getRun(), usuario.getRol());
        return emitir(usuario);
    }

    /** noRollbackFor: si se detecta reutilización, la revocación masiva debe quedar guardada. */
    @Transactional(noRollbackFor = NoAutorizadoException.class)
    public SesionEmitida renovar(String tokenRenovacion) {
        if (tokenRenovacion == null || tokenRenovacion.isBlank()) {
            throw new NoAutorizadoException("SIN_SESION", MENSAJE_SESION);
        }
        RefreshToken guardado = refreshTokenRepository.findByTokenHash(hash(tokenRenovacion))
                .orElseThrow(() -> new NoAutorizadoException("SIN_SESION", MENSAJE_SESION));

        if (guardado.isRevocado()) {
            int revocados = refreshTokenRepository.revocarTodos(guardado.getUsuario().getRun());
            log.warn("[AuthService] Reutilización de token de renovación run={} (sesiones revocadas: {})",
                    guardado.getUsuario().getRun(), revocados);
            throw new NoAutorizadoException("SESION_REVOCADA", MENSAJE_SESION);
        }
        if (!guardado.estaVigente(reloj.instant())) {
            throw new NoAutorizadoException("SIN_SESION", MENSAJE_SESION);
        }

        // Revocación atómica: solo una petición gana la rotación. Si otra ya la consumió (0 filas),
        // se trata como reutilización y se revocan todas las sesiones (mitiga el TOCTOU, M4).
        if (refreshTokenRepository.revocarSiVigente(guardado.getId()) == 0) {
            int revocados = refreshTokenRepository.revocarTodos(guardado.getUsuario().getRun());
            log.warn("[AuthService] Rotación concurrente/reutilización run={} (sesiones revocadas: {})",
                    guardado.getUsuario().getRun(), revocados);
            throw new NoAutorizadoException("SESION_REVOCADA", MENSAJE_SESION);
        }
        return emitir(guardado.getUsuario());
    }

    @Transactional
    public void cerrarSesion(String tokenRenovacion) {
        if (tokenRenovacion == null || tokenRenovacion.isBlank()) return;
        refreshTokenRepository.findByTokenHash(hash(tokenRenovacion)).ifPresent(t -> t.setRevocado(true));
    }

    /** Al cambiar la contraseña o eliminar la cuenta, ninguna sesión anterior debe seguir viva. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void revocarSesiones(String run) {
        refreshTokenRepository.revocarTodos(run);
    }

    private SesionEmitida emitir(Usuario usuario) {
        JwtService.TokenEmitido acceso = jwtService.generar(usuario);

        byte[] bytes = new byte[BYTES_TOKEN_RENOVACION];
        aleatorio.nextBytes(bytes);
        String tokenRenovacion = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expira = reloj.instant().plus(duracionRenovacion);
        refreshTokenRepository.save(new RefreshToken(hash(tokenRenovacion), usuario, expira));

        SesionResponseDTO respuesta = new SesionResponseDTO(acceso.token(), "Bearer", acceso.expiraEn(),
                UsuarioResponseDTO.desde(usuario));
        return new SesionEmitida(respuesta, tokenRenovacion, duracionRenovacion);
    }

    static String hash(String valor) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}

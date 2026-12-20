package com.milsabores.usuarios.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Freno contra fuerza bruta en el login.
 * <p>
 * Estrategia (evita el bloqueo de cuenta como DoS): tras N fallos seguidos para un mismo correo se
 * marca la cuenta como "frenada" durante unos minutos, pero SOLO se aplica a intentos fallidos.
 * Si el dueño ingresa la contraseña correcta, inicia sesión igualmente (el contador se limpia): un
 * tercero no puede dejar fuera a un usuario legítimo conociendo solo su correo.
 * <p>
 * Vive en memoria (suficiente para una instancia). Con varias réplicas hay que moverlo a una caché
 * compartida (p. ej. Redis) y complementar con límite por IP (pendiente de endurecimiento).
 */
@Component
public class LimitadorIntentos {

    private record Registro(int fallos, Instant bloqueadoHasta) {}

    private final Map<String, Registro> registros = new ConcurrentHashMap<>();
    private final int maximoFallos;
    private final Duration bloqueo;
    private final Clock reloj;

    public LimitadorIntentos(@Value("${app.login.maximo-fallos:5}") int maximoFallos,
            @Value("${app.login.minutos-bloqueo:5}") long minutosBloqueo, Clock reloj) {
        this.maximoFallos = maximoFallos;
        this.bloqueo = Duration.ofMinutes(minutosBloqueo);
        this.reloj = reloj;
    }

    /**
     * Segundos que faltan para que se libere el freno del correo, o 0 si no está frenado.
     * No lanza excepción: el llamador decide (se usa solo para intentos fallidos).
     */
    public long segundosBloqueo(String email) {
        Registro registro = registros.get(clave(email));
        if (registro == null || registro.bloqueadoHasta() == null) {
            return 0;
        }
        Instant ahora = reloj.instant();
        if (ahora.isBefore(registro.bloqueadoHasta())) {
            return Math.max(0, Duration.between(ahora, registro.bloqueadoHasta()).toSeconds());
        }
        registros.remove(clave(email));
        return 0;
    }

    public void registrarFallo(String email) {
        registros.compute(clave(email), (k, previo) -> {
            int fallos = (previo == null ? 0 : previo.fallos()) + 1;
            Instant hasta = fallos >= maximoFallos ? reloj.instant().plus(bloqueo) : null;
            return new Registro(fallos, hasta);
        });
    }

    public void registrarExito(String email) {
        registros.remove(clave(email));
    }

    private static String clave(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}

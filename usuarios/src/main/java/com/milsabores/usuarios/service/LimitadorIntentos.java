package com.milsabores.usuarios.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.milsabores.usuarios.exception.DemasiadosIntentosException;

/**
 * Freno contra fuerza bruta: tras N fallos seguidos para un mismo correo, bloquea el login
 * durante unos minutos. Vive en memoria (suficiente para una instancia; con varias réplicas
 * habría que moverlo a una caché compartida).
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

    public void verificar(String email) {
        Registro registro = registros.get(clave(email));
        if (registro != null && registro.bloqueadoHasta() != null) {
            Instant ahora = reloj.instant();
            if (ahora.isBefore(registro.bloqueadoHasta())) {
                throw new DemasiadosIntentosException(Duration.between(ahora, registro.bloqueadoHasta()).toSeconds());
            }
            registros.remove(clave(email));
        }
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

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

    static final int MAX_ENTRADAS = 10_000;

    private final Map<String, Registro> registros = new ConcurrentHashMap<>();
    private final Map<String, Registro> registrosPorIp = new ConcurrentHashMap<>();
    private final int maximoFallos;
    private final int maximoFallosPorIp;
    private final Duration bloqueo;
    private final Clock reloj;

    public LimitadorIntentos(@Value("${app.login.maximo-fallos:5}") int maximoFallos,
            @Value("${app.login.maximo-fallos-ip:20}") int maximoFallosPorIp,
            @Value("${app.login.minutos-bloqueo:5}") long minutosBloqueo, Clock reloj) {
        this.maximoFallos = maximoFallos;
        this.maximoFallosPorIp = maximoFallosPorIp;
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
        limpiarSiExcede(registros);
    }

    /**
     * Segundos de freno por IP (credenciales distribuidas entre muchas cuentas desde una misma IP).
     * No frena la contraseña correcta: el llamador solo lo consulta en intentos fallidos.
     */
    public long segundosBloqueoPorIp(String ip) {
        return segundosBloqueoDe(registrosPorIp, clave(ip));
    }

    public void registrarFalloPorIp(String ip) {
        registrarFalloEn(registrosPorIp, clave(ip), maximoFallosPorIp);
        limpiarSiExcede(registrosPorIp);
    }

    private long segundosBloqueoDe(Map<String, Registro> mapa, String clave) {
        Registro registro = mapa.get(clave);
        if (registro == null || registro.bloqueadoHasta() == null) {
            return 0;
        }
        Instant ahora = reloj.instant();
        if (ahora.isBefore(registro.bloqueadoHasta())) {
            return Math.max(0, Duration.between(ahora, registro.bloqueadoHasta()).toSeconds());
        }
        mapa.remove(clave);
        return 0;
    }

    private void registrarFalloEn(Map<String, Registro> mapa, String clave, int maximo) {
        mapa.compute(clave, (k, previo) -> {
            int fallos = (previo == null ? 0 : previo.fallos()) + 1;
            Instant hasta = fallos >= maximo ? reloj.instant().plus(bloqueo) : null;
            return new Registro(fallos, hasta);
        });
    }

    public void registrarExito(String email) {
        registros.remove(clave(email));
    }

    public void registrarExitoPorIp(String ip) {
        registrosPorIp.remove(clave(ip));
    }

    /**
     * Evita que los mapas crezcan sin límite ante un ataque de fuerza bruta que use correos/IPs
     * aleatorios (cada clave nueva sería una entrada permanente). Al superar el tope se descartan las
     * entradas ya expiradas; si aún quedan demasiadas, se vacía el mapa (peor caso: se reinicia el
     * conteo de algún atacante, preferible a un OOM).
     */
    private void limpiarSiExcede(Map<String, Registro> mapa) {
        if (mapa.size() <= MAX_ENTRADAS) {
            return;
        }
        Instant ahora = reloj.instant();
        mapa.entrySet().removeIf(e -> {
            Registro r = e.getValue();
            return r != null && r.bloqueadoHasta() != null && !ahora.isBefore(r.bloqueadoHasta());
        });
        if (mapa.size() > MAX_ENTRADAS) {
            mapa.clear();
        }
    }

    private static String clave(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /** Solo para pruebas: cantidad de entradas retenidas en cada mapa. */
    int entradasCorreo() {
        return registros.size();
    }

    int entradasIp() {
        return registrosPorIp.size();
    }
}

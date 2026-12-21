package com.milsabores.usuarios.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

/** M3: el freno por IP detiene el credential spraying (muchas cuentas desde una misma IP). */
class LimitadorIntentosTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void elFrenoPorIpSaltaTrasElMaximoAunqueCambienLosCorreos() {
        // correo: máximo alto (no interfiere); IP: máximo 3.
        LimitadorIntentos limitador = new LimitadorIntentos(1000, 3, 5, RELOJ);

        limitador.registrarFalloPorIp("203.0.113.9");
        limitador.registrarFalloPorIp("203.0.113.9");
        limitador.registrarFalloPorIp("203.0.113.9");

        // Aunque el correo sea distinto cada vez, la IP ya está frenada.
        assertThat(limitador.segundosBloqueoPorIp("203.0.113.9")).isGreaterThan(0);
        assertThat(limitador.segundosBloqueoPorIp("198.51.100.1")).isZero();
    }

    @Test
    void elExitoPorIpLimpiaElFreno() {
        LimitadorIntentos limitador = new LimitadorIntentos(1000, 2, 5, RELOJ);
        limitador.registrarFalloPorIp("203.0.113.9");
        limitador.registrarFalloPorIp("203.0.113.9");
        assertThat(limitador.segundosBloqueoPorIp("203.0.113.9")).isGreaterThan(0);

        limitador.registrarExitoPorIp("203.0.113.9");
        assertThat(limitador.segundosBloqueoPorIp("203.0.113.9")).isZero();
    }

    /** El mapa por IP no debe crecer sin límite ante correos/IPs aleatorios (memoria). */
    @Test
    void losMapasNoCrecenSinLimite() {
        LimitadorIntentos limitador = new LimitadorIntentos(1000, 1000, 5, RELOJ);

        int total = LimitadorIntentos.MAX_ENTRADAS + 500;
        for (int i = 0; i < total; i++) {
            limitador.registrarFalloPorIp("10.0." + (i / 256) + "." + (i % 256));
        }

        assertThat(limitador.entradasIp()).isLessThanOrEqualTo(LimitadorIntentos.MAX_ENTRADAS);
    }
}

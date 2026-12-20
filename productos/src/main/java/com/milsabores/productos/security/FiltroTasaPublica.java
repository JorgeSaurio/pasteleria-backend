package com.milsabores.productos.security;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Freno simple de tasa por IP en la ventana de un minuto (mitiga M1: abuso/DoS de los endpoints
 * públicos de checkout, cupones y catálogo).
 * <p>
 * Ventana fija en memoria: suficiente para una instancia. Con varias réplicas hay que moverlo a una
 * caché compartida (p. ej. Redis) para que el límite sea global.
 */
@Component
public class FiltroTasaPublica extends OncePerRequestFilter {

    private record Ventana(long inicioSegundo, int cuenta) {}

    private final Map<String, Ventana> porIp = new ConcurrentHashMap<>();
    private final int maximoPorMinuto;

    public FiltroTasaPublica(@Value("${app.rate.publico.max-por-minuto:120}") int maximoPorMinuto) {
        this.maximoPorMinuto = maximoPorMinuto;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!esRutaLimitada(request)) {
            chain.doFilter(request, response);
            return;
        }

        String ip = ipDelCliente(request);
        long ahora = Instant.now().getEpochSecond();
        long ventanaActual = ahora / 60;

        int cuenta = porIp.compute(ip, (k, previa) -> {
            if (previa == null || previa.inicioSegundo() != ventanaActual) {
                return new Ventana(ventanaActual, 1);
            }
            return new Ventana(ventanaActual, previa.cuenta() + 1);
        }).cuenta();

        // Limpieza perezosa: evita crecer sin límite con IPs de ventanas viejas.
        if (porIp.size() > 10_000) {
            porIp.entrySet().removeIf(e -> e.getValue().inicioSegundo() != ventanaActual);
        }

        if (cuenta > maximoPorMinuto) {
            long segundosParaReset = 60 - (ahora % 60);
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(segundosParaReset));
            RespuestaErrorSeguridad.escribir(response, 429, "DEMASIADAS_SOLICITUDES",
                    "Demasiadas solicitudes. Inténtalo en un momento.");
            return;
        }

        chain.doFilter(request, response);
    }

    private static boolean esRutaLimitada(HttpServletRequest request) {
        String ruta = request.getRequestURI();
        if (ruta == null) return false;
        String metodo = request.getMethod();
        if ("/api/v1/boletas".equals(ruta) && "POST".equals(metodo)) return true;
        if (ruta.startsWith("/api/v1/cupones/")) return true;
        if (ruta.startsWith("/api/v1/productos") && !ruta.startsWith("/api/v1/productos/criticos")) return true;
        return false;
    }

    private static String ipDelCliente(HttpServletRequest request) {
        String reenviada = request.getHeader("X-Forwarded-For");
        if (reenviada != null && !reenviada.isBlank()) {
            int coma = reenviada.indexOf(',');
            return (coma > 0 ? reenviada.substring(0, coma) : reenviada).trim();
        }
        String real = request.getRemoteAddr();
        return real == null ? "desconocido" : real;
    }
}

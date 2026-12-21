package com.milsabores.productos.security;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Resuelve la IP del cliente para los frenos (rate limiting / login) sin confiar ciegamente en
 * cabeceras que el cliente puede falsificar.
 * <p>
 * Solo se lee {@code X-Forwarded-For} cuando la conexión TCP directa proviene de un proxy de
 * confianza (lista blanca {@code app.proxy.confiar}). Si un atacante envía {@code X-Forwarded-For}
 * directamente (sin proxy delante) su valor se ignora y se usa la IP real de la conexión. Esto evita
 * que rotar esa cabecera sortee el límite de tasa o el freno de login por IP.
 */
public final class IpCliente {

    private IpCliente() {
    }

    public static String resolver(HttpServletRequest request, Set<String> proxiesDeConfianza) {
        String remota = request.getRemoteAddr();
        if (remota == null || remota.isBlank()) {
            remota = "desconocido";
        }
        // Sin proxies de confianza configurados, la cabecera nunca es fiable.
        if (proxiesDeConfianza == null || proxiesDeConfianza.isEmpty() || !proxiesDeConfianza.contains(remota)) {
            return remota;
        }
        String reenviada = request.getHeader("X-Forwarded-For");
        if (reenviada != null && !reenviada.isBlank()) {
            int coma = reenviada.indexOf(',');
            String primera = (coma > 0 ? reenviada.substring(0, coma) : reenviada).trim();
            if (!primera.isEmpty()) {
                return primera;
            }
        }
        return remota;
    }

    /** Parsea la lista de proxies de confianza (separados por coma) a un conjunto inmutable. */
    public static Set<String> parsearProxies(String csv) {
        if (csv == null || csv.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }
}

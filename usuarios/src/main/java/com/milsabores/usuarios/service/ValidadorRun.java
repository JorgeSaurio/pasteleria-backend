package com.milsabores.usuarios.service;

import java.util.Locale;
import java.util.Optional;

/** Validación del RUN chileno con dígito verificador (módulo 11), igual que utils/validaciones.ts del front. */
public final class ValidadorRun {

    private static final String FORMATO = "^\\d{6,8}[0-9K]$";

    private ValidadorRun() {}

    public static String limpiar(String run) {
        return run == null ? "" : run.replaceAll("[^0-9kK]", "").toUpperCase(Locale.ROOT);
    }

    /** Devuelve el mensaje de error, o vacío si el RUN es válido. */
    public static Optional<String> validar(String run) {
        String limpio = limpiar(run);
        if (limpio.isEmpty()) return Optional.of("El RUN es obligatorio.");
        if (!limpio.matches(FORMATO)) return Optional.of("Formato inválido. Ejemplo: 12345678K");
        String cuerpo = limpio.substring(0, limpio.length() - 1);
        char dv = limpio.charAt(limpio.length() - 1);
        return calcularDv(cuerpo) == dv ? Optional.empty() : Optional.of("El RUN no es válido, por favor revísalo.");
    }

    static char calcularDv(String cuerpo) {
        int suma = 0;
        int multiplicador = 2;
        for (int i = cuerpo.length() - 1; i >= 0; i--) {
            suma += Character.getNumericValue(cuerpo.charAt(i)) * multiplicador;
            multiplicador = multiplicador == 7 ? 2 : multiplicador + 1;
        }
        int resultado = 11 - (suma % 11);
        if (resultado == 11) return '0';
        if (resultado == 10) return 'K';
        return Character.forDigit(resultado, 10);
    }
}

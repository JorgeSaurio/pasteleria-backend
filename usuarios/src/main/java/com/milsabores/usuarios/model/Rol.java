package com.milsabores.usuarios.model;

import java.util.Locale;
import java.util.Optional;

public enum Rol {
    ADMINISTRADOR,
    VENDEDOR,
    CLIENTE;

    /** Acepta "ADMINISTRADOR" o "Administrador" (como lo muestra el front). */
    public static Optional<Rol> desde(String texto) {
        if (texto == null || texto.isBlank()) return Optional.empty();
        try {
            return Optional.of(Rol.valueOf(texto.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}

package com.milsabores.productos.exception;

import java.util.Map;

public class ConflictException extends RuntimeException {

    private final Map<String, String> errores;

    public ConflictException(String mensaje) {
        this(mensaje, null);
    }

    public ConflictException(String mensaje, Map<String, String> errores) {
        super(mensaje);
        this.errores = errores;
    }

    public Map<String, String> getErrores() {
        return errores;
    }
}

package com.milsabores.usuarios.exception;

/** 401: credenciales incorrectas o token de renovación inválido. */
public class NoAutorizadoException extends RuntimeException {

    private final String codigo;

    public NoAutorizadoException(String codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    public String getCodigo() {
        return codigo;
    }
}

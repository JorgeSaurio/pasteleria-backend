package com.milsabores.usuarios.exception;

/** 429: se superó el máximo de intentos de inicio de sesión fallidos. */
public class DemasiadosIntentosException extends RuntimeException {

    private final long segundosEspera;

    public DemasiadosIntentosException(long segundosEspera) {
        super("Demasiados intentos fallidos. Espera " + Math.max(1, segundosEspera / 60) + " minuto(s) e inténtalo nuevamente.");
        this.segundosEspera = segundosEspera;
    }

    public long getSegundosEspera() {
        return segundosEspera;
    }
}

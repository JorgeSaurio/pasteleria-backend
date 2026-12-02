package com.milsabores.usuarios.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ValidadorRunTest {

    @Test
    void aceptaRunConPuntosGuionYDigitoK() {
        assertThat(ValidadorRun.validar("17.374.388-2")).isEmpty();
        assertThat(ValidadorRun.limpiar("17.374.388-2")).isEqualTo("173743882");
        assertThat(ValidadorRun.calcularDv("10000013")).isEqualTo('K');
    }

    @Test
    void rechazaDigitoVerificadorIncorrecto() {
        assertThat(ValidadorRun.validar("173743881")).contains("El RUN no es válido, por favor revísalo.");
    }

    @Test
    void rechazaVacioYFormatoInvalido() {
        assertThat(ValidadorRun.validar("")).contains("El RUN es obligatorio.");
        assertThat(ValidadorRun.validar("12")).isPresent();
    }
}

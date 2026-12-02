package com.milsabores.productos.dto.response;

/** Misma forma que ResultadoCupon del front. "porcentaje" va de 0 a 1 (0.1 = 10 %). */
public record CuponResponseDTO(boolean valido, String codigo, double porcentaje, String mensaje) {
}

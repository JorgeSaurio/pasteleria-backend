package com.milsabores.productos.dto.response;

import java.util.Map;

/** Misma forma que espera clienteHttp.ts del front: { codigo, mensaje, errores }. */
public record ErrorResponseDTO(String codigo, String mensaje, Map<String, String> errores) {
}

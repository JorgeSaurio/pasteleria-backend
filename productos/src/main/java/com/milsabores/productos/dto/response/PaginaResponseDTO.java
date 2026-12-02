package com.milsabores.productos.dto.response;

import java.util.List;

/** Misma forma que Pagina<T> del front: { items, total, pagina, tamanoPagina }. */
public record PaginaResponseDTO<T>(List<T> items, int total, int pagina, int tamanoPagina) {
}

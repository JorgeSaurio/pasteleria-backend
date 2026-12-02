package com.milsabores.usuarios.dto.response;

import java.time.Instant;

/**
 * Respuesta de login y refresh. El token de acceso viaja en el cuerpo (el front lo guarda solo en
 * memoria); el token de renovación viaja aparte, en una cookie HttpOnly que JavaScript no puede leer.
 */
public record SesionResponseDTO(String accessToken, String tipo, Instant expiraEn, UsuarioResponseDTO usuario) {
}

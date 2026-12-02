package com.milsabores.usuarios.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequestDTO(
        @NotBlank(message = "Ingresa tu correo.") @Size(max = 100) String email,
        @NotBlank(message = "Ingresa tu contraseña.") @Size(max = 100) String password) {
}

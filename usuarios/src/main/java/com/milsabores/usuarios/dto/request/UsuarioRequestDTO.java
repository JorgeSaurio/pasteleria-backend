package com.milsabores.usuarios.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Un solo DTO para registro, creación/edición por el administrador y edición del perfil.
 * Las reglas que dependen del caso (RUN y contraseña obligatorios al crear, rol solo para el
 * administrador) se aplican en UsuarioService. Las reglas son las mismas del front (RF-01).
 */
public record UsuarioRequestDTO(
        @Size(max = 12, message = "El RUN admite máximo 12 caracteres.")
        String run,

        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 50, message = "El nombre no debe superar los 50 caracteres.")
        String nombre,

        @NotBlank(message = "Los apellidos son obligatorios.")
        @Size(max = 100, message = "Los apellidos no deben superar los 100 caracteres.")
        String apellidos,

        @NotBlank(message = "El correo es obligatorio.")
        @Size(max = 100, message = "El correo no debe superar los 100 caracteres.")
        @Pattern(regexp = "^[a-zA-Z0-9._%+-]+@(duoc\\.cl|profesor\\.duoc\\.cl|gmail\\.com)$",
                message = "Solo se permiten correos @duoc.cl, @profesor.duoc.cl o @gmail.com.")
        String email,

        // Opcional en edición: vacío = "sin cambio" (se valida en UsuarioService). Si viene, exige
        // 12-128 caracteres combinando letras y números (alineado con el front, RF-01).
        @Pattern(regexp = "^$|^(?=.*[A-Za-z])(?=.*\\d).{12,128}$",
                message = "La contraseña debe tener entre 12 y 128 caracteres y combinar letras y números.")
        String password,

        @Past(message = "La fecha de nacimiento debe ser anterior a hoy.")
        LocalDate fechaNacimiento,

        @Pattern(regexp = "^$|^(\\+56)?9[0-9]{8}$", message = "Formato válido: +56912345678")
        String telefono,

        @NotBlank(message = "Selecciona una región.") @Size(max = 100)
        String region,

        @NotBlank(message = "Selecciona una comuna.") @Size(max = 100)
        String comuna,

        @NotBlank(message = "La dirección es obligatoria.")
        @Size(max = 300, message = "La dirección no debe superar los 300 caracteres.")
        String direccion,

        String rol) {
}

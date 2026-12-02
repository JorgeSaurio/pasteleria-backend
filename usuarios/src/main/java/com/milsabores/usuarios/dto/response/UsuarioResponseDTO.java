package com.milsabores.usuarios.dto.response;

import java.time.LocalDate;

import com.milsabores.usuarios.model.Usuario;

/** Vista pública del usuario: nunca incluye el hash de la contraseña. */
public record UsuarioResponseDTO(
        String run,
        String nombre,
        String apellidos,
        String email,
        LocalDate fechaNacimiento,
        String telefono,
        String region,
        String comuna,
        String direccion,
        String rol) {

    public static UsuarioResponseDTO desde(Usuario u) {
        return new UsuarioResponseDTO(u.getRun(), u.getNombre(), u.getApellidos(), u.getEmail(),
                u.getFechaNacimiento(), u.getTelefono(), u.getRegion(), u.getComuna(), u.getDireccion(),
                u.getRol().name());
    }
}

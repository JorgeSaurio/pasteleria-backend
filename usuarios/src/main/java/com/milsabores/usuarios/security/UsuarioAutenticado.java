package com.milsabores.usuarios.security;

import com.milsabores.usuarios.model.Rol;

/** Datos del usuario leídos desde el JWT ya verificado. */
public record UsuarioAutenticado(String run, String email, String nombre, Rol rol) {
}

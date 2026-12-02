package com.milsabores.productos.security;

/** Datos del usuario que viajan firmados en el JWT. Se obtienen sin consultar al microservicio usuarios. */
public record UsuarioAutenticado(String run, String email, String nombre, Rol rol, boolean mayor50) {

    public boolean esPersonal() {
        return rol == Rol.ADMINISTRADOR || rol == Rol.VENDEDOR;
    }
}

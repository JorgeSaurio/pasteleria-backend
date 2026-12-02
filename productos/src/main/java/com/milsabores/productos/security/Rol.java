package com.milsabores.productos.security;

/** Roles emitidos por el microservicio usuarios dentro del JWT (claim "rol"). */
public enum Rol {
    ADMINISTRADOR,
    VENDEDOR,
    CLIENTE
}

package com.milsabores.productos.security;

import java.io.IOException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Respuestas 401/403 con la misma forma { codigo, mensaje, errores } que el resto de la API. */
public class RespuestaErrorSeguridad implements AuthenticationEntryPoint, AccessDeniedHandler {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        escribir(response, HttpServletResponse.SC_UNAUTHORIZED, "NO_AUTENTICADO",
                "Debes iniciar sesión para acceder a este recurso.");
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
            throws IOException {
        escribir(response, HttpServletResponse.SC_FORBIDDEN, "ACCESO_DENEGADO",
                "No tienes permisos para realizar esta acción.");
    }

    /** Los textos son constantes del servidor (sin comillas ni datos del usuario), por eso el JSON se arma a mano. */
    static void escribir(HttpServletResponse response, int estado, String codigo, String mensaje) throws IOException {
        response.setStatus(estado);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"codigo\":\"" + codigo + "\",\"mensaje\":\"" + mensaje + "\",\"errores\":null}");
    }
}

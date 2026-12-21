package com.milsabores.productos.security;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Rechaza con 413 los cuerpos de request que declaren un Content-Length mayor al límite (B5).
 * Limita el consumo de memoria por JSON gigantes. Complementa (no reemplaza) los límites de Tomcat.
 */
@Component
public class FiltroTamanoRequest extends OncePerRequestFilter {

    private final long maximoBytes;

    public FiltroTamanoRequest(@Value("${app.http.max-request-bytes:1048576}") long maximoBytes) {
        this.maximoBytes = maximoBytes;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long declarado = request.getContentLengthLong();
        if (declarado > maximoBytes) {
            RespuestaErrorSeguridad.escribir(response, 413, "SOLICITUD_DEMASIADO_GRANDE",
                    "El cuerpo de la solicitud es demasiado grande.");
            return;
        }
        chain.doFilter(request, response);
    }
}

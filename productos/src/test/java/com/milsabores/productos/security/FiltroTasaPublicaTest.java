package com.milsabores.productos.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** M1: el filtro de tasa debe cortar con 429 al superar el máximo por minuto desde la misma IP. */
class FiltroTasaPublicaTest {

    @Test
    void cortaCon429AlSuperarElMaximoPorMinuto() throws Exception {
        FiltroTasaPublica filtro = new FiltroTasaPublica(2, "");

        MockHttpServletResponse r1 = ejecutar(filtro);
        MockHttpServletResponse r2 = ejecutar(filtro);
        MockHttpServletResponse r3 = ejecutar(filtro);

        assertThat(r1.getStatus()).isEqualTo(200);
        assertThat(r2.getStatus()).isEqualTo(200);
        // La tercera supera el máximo (2) dentro de la misma ventana de un minuto.
        assertThat(r3.getStatus()).isEqualTo(429);
        assertThat(r3.getHeader("Retry-After")).isNotNull();
    }

    @Test
    void noLimitaRutasFueraDelAlcance() throws Exception {
        FiltroTasaPublica filtro = new FiltroTasaPublica(1, "");
        // /auth/login no es una ruta limitada por este filtro de productos.
        for (int i = 0; i < 5; i++) {
            MockHttpServletResponse r = ejecutar(filtro, "GET", "/api/v1/categorias");
            assertThat(r.getStatus()).isEqualTo(200);
        }
    }

    /** Sin proxy de confianza, rotar X-Forwarded-For NO evade el límite (se usa la IP real). */
    @Test
    void noSeEvadeElLimiteFalsificandoXForwardedFor() throws Exception {
        FiltroTasaPublica filtro = new FiltroTasaPublica(2, "");

        MockHttpServletResponse r1 = ejecutarConCabecera(filtro, "1.1.1.1");
        MockHttpServletResponse r2 = ejecutarConCabecera(filtro, "2.2.2.2");
        MockHttpServletResponse r3 = ejecutarConCabecera(filtro, "3.3.3.3");

        assertThat(r1.getStatus()).isEqualTo(200);
        assertThat(r2.getStatus()).isEqualTo(200);
        // Aunque cambie la cabecera, la IP real (remota) es la misma: la tercera corta.
        assertThat(r3.getStatus()).isEqualTo(429);
    }

    private MockHttpServletResponse ejecutar(FiltroTasaPublica filtro) throws Exception {
        return ejecutar(filtro, "POST", "/api/v1/boletas");
    }

    private MockHttpServletResponse ejecutar(FiltroTasaPublica filtro, String metodo, String ruta) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(metodo, ruta);
        request.setRemoteAddr("203.0.113.7");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filtro.doFilter(request, response, new MockFilterChain());
        return response;
    }

    private MockHttpServletResponse ejecutarConCabecera(FiltroTasaPublica filtro, String xff) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/boletas");
        request.setRemoteAddr("203.0.113.7");
        request.addHeader("X-Forwarded-For", xff);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filtro.doFilter(request, response, new MockFilterChain());
        return response;
    }
}

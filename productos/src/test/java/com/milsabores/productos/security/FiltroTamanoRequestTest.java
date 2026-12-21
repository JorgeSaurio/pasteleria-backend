package com.milsabores.productos.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** B5: rechazo 413 de cuerpos que declaran un Content-Length por encima del límite. */
class FiltroTamanoRequestTest {

    @Test
    void rechazaCon413CuandoElCuerpoExcedeElLimite() throws Exception {
        FiltroTamanoRequest filtro = new FiltroTamanoRequest(10);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/boletas");
        request.setContent(new byte[50]); // 50 bytes > 10

        MockHttpServletResponse response = new MockHttpServletResponse();
        filtro.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(413);
    }

    @Test
    void permiteCuerposDentroDelLimite() throws Exception {
        FiltroTamanoRequest filtro = new FiltroTamanoRequest(100);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/boletas");
        request.setContent(new byte[10]);

        MockHttpServletResponse response = new MockHttpServletResponse();
        filtro.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(200);
    }
}

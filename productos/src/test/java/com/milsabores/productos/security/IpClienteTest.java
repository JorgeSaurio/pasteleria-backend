package com.milsabores.productos.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/** La IP solo se toma de X-Forwarded-For cuando la conexión viene de un proxy de confianza. */
class IpClienteTest {

    @Test
    void sinProxyDeConfianzaIgnoraLaCabecera() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.7");
        request.addHeader("X-Forwarded-For", "9.9.9.9");

        assertThat(IpCliente.resolver(request, Set.of())).isEqualTo("203.0.113.7");
    }

    @Test
    void conProxyDeConfianzaUsaLaPrimeraIpReenviada() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.5");
        request.addHeader("X-Forwarded-For", "198.51.100.23, 10.0.0.5");

        assertThat(IpCliente.resolver(request, Set.of("10.0.0.5"))).isEqualTo("198.51.100.23");
    }

    @Test
    void conexionDeIpNoConfiableIgnoraLaCabeceraAunqueHayaLista() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.7");
        request.addHeader("X-Forwarded-For", "9.9.9.9");

        assertThat(IpCliente.resolver(request, Set.of("10.0.0.5"))).isEqualTo("203.0.113.7");
    }

    @Test
    void parsearProxiesSeparaPorComaYDescartaVacios() {
        assertThat(IpCliente.parsearProxies(" 10.0.0.5 , ,10.0.0.6 ")).containsExactlyInAnyOrder("10.0.0.5", "10.0.0.6");
        assertThat(IpCliente.parsearProxies("")).isEmpty();
        assertThat(IpCliente.parsearProxies(null)).isEmpty();
    }
}

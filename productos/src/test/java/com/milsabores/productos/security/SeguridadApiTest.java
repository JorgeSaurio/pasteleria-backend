package com.milsabores.productos.security;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

/** Prueba de integración: levanta Spring con H2 y verifica las reglas de acceso por rol. */
@SpringBootTest
@TestPropertySource(properties = {
        "app.jwt.secreto=bWlsLXNhYm9yZXMtcHJ1ZWJhcy1zZWNyZXRvLWZpam8tMzJi",
        "productos.cargar-datos-iniciales=true",
        "app.rate.publico.max-por-minuto=100000"
})
class SeguridadApiTest {

    private static final String PRODUCTO_NUEVO = """
            {"id":"ZZ001","nombre":"Kuchen de Prueba","categoriaId":"tradicional","precio":9000,"stock":5,"stockCritico":2}
            """;

    @Autowired
    private WebApplicationContext contexto;

    @Value("${app.jwt.secreto}")
    private String secreto;

    @Value("${app.jwt.emisor}")
    private String emisor;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @Test
    void catalogoEsPublico() throws Exception {
        mvc.perform(get("/api/v1/productos")).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(16));
    }

    @Test
    void crearProductoSinTokenResponde401() throws Exception {
        mvc.perform(post("/api/v1/productos").contentType(MediaType.APPLICATION_JSON).content(PRODUCTO_NUEVO))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    void vendedorNoPuedeCrearProductos() throws Exception {
        mvc.perform(post("/api/v1/productos").header(HttpHeaders.AUTHORIZATION, bearer("VENDEDOR", 15))
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUCTO_NUEVO))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
    }

    @Test
    void administradorCreaYEliminaProductos() throws Exception {
        String token = bearer("ADMINISTRADOR", 15);
        mvc.perform(post("/api/v1/productos").header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUCTO_NUEVO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("ZZ001"));
        mvc.perform(delete("/api/v1/productos/ZZ001").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNoContent());
    }

    @Test
    void rechazaImagenesQueNoSeanHttps() throws Exception {
        String conScript = PRODUCTO_NUEVO.replace("\"stock\"", "\"imagen\":\"javascript:alert(1)\",\"stock\"");
        mvc.perform(post("/api/v1/productos").header(HttpHeaders.AUTHORIZATION, bearer("ADMINISTRADOR", 15))
                        .contentType(MediaType.APPLICATION_JSON).content(conScript))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.imagen").exists());
    }

    @Test
    void vendedorVeLasBoletasPeroUnClienteNo() throws Exception {
        mvc.perform(get("/api/v1/boletas").header(HttpHeaders.AUTHORIZATION, bearer("VENDEDOR", 15)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/boletas").header(HttpHeaders.AUTHORIZATION, bearer("CLIENTE", 15)))
                .andExpect(status().isForbidden());
    }

    @Test
    void tokenExpiradoResponde401AunqueLaRutaSeaPublica() throws Exception {
        mvc.perform(get("/api/v1/productos").header(HttpHeaders.AUTHORIZATION, bearer("CLIENTE", -1)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("TOKEN_INVALIDO"));
    }

    @Test
    void tokenFirmadoConOtraClaveEsRechazado() throws Exception {
        SecretKey otraClave = Keys.hmacShaKeyFor(new byte[32]);
        String falso = Jwts.builder().subject("1").issuer(emisor).claim("rol", "ADMINISTRADOR")
                .expiration(Date.from(Instant.now().plus(5, ChronoUnit.MINUTES))).signWith(otraClave).compact();

        mvc.perform(get("/api/v1/boletas").header(HttpHeaders.AUTHORIZATION, "Bearer " + falso))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void compraDeInvitadoSeRegistraConCodigoUuid() throws Exception {
        String compra = """
                {"items":[{"productoId":"PI001","cantidad":1}],"cupon":"FELICES50",
                 "cliente":{"nombre":"Ana","apellidos":"Pérez","email":"ana@gmail.com"},
                 "envio":{"calle":"Av. Siempre Viva 123","region":"Región Metropolitana","comuna":"Santiago"},
                 "medioPago":"TARJETA"}
                """;
        mvc.perform(post("/api/v1/boletas").contentType(MediaType.APPLICATION_JSON).content(compra))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PAGADA"))
                .andExpect(jsonPath("$.descuento").value(500))
                .andExpect(jsonPath("$.id").isString());
    }

    @Test
    void compraConDatosIncompletosDevuelveErroresPorCampo() throws Exception {
        String compra = """
                {"items":[],"cliente":{"nombre":"","apellidos":"P","email":"no-es-correo"},
                 "envio":{"calle":"x","region":"RM","comuna":"Stgo"},"medioPago":"TARJETA"}
                """;
        mvc.perform(post("/api/v1/boletas").contentType(MediaType.APPLICATION_JSON).content(compra))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.errores['cliente.email']").exists());
    }

    @Test
    void laRespuestaIncluyeCabecerasDeSeguridad() throws Exception {
        mvc.perform(get("/api/v1/productos"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().exists("Referrer-Policy"))
                .andExpect(header().exists("Content-Security-Policy"))
                .andExpect(header().exists("Permissions-Policy"))
                .andExpect(header().string("Cross-Origin-Opener-Policy", "same-origin"))
                .andExpect(header().string("Cross-Origin-Resource-Policy", "same-site"));
    }

    @Test
    void swaggerYOpenApiQuedanCerradosPorDefecto() throws Exception {
        // app.docs.habilitado=false por defecto: no se expone documentación ni diagnóstico sin JWT.
        mvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isUnauthorized());
    }

    @Test
    void paginacionAplicaelTopeMaximo() throws Exception {
        // M2: un tamanoPagina abusivo se recorta al máximo permitido (100).
        mvc.perform(get("/api/v1/productos").param("tamanoPagina", "100000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tamanoPagina").value(100));
    }

    private String bearer(String rol, long minutos) {
        SecretKey clave = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secreto));
        Instant ahora = Instant.now();
        String token = Jwts.builder()
                .subject("173743882")
                .issuer(emisor)
                .claim("rol", rol)
                .claim("email", "prueba@duoc.cl")
                .claim("nombre", "Prueba")
                .issuedAt(Date.from(ahora.minus(2, ChronoUnit.MINUTES)))
                .expiration(Date.from(ahora.plus(minutos, ChronoUnit.MINUTES)))
                .signWith(clave)
                .compact();
        return "Bearer " + token;
    }
}

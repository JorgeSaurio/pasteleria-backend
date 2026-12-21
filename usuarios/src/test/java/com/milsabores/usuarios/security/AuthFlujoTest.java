package com.milsabores.usuarios.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.milsabores.usuarios.controller.AuthController;

import jakarta.servlet.http.Cookie;

/** Flujo completo de autenticación contra la aplicación real (H2 en memoria). */
@SpringBootTest
@TestPropertySource(properties = {
        "app.jwt.secreto=bWlsLXNhYm9yZXMtcHJ1ZWJhcy1zZWNyZXRvLWZpam8tMzJi",
        "usuarios.cargar-datos-iniciales=true",
        "app.cookie.segura=false",
        "app.login.maximo-fallos-ip=100000"
})
class AuthFlujoTest {

    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @Test
    void loginCorrectoEntregaJwtYCookieHttpOnlyStrict() throws Exception {
        MockHttpServletResponse respuesta = login("jorgesoto@gmail.com", "admin1");

        assertThat(respuesta.getStatus()).isEqualTo(200);
        assertThat(respuesta.getContentAsString()).contains("\"rol\":\"ADMINISTRADOR\"").doesNotContain("password");
        String setCookie = respuesta.getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).contains("ms_refresh=", "HttpOnly", "SameSite=Strict", "Path=/api/v1/auth");
    }

    @Test
    void loginIncorrectoResponde401ConMensajeGenerico() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"jorgesoto@gmail.com\",\"password\":\"mala\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Correo o contraseña incorrectos."));
    }

    @Test
    void trasCincoFallosUnIntentoFallidoQuedaFrenadoConRetryAfter() throws Exception {
        for (int i = 0; i < 5; i++) {
            login("noexiste@gmail.com", "x");
        }
        MockHttpServletResponse respuesta = login("noexiste@gmail.com", "x");
        assertThat(respuesta.getStatus()).isEqualTo(429);
        assertThat(respuesta.getHeader(HttpHeaders.RETRY_AFTER)).isNotBlank();
    }

    @Test
    void elFrenoNoBloqueaAlDuenoQueIngresaSuPasswordCorrecta() throws Exception {
        // Un tercero fuerza fallos sobre el correo del administrador...
        for (int i = 0; i < 6; i++) {
            login("jorgesoto@gmail.com", "incorrecta");
        }
        // ...pero el dueño con la contraseña correcta sigue entrando (no es un bloqueo de cuenta).
        assertThat(login("jorgesoto@gmail.com", "admin1").getStatus()).isEqualTo(200);
    }

    @Test
    void refreshRotaLaCookieYDetectaLaReutilizacion() throws Exception {
        Cookie original = cookieDe(login("cliente@gmail.com", "cliente1"));

        MockHttpServletResponse renovada = mvc.perform(post("/api/v1/auth/refresh").cookie(original))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andReturn().getResponse();
        Cookie nueva = cookieDe(renovada);
        assertThat(nueva.getValue()).isNotEqualTo(original.getValue());

        mvc.perform(post("/api/v1/auth/refresh").cookie(original))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SESION_REVOCADA"));
        mvc.perform(post("/api/v1/auth/refresh").cookie(nueva)).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshSinCookieResponde401() throws Exception {
        mvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevocaLaSesion() throws Exception {
        Cookie cookie = cookieDe(login("vendedor@duoc.cl", "vende1"));

        mvc.perform(post("/api/v1/auth/logout").cookie(cookie)).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/refresh").cookie(cookie)).andExpect(status().isUnauthorized());
    }

    @Test
    void soloElAdministradorListaUsuarios() throws Exception {
        mvc.perform(get("/api/v1/usuarios")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/usuarios").header(HttpHeaders.AUTHORIZATION, bearer("vendedor@duoc.cl", "vende1")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/usuarios").header(HttpHeaders.AUTHORIZATION, bearer("jorgesoto@gmail.com", "admin1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").isNumber());
    }

    @Test
    void cualquierUsuarioAutenticadoVeSuPerfil() throws Exception {
        mvc.perform(get("/api/v1/usuarios/me").header(HttpHeaders.AUTHORIZATION, bearer("cliente@gmail.com", "cliente1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.run").value("111111111"));
    }

    @Test
    void elRegistroPublicoSiempreCreaUnCliente() throws Exception {
        String cuerpo = """
                {"run":"12.345.678-5","nombre":"Ana","apellidos":"Pérez","email":"ana.registro@gmail.com",
                 "password":"ClaveSegura123","region":"Región Metropolitana","comuna":"Santiago","direccion":"Calle 1",
                 "rol":"ADMINISTRADOR"}
                """;
        mvc.perform(post("/api/v1/usuarios/registro").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("CLIENTE"))
                .andExpect(jsonPath("$.run").value("123456785"));
    }

    @Test
    void registroConRunInvalidoDevuelveErrorEnElCampo() throws Exception {
        String cuerpo = """
                {"run":"12345678-9","nombre":"Ana","apellidos":"Pérez","email":"ana2@gmail.com",
                 "password":"ClaveSegura123","region":"RM","comuna":"Santiago","direccion":"Calle 1"}
                """;
        mvc.perform(post("/api/v1/usuarios/registro").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.run").exists());
    }

    @Test
    void registroConPasswordDebilEsRechazado() throws Exception {
        String cuerpo = """
                {"run":"13.456.789-0","nombre":"Ana","apellidos":"Pérez","email":"ana.debil@gmail.com",
                 "password":"corta1","region":"RM","comuna":"Santiago","direccion":"Calle 1"}
                """;
        mvc.perform(post("/api/v1/usuarios/registro").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.password").exists());
    }

    @Test
    void elAdministradorNoPuedeEliminarSuPropiaCuenta() throws Exception {
        mvc.perform(delete("/api/v1/usuarios/173743882")
                        .header(HttpHeaders.AUTHORIZATION, bearer("jorgesoto@gmail.com", "admin1")))
                .andExpect(status().isConflict());
    }

    private MockHttpServletResponse login(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andReturn().getResponse();
    }

    private String bearer(String email, String password) throws Exception {
        Matcher m = TOKEN.matcher(login(email, password).getContentAsString());
        assertThat(m.find()).isTrue();
        return "Bearer " + m.group(1);
    }

    private static Cookie cookieDe(MockHttpServletResponse respuesta) {
        Cookie cookie = respuesta.getCookie(AuthController.COOKIE_RENOVACION);
        assertThat(cookie).isNotNull();
        return cookie;
    }
}

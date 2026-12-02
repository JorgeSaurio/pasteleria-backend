package com.milsabores.usuarios.config;

import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

/** Swagger UI en http://localhost:8082/swagger-ui.html. Primero /auth/login y luego "Authorize". */
@Configuration
@OpenAPIDefinition(info = @Info(
        title = "API Usuarios · Pastelería Mil Sabores",
        version = "v1",
        description = "Autenticación con JWT (acceso de 15 min + renovación con cookie HttpOnly) y "
                + "gestión de usuarios por rol."))
@SecurityScheme(name = OpenApiConfig.ESQUEMA_JWT, type = SecuritySchemeType.HTTP, scheme = "bearer",
        bearerFormat = "JWT")
public class OpenApiConfig {

    public static final String ESQUEMA_JWT = "bearerAuth";
}

package com.milsabores.productos.config;

import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

/** Swagger UI en http://localhost:8081/swagger-ui.html (botón "Authorize" para pegar el JWT). */
@Configuration
@OpenAPIDefinition(info = @Info(
        title = "API Productos · Pastelería Mil Sabores",
        version = "v1",
        description = "Catálogo, categorías, cupones y boletas. Las rutas de escritura exigen un JWT "
                + "emitido por el microservicio usuarios."))
@SecurityScheme(name = OpenApiConfig.ESQUEMA_JWT, type = SecuritySchemeType.HTTP, scheme = "bearer",
        bearerFormat = "JWT")
public class OpenApiConfig {

    public static final String ESQUEMA_JWT = "bearerAuth";
}

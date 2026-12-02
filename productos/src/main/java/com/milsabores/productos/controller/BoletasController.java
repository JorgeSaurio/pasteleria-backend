package com.milsabores.productos.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.milsabores.productos.config.OpenApiConfig;
import com.milsabores.productos.dto.request.SolicitudBoletaDTO;
import com.milsabores.productos.dto.response.BoletaResponseDTO;
import com.milsabores.productos.dto.response.PaginaResponseDTO;
import com.milsabores.productos.security.UsuarioAutenticado;
import com.milsabores.productos.service.BoletaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/boletas")
@Tag(name = "Boletas", description = "Compra (checkout) y consulta de boletas")
public class BoletasController {

    private final BoletaService service;

    public BoletasController(BoletaService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Procesar una compra",
            description = "Público (invitado) o con JWT (cliente registrado). Responde 201 con estado PAGADA o RECHAZADA.")
    public ResponseEntity<BoletaResponseDTO> crear(@Valid @RequestBody SolicitudBoletaDTO solicitud,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(solicitud, usuario));
    }

    @GetMapping
    @Operation(summary = "Listar boletas (Administrador y Vendedor)",
            description = "Filtros opcionales por estado (pagada/rechazada) y RUN. Sin tamanoPagina devuelve todas.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<PaginaResponseDTO<BoletaResponseDTO>> listar(
            @RequestParam(name = "estado", required = false) String estado,
            @RequestParam(name = "run", required = false) String run,
            @RequestParam(name = "pagina", required = false) Integer pagina,
            @RequestParam(name = "tamanoPagina", required = false) Integer tamanoPagina) {
        return ResponseEntity.ok(service.listar(estado, run, pagina, tamanoPagina));
    }

    @GetMapping("/{codigo}")
    @Operation(summary = "Obtener una boleta por su código",
            description = "Boleta de invitado: basta el código. Boleta de cliente: solo su dueño o el personal.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<BoletaResponseDTO> obtener(@PathVariable("codigo") String codigo,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.ok(service.obtener(codigo, usuario));
    }
}

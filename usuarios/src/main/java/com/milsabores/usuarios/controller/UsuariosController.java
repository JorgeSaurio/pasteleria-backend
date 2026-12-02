package com.milsabores.usuarios.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.milsabores.usuarios.config.OpenApiConfig;
import com.milsabores.usuarios.dto.request.UsuarioRequestDTO;
import com.milsabores.usuarios.dto.response.PaginaResponseDTO;
import com.milsabores.usuarios.dto.response.UsuarioResponseDTO;
import com.milsabores.usuarios.security.UsuarioAutenticado;
import com.milsabores.usuarios.service.UsuarioService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/usuarios")
@Tag(name = "Usuarios", description = "Registro público, perfil propio y mantenedor (Administrador)")
public class UsuariosController {

    private final UsuarioService service;

    public UsuariosController(UsuarioService service) {
        this.service = service;
    }

    @PostMapping("/registro")
    @Operation(summary = "Registrarse como cliente", description = "Público. El rol siempre queda como CLIENTE.")
    public ResponseEntity<UsuarioResponseDTO> registrar(@Valid @RequestBody UsuarioRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.registrar(dto));
    }

    @GetMapping("/me")
    @Operation(summary = "Ver mi perfil")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<UsuarioResponseDTO> miPerfil(
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado actual) {
        return ResponseEntity.ok(service.obtener(actual.run()));
    }

    @PutMapping("/me")
    @Operation(summary = "Actualizar mi perfil", description = "No permite cambiar el RUN ni el rol.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<UsuarioResponseDTO> actualizarPerfil(
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado actual,
            @Valid @RequestBody UsuarioRequestDTO dto) {
        return ResponseEntity.ok(service.actualizarPerfil(actual.run(), dto));
    }

    @GetMapping
    @Operation(summary = "Listar usuarios (Administrador)", description = "Búsqueda por nombre, correo o RUN.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<PaginaResponseDTO<UsuarioResponseDTO>> listar(
            @RequestParam(name = "busqueda", required = false) String busqueda,
            @RequestParam(name = "pagina", required = false) Integer pagina,
            @RequestParam(name = "tamanoPagina", required = false) Integer tamanoPagina) {
        return ResponseEntity.ok(service.listar(busqueda, pagina, tamanoPagina));
    }

    @GetMapping("/{run}")
    @Operation(summary = "Obtener un usuario (Administrador)")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<UsuarioResponseDTO> obtener(@PathVariable("run") String run) {
        return ResponseEntity.ok(service.obtener(run));
    }

    @PostMapping
    @Operation(summary = "Crear usuario con rol (Administrador)")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<UsuarioResponseDTO> crear(@Valid @RequestBody UsuarioRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(dto));
    }

    @PutMapping("/{run}")
    @Operation(summary = "Actualizar usuario (Administrador)", description = "Contraseña opcional: vacía = se mantiene.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<UsuarioResponseDTO> actualizar(@PathVariable("run") String run,
            @Valid @RequestBody UsuarioRequestDTO dto) {
        return ResponseEntity.ok(service.actualizar(run, dto));
    }

    @DeleteMapping("/{run}")
    @Operation(summary = "Eliminar usuario (Administrador)",
            description = "409 si es la propia cuenta o el último administrador.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<Void> eliminar(@PathVariable("run") String run,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado actual) {
        service.eliminar(run, actual.run());
        return ResponseEntity.noContent().build();
    }
}

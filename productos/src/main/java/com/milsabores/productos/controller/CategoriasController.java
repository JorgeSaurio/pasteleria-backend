package com.milsabores.productos.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.milsabores.productos.config.OpenApiConfig;
import com.milsabores.productos.dto.request.CategoriaRequestDTO;
import com.milsabores.productos.dto.response.CategoriaResponseDTO;
import com.milsabores.productos.service.ProductosService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/categorias")
@Tag(name = "Categorías", description = "Lectura pública y mantenedor de categorías (Administrador)")
public class CategoriasController {

    private final ProductosService service;

    public CategoriasController(ProductosService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Listar categorías")
    public ResponseEntity<List<CategoriaResponseDTO>> listar() {
        return ResponseEntity.ok(service.listarCategorias());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener una categoría")
    public ResponseEntity<CategoriaResponseDTO> buscarPorId(@PathVariable("id") String id) {
        return ResponseEntity.ok(service.buscarCategoriaPorId(id));
    }

    @PostMapping
    @Operation(summary = "Crear categoría (Administrador)", description = "El id se genera como slug del nombre.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<CategoriaResponseDTO> crear(@Valid @RequestBody CategoriaRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crearCategoria(dto));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar categoría (Administrador)")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<CategoriaResponseDTO> actualizar(@PathVariable("id") String id,
            @Valid @RequestBody CategoriaRequestDTO dto) {
        return ResponseEntity.ok(service.actualizarCategoria(id, dto));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar categoría (Administrador)", description = "409 si tiene productos asociados.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<Void> eliminar(@PathVariable("id") String id) {
        service.eliminarCategoria(id);
        return ResponseEntity.noContent().build();
    }
}

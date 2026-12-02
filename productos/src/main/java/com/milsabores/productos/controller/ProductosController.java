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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.milsabores.productos.config.OpenApiConfig;
import com.milsabores.productos.dto.request.ProductoRequestDTO;
import com.milsabores.productos.dto.response.PaginaResponseDTO;
import com.milsabores.productos.dto.response.ProductoResponseDTO;
import com.milsabores.productos.service.ProductosService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/productos")
@Tag(name = "Productos", description = "Catálogo público y mantenedor de productos (Administrador)")
public class ProductosController {

    private final ProductosService service;

    public ProductosController(ProductosService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Listar productos", description = "Búsqueda sin tildes, filtro por categoría y paginación opcional.")
    public ResponseEntity<PaginaResponseDTO<ProductoResponseDTO>> listar(
            @RequestParam(name = "busqueda", required = false) String busqueda,
            @RequestParam(name = "categoriaId", required = false) String categoriaId,
            @RequestParam(name = "soloDisponibles", required = false) Boolean soloDisponibles,
            @RequestParam(name = "pagina", required = false) Integer pagina,
            @RequestParam(name = "tamanoPagina", required = false) Integer tamanoPagina) {
        return ResponseEntity.ok(service.listar(busqueda, categoriaId, soloDisponibles, pagina, tamanoPagina));
    }

    @GetMapping("/por-ids")
    @Operation(summary = "Obtener varios productos por código", description = "Lo usa el carrito: ?ids=TC001,TC002")
    public ResponseEntity<List<ProductoResponseDTO>> listarPorIds(
            @RequestParam(name = "ids", required = false) List<String> ids) {
        return ResponseEntity.ok(service.buscarPorIds(ids));
    }

    @GetMapping("/ofertas")
    @Operation(summary = "Listar productos en oferta")
    public ResponseEntity<List<ProductoResponseDTO>> listarOfertas() {
        return ResponseEntity.ok(service.listarOfertas());
    }

    @GetMapping("/criticos")
    @Operation(summary = "Listar productos en stock crítico (Administrador)")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<List<ProductoResponseDTO>> listarCriticos() {
        return ResponseEntity.ok(service.listarCriticos());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener un producto por código")
    public ResponseEntity<ProductoResponseDTO> buscarPorId(@PathVariable("id") String id) {
        return ResponseEntity.ok(service.buscarPorId(id));
    }

    @PostMapping
    @Operation(summary = "Crear producto (Administrador)")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<ProductoResponseDTO> crear(@Valid @RequestBody ProductoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(dto));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar producto (Administrador)")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<ProductoResponseDTO> actualizar(@PathVariable("id") String id,
            @Valid @RequestBody ProductoRequestDTO dto) {
        return ResponseEntity.ok(service.actualizar(id, dto));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar producto (Administrador)", description = "409 si el producto tiene ventas registradas.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_JWT)
    public ResponseEntity<Void> eliminar(@PathVariable("id") String id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}

package com.milsabores.productos.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.milsabores.productos.dto.response.CuponResponseDTO;
import com.milsabores.productos.service.BoletaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/cupones")
@Tag(name = "Cupones", description = "Validación de cupones de descuento")
public class CuponesController {

    private final BoletaService service;

    public CuponesController(BoletaService service) {
        this.service = service;
    }

    @GetMapping("/{codigo}")
    @Operation(summary = "Validar un cupón", description = "Siempre responde 200; el campo 'valido' indica el resultado.")
    public ResponseEntity<CuponResponseDTO> validar(@PathVariable("codigo") String codigo) {
        return ResponseEntity.ok(service.validarCupon(codigo));
    }
}

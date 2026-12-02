package com.milsabores.productos.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;


public class CategoriaRequestDTO {

    @NotBlank(message = "El nombre es obligatorio.")
    @Size(max = 100, message = "El nombre admite máximo 100 caracteres.")
    private String nombre;

    @Size(max = 500, message = "La imagen admite máximo 500 caracteres.")
    @Pattern(regexp = "^$|^https://\\S+$", message = "La imagen debe ser una URL https://")
    private String imagen;

    public CategoriaRequestDTO() {}

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getImagen() { return imagen; }
    public void setImagen(String imagen) { this.imagen = imagen; }
}

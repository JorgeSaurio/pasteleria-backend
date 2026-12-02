package com.milsabores.productos.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * En POST el codigo viene en el cuerpo (id). En PUT manda el id de la URL y este campo se ignora.
 */
public class ProductoRequestDTO {

    @Size(max = 20, message = "El código admite máximo 20 caracteres.")
    private String id;

    @NotBlank(message = "El nombre es obligatorio.")
    @Size(max = 150, message = "El nombre admite máximo 150 caracteres.")
    private String nombre;

    @NotBlank(message = "La categoría es obligatoria.")
    private String categoriaId;

    @NotNull(message = "El precio es obligatorio.")
    @PositiveOrZero(message = "El precio no puede ser negativo.")
    private Integer precio;

    private Integer precioOferta;

    @Size(max = 500, message = "La imagen admite máximo 500 caracteres.")
    @Pattern(regexp = "^$|^https://\\S+$", message = "La imagen debe ser una URL https://")
    private String imagen;

    @Size(max = 1000, message = "La descripción admite máximo 1000 caracteres.")
    private String descripcion;

    @NotNull(message = "El stock es obligatorio.")
    @PositiveOrZero(message = "El stock no puede ser negativo.")
    private Integer stock;

    @Min(value = 1, message = "El stock crítico debe ser al menos 1.")
    private Integer stockCritico;

    public ProductoRequestDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getCategoriaId() { return categoriaId; }
    public void setCategoriaId(String categoriaId) { this.categoriaId = categoriaId; }

    public Integer getPrecio() { return precio; }
    public void setPrecio(Integer precio) { this.precio = precio; }

    public Integer getPrecioOferta() { return precioOferta; }
    public void setPrecioOferta(Integer precioOferta) { this.precioOferta = precioOferta; }

    public String getImagen() { return imagen; }
    public void setImagen(String imagen) { this.imagen = imagen; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }

    public Integer getStockCritico() { return stockCritico; }
    public void setStockCritico(Integer stockCritico) { this.stockCritico = stockCritico; }
}

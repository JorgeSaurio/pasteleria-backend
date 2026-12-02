package com.milsabores.productos.dto.response;




public class CategoriaResponseDTO {

    private String id;

    private String nombre;

    private String imagen;

    public CategoriaResponseDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getImagen() { return imagen; }
    public void setImagen(String imagen) { this.imagen = imagen; }
}

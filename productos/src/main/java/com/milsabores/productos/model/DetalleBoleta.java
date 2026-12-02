package com.milsabores.productos.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Línea de la boleta. Guarda una copia del nombre, la imagen y el precio cobrado:
 * si mañana cambia el precio del producto, la boleta histórica no debe cambiar.
 */
@Entity
@Table(name = "Detalle_Boleta")
public class DetalleBoleta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "boleta_numero", nullable = false)
    private Boleta boleta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Column(nullable = false, length = 150)
    private String nombreProducto;

    @Column(length = 500)
    private String imagen;

    @Column(nullable = false)
    private Integer precioUnitario;

    @Column(nullable = false)
    private Integer cantidad;

    public DetalleBoleta() {}

    public DetalleBoleta(Producto producto, int cantidad, int precioUnitario) {
        this.producto = producto;
        this.nombreProducto = producto.getNombre();
        this.imagen = producto.getImagen();
        this.cantidad = cantidad;
        this.precioUnitario = precioUnitario;
    }

    public Long getId() { return id; }

    public Boleta getBoleta() { return boleta; }
    public void setBoleta(Boleta boleta) { this.boleta = boleta; }

    public Producto getProducto() { return producto; }

    public String getNombreProducto() { return nombreProducto; }

    public String getImagen() { return imagen; }

    public Integer getPrecioUnitario() { return precioUnitario; }

    public Integer getCantidad() { return cantidad; }
}

package com.milsabores.productos.service;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.milsabores.productos.model.Producto;
import com.milsabores.productos.model.TipoDescuento;

/**
 * Reglas de precio del negocio, como funciones puras (fáciles de probar).
 * RF-02: 50 % para clientes de 50 años o más. RF-03: cupón FELICES50 = 10 %.
 * Los descuentos no se acumulan: se aplica el mayor.
 */
public final class ReglasDescuento {

    public static final double PORCENTAJE_EDAD = 0.5;

    private static final Map<String, Double> CUPONES = Map.of("FELICES50", 0.10);

    public record Descuento(TipoDescuento tipo, String cupon, double porcentaje, int monto) {}

    private ReglasDescuento() {}

    public static String normalizarCupon(String codigo) {
        return codigo == null ? "" : codigo.trim().toUpperCase(Locale.ROOT);
    }

    public static Optional<Double> porcentajeCupon(String codigo) {
        return Optional.ofNullable(CUPONES.get(normalizarCupon(codigo)));
    }

    public static boolean estaEnOferta(Producto p) {
        return p.getPrecioOferta() != null && p.getPrecioOferta() > 0 && p.getPrecioOferta() < p.getPrecio();
    }

    public static int precioVigente(Producto p) {
        return estaEnOferta(p) ? p.getPrecioOferta() : p.getPrecio();
    }

    public static Descuento calcular(int subtotal, String codigoCupon, boolean mayor50) {
        double porcentajeCupon = porcentajeCupon(codigoCupon).orElse(0.0);
        double porcentajeEdad = mayor50 ? PORCENTAJE_EDAD : 0.0;

        if (porcentajeCupon == 0.0 && porcentajeEdad == 0.0) {
            return new Descuento(TipoDescuento.NINGUNO, null, 0.0, 0);
        }
        if (porcentajeEdad >= porcentajeCupon) {
            return new Descuento(TipoDescuento.EDAD, null, porcentajeEdad, redondear(subtotal * porcentajeEdad));
        }
        return new Descuento(TipoDescuento.CUPON, normalizarCupon(codigoCupon), porcentajeCupon,
                redondear(subtotal * porcentajeCupon));
    }

    private static int redondear(double monto) {
        return (int) Math.round(monto);
    }
}

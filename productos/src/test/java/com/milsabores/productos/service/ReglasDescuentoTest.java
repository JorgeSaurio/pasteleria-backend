package com.milsabores.productos.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.milsabores.productos.model.Producto;
import com.milsabores.productos.model.TipoDescuento;

class ReglasDescuentoTest {

    @Test
    void sinCuponNiEdadNoHayDescuento() {
        ReglasDescuento.Descuento d = ReglasDescuento.calcular(10000, null, false);

        assertThat(d.tipo()).isEqualTo(TipoDescuento.NINGUNO);
        assertThat(d.monto()).isZero();
    }

    @Test
    void cuponFelices50AplicaDiezPorCientoSinImportarMayusculas() {
        ReglasDescuento.Descuento d = ReglasDescuento.calcular(45000, " felices50 ", false);

        assertThat(d.tipo()).isEqualTo(TipoDescuento.CUPON);
        assertThat(d.cupon()).isEqualTo("FELICES50");
        assertThat(d.monto()).isEqualTo(4500);
    }

    @Test
    void cuponInexistenteNoDescuenta() {
        assertThat(ReglasDescuento.calcular(45000, "GRATIS100", false).monto()).isZero();
    }

    @Test
    void mayorDe50ObtieneElMayorDescuentoYNoSeAcumulaConElCupon() {
        ReglasDescuento.Descuento d = ReglasDescuento.calcular(45000, "FELICES50", true);

        assertThat(d.tipo()).isEqualTo(TipoDescuento.EDAD);
        assertThat(d.cupon()).isNull();
        assertThat(d.monto()).isEqualTo(22500);
    }

    @Test
    void precioVigenteUsaLaOfertaSoloSiEsMenorQueElPrecioNormal() {
        Producto enOferta = producto(50000, 45000);
        Producto ofertaInvalida = producto(50000, 60000);

        assertThat(ReglasDescuento.precioVigente(enOferta)).isEqualTo(45000);
        assertThat(ReglasDescuento.precioVigente(ofertaInvalida)).isEqualTo(50000);
    }

    private static Producto producto(int precio, Integer oferta) {
        Producto p = new Producto();
        p.setPrecio(precio);
        p.setPrecioOferta(oferta);
        return p;
    }
}

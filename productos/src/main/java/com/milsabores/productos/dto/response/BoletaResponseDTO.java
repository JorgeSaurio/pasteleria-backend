package com.milsabores.productos.dto.response;

import java.time.Instant;
import java.util.List;

/** "id" es el código UUID de la boleta; "numero" es el correlativo que se imprime. */
public record BoletaResponseDTO(
        String id,
        Long numero,
        Instant fecha,
        String runCliente,
        Cliente cliente,
        Envio envio,
        List<Item> items,
        String cupon,
        String tipoDescuento,
        int subtotal,
        int descuento,
        int total,
        String medioPago,
        String estado,
        String motivoRechazo) {

    public record Cliente(String nombre, String apellidos, String email) {}

    public record Envio(String calle, String departamento, String region, String comuna, String indicaciones) {}

    public record Item(String productoId, String nombre, int precioUnitario, int cantidad, String imagen) {}
}

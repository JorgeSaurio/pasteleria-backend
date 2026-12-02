package com.milsabores.productos.dto.request;

import java.util.List;

import com.milsabores.productos.model.MedioPago;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Lo que envía el checkout. No trae precios ni RUN: el precio sale de la base de datos
 * y el RUN del JWT, así el cliente no puede alterar montos ni atribuirse compras ajenas.
 */
public record SolicitudBoletaDTO(
        @NotEmpty(message = "El carrito está vacío.")
        @Size(max = 50, message = "El carrito admite máximo 50 productos distintos.")
        List<@Valid @NotNull Item> items,

        @Size(max = 20, message = "El cupón admite máximo 20 caracteres.")
        String cupon,

        @NotNull(message = "Faltan los datos del cliente.")
        @Valid
        Cliente cliente,

        @NotNull(message = "Falta la dirección de envío.")
        @Valid
        Envio envio,

        @NotNull(message = "Selecciona un medio de pago.")
        MedioPago medioPago) {

    public record Item(
            @NotBlank(message = "Falta el código del producto.") String productoId,
            @NotNull(message = "Falta la cantidad.")
            @Min(value = 1, message = "La cantidad mínima es 1.")
            @Max(value = 50, message = "La cantidad máxima es 50.")
            Integer cantidad) {}

    public record Cliente(
            @NotBlank(message = "El nombre es obligatorio.") @Size(max = 50) String nombre,
            @NotBlank(message = "Los apellidos son obligatorios.") @Size(max = 100) String apellidos,
            @NotBlank(message = "El correo es obligatorio.") @Email(message = "Ingresa un correo válido.")
            @Size(max = 100) String email) {}

    public record Envio(
            @NotBlank(message = "La calle es obligatoria.") @Size(max = 300) String calle,
            @Size(max = 100) String departamento,
            @NotBlank(message = "La región es obligatoria.") @Size(max = 100) String region,
            @NotBlank(message = "La comuna es obligatoria.") @Size(max = 100) String comuna,
            @Size(max = 300) String indicaciones) {}
}

package com.milsabores.productos.service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.milsabores.productos.dto.request.SolicitudBoletaDTO;
import com.milsabores.productos.dto.response.BoletaResponseDTO;
import com.milsabores.productos.dto.response.CuponResponseDTO;
import com.milsabores.productos.dto.response.PaginaResponseDTO;
import com.milsabores.productos.exception.ResourceNotFoundException;
import com.milsabores.productos.exception.SolicitudInvalidaException;
import com.milsabores.productos.model.Boleta;
import com.milsabores.productos.model.DetalleBoleta;
import com.milsabores.productos.model.EstadoBoleta;
import com.milsabores.productos.model.MedioPago;
import com.milsabores.productos.model.Producto;
import com.milsabores.productos.repository.BoletaRepository;
import com.milsabores.productos.repository.ProductoRepository;
import com.milsabores.productos.security.UsuarioAutenticado;

@Service
public class BoletaService {

    private static final Logger log = LoggerFactory.getLogger(BoletaService.class);

    public static final int CANTIDAD_MAXIMA_POR_PRODUCTO = 50;
    /** Tope de tamaño de página y del listado "sin paginar" para evitar respuestas gigantes (M2). */
    private static final int MAX_TAMANO_PAGINA = 100;
    private static final int MAX_SIN_PAGINAR = 1000;
    private static final Sort MAS_RECIENTES = Sort.by(Sort.Direction.DESC, "fecha");
    private static final String MOTIVO_PAGO_RECHAZADO = "El medio de pago fue rechazado por el emisor (simulación).";

    private final BoletaRepository boletaRepository;
    private final ProductoRepository productoRepository;

    public BoletaService(BoletaRepository boletaRepository, ProductoRepository productoRepository) {
        this.boletaRepository = boletaRepository;
        this.productoRepository = productoRepository;
    }

    /**
     * Registra la compra: recalcula precios desde la base de datos, revalida stock, aplica el mayor
     * descuento y descuenta stock solo si el pago queda aprobado. Todo en una única transacción.
     */
    @Transactional
    public BoletaResponseDTO crear(SolicitudBoletaDTO solicitud, UsuarioAutenticado usuario) {
        Map<String, Integer> cantidades = agruparCantidades(solicitud.items());

        Map<String, Producto> productos = productoRepository.bloquearPorIds(cantidades.keySet()).stream()
                .collect(Collectors.toMap(Producto::getId, Function.identity()));

        Boleta boleta = new Boleta();
        boleta.setCodigo(UUID.randomUUID().toString());
        boleta.setFecha(Instant.now());
        boleta.setRunCliente(usuario == null ? null : usuario.run());
        copiarDatosCliente(boleta, solicitud);

        String motivoRechazo = null;
        int subtotal = 0;
        for (Map.Entry<String, Integer> linea : cantidades.entrySet()) {
            Producto producto = productos.get(linea.getKey());
            if (producto == null) {
                throw new SolicitudInvalidaException(
                        "Un producto del carrito ya no está disponible (" + linea.getKey() + ").",
                        Map.of("items", "Actualiza tu carrito."));
            }
            int cantidad = linea.getValue();
            if (motivoRechazo == null && producto.getStock() < cantidad) {
                motivoRechazo = "Stock insuficiente para " + producto.getNombre()
                        + " (disponible: " + producto.getStock() + ").";
            }
            int precio = ReglasDescuento.precioVigente(producto);
            subtotal += precio * cantidad;
            boleta.agregarDetalle(new DetalleBoleta(producto, cantidad, precio));
        }

        if (motivoRechazo == null && solicitud.medioPago() == MedioPago.PRUEBA_RECHAZO) {
            motivoRechazo = MOTIVO_PAGO_RECHAZADO;
        }

        boolean mayor50 = usuario != null && usuario.mayor50();
        ReglasDescuento.Descuento descuento = ReglasDescuento.calcular(subtotal, solicitud.cupon(), mayor50);

        boleta.setSubtotal(subtotal);
        boleta.setDescuento(descuento.monto());
        boleta.setTotal(Math.max(0, subtotal - descuento.monto()));
        boleta.setTipoDescuento(descuento.tipo());
        boleta.setCupon(descuento.cupon());
        boleta.setMedioPago(solicitud.medioPago());
        boleta.setEstado(motivoRechazo == null ? EstadoBoleta.PAGADA : EstadoBoleta.RECHAZADA);
        boleta.setMotivoRechazo(motivoRechazo);

        if (boleta.getEstado() == EstadoBoleta.PAGADA) {
            boleta.getDetalles().forEach(d -> d.getProducto().setStock(d.getProducto().getStock() - d.getCantidad()));
        }

        Boleta guardada = boletaRepository.save(boleta);
        log.info("[BoletaService] Boleta numero={} estado={} total={}", guardada.getNumero(), guardada.getEstado(),
                guardada.getTotal());
        return toDTO(guardada);
    }

    /**
     * La boleta de un invitado se obtiene con su código UUID (enlace de confirmación).
     * La de un cliente registrado solo la ve su dueño o el personal; a los demás se les responde 404
     * para no revelar que existe.
     */
    @Transactional(readOnly = true)
    public BoletaResponseDTO obtener(String codigo, UsuarioAutenticado usuario) {
        Boleta boleta = boletaRepository.findByCodigo(codigo)
                .orElseThrow(() -> new ResourceNotFoundException("Boleta no encontrada."));
        boolean esDeInvitado = boleta.getRunCliente() == null;
        boolean puedeVer = usuario != null && (usuario.esPersonal() || usuario.run().equals(boleta.getRunCliente()));
        if (!esDeInvitado && !puedeVer) {
            throw new ResourceNotFoundException("Boleta no encontrada.");
        }
        return toDTO(boleta);
    }

    @Transactional(readOnly = true)
    public PaginaResponseDTO<BoletaResponseDTO> listar(String estado, String run, Integer pagina, Integer tamanoPagina) {
        EstadoBoleta filtroEstado = parsearEstado(estado);
        String filtroRun = (run == null || run.isBlank()) ? null : limpiarRun(run);

        if (tamanoPagina == null || tamanoPagina <= 0) {
            // Tamaño de página acotado y tope duro al caso "sin paginar" (M2).
            Page<Boleta> primera = boletaRepository.buscar(filtroEstado, filtroRun,
                    PageRequest.of(0, MAX_SIN_PAGINAR, MAS_RECIENTES));
            List<BoletaResponseDTO> todas = primera.map(this::toDTO).getContent();
            int totalElementos = (int) primera.getTotalElements();
            return new PaginaResponseDTO<>(todas, totalElementos, 1, Math.max(todas.size(), 1));
        }

        int solicitada = Math.max(1, pagina == null ? 1 : pagina);
        int tamano = Math.min(tamanoPagina, MAX_TAMANO_PAGINA);
        Page<Boleta> resultado = boletaRepository.buscar(filtroEstado, filtroRun,
                PageRequest.of(solicitada - 1, tamano, MAS_RECIENTES));
        int ultima = Math.max(1, resultado.getTotalPages());
        if (solicitada > ultima) {
            resultado = boletaRepository.buscar(filtroEstado, filtroRun,
                    PageRequest.of(ultima - 1, tamano, MAS_RECIENTES));
        }
        return new PaginaResponseDTO<>(resultado.map(this::toDTO).getContent(),
                (int) resultado.getTotalElements(), resultado.getNumber() + 1, tamano);
    }

    public CuponResponseDTO validarCupon(String codigo) {
        String normalizado = ReglasDescuento.normalizarCupon(codigo);
        return ReglasDescuento.porcentajeCupon(normalizado)
                .map(p -> new CuponResponseDTO(true, normalizado, p,
                        "Cupón " + normalizado + " aplicado: " + Math.round(p * 100) + "% de descuento."))
                .orElseGet(() -> new CuponResponseDTO(false, normalizado, 0, "Cupón inválido o caducado."));
    }

    private static Map<String, Integer> agruparCantidades(List<SolicitudBoletaDTO.Item> items) {
        Map<String, Integer> cantidades = new LinkedHashMap<>();
        items.forEach(i -> cantidades.merge(i.productoId().trim().toUpperCase(Locale.ROOT), i.cantidad(), Integer::sum));
        cantidades.forEach((id, cantidad) -> {
            if (cantidad > CANTIDAD_MAXIMA_POR_PRODUCTO) {
                throw new SolicitudInvalidaException("Máximo " + CANTIDAD_MAXIMA_POR_PRODUCTO
                        + " unidades por producto (" + id + ").", Map.of("items", "Reduce la cantidad."));
            }
        });
        return cantidades;
    }

    private static void copiarDatosCliente(Boleta boleta, SolicitudBoletaDTO solicitud) {
        boleta.setClienteNombre(solicitud.cliente().nombre().trim());
        boleta.setClienteApellidos(solicitud.cliente().apellidos().trim());
        boleta.setClienteEmail(solicitud.cliente().email().trim().toLowerCase(Locale.ROOT));
        boleta.setCalle(solicitud.envio().calle().trim());
        boleta.setDepartamento(textoOnull(solicitud.envio().departamento()));
        boleta.setRegion(solicitud.envio().region().trim());
        boleta.setComuna(solicitud.envio().comuna().trim());
        boleta.setIndicaciones(textoOnull(solicitud.envio().indicaciones()));
    }

    private static EstadoBoleta parsearEstado(String estado) {
        if (estado == null || estado.isBlank()) return null;
        try {
            return EstadoBoleta.valueOf(estado.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new SolicitudInvalidaException("Estado de boleta desconocido: " + estado,
                    Map.of("estado", "Usa pagada o rechazada."));
        }
    }

    private static String limpiarRun(String run) {
        return run.replaceAll("[^0-9kK]", "").toUpperCase(Locale.ROOT);
    }

    private static String textoOnull(String texto) {
        return (texto == null || texto.isBlank()) ? null : texto.trim();
    }

    private BoletaResponseDTO toDTO(Boleta b) {
        List<BoletaResponseDTO.Item> items = b.getDetalles().stream()
                .map(d -> new BoletaResponseDTO.Item(d.getProducto().getId(), d.getNombreProducto(),
                        d.getPrecioUnitario(), d.getCantidad(), d.getImagen()))
                .toList();
        return new BoletaResponseDTO(
                b.getCodigo(),
                b.getNumero(),
                b.getFecha(),
                b.getRunCliente(),
                new BoletaResponseDTO.Cliente(b.getClienteNombre(), b.getClienteApellidos(), b.getClienteEmail()),
                new BoletaResponseDTO.Envio(b.getCalle(), b.getDepartamento(), b.getRegion(), b.getComuna(),
                        b.getIndicaciones()),
                items,
                b.getCupon(),
                b.getTipoDescuento().name(),
                b.getSubtotal(),
                b.getDescuento(),
                b.getTotal(),
                b.getMedioPago().name(),
                b.getEstado().name(),
                b.getMotivoRechazo());
    }
}

package com.milsabores.productos.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.milsabores.productos.dto.request.SolicitudBoletaDTO;
import com.milsabores.productos.dto.response.BoletaResponseDTO;
import com.milsabores.productos.exception.ResourceNotFoundException;
import com.milsabores.productos.exception.SolicitudInvalidaException;
import com.milsabores.productos.model.Boleta;
import com.milsabores.productos.model.Categoria;
import com.milsabores.productos.model.MedioPago;
import com.milsabores.productos.model.Producto;
import com.milsabores.productos.repository.BoletaRepository;
import com.milsabores.productos.repository.ProductoRepository;
import com.milsabores.productos.security.Rol;
import com.milsabores.productos.security.UsuarioAutenticado;

@ExtendWith(MockitoExtension.class)
class BoletaServiceTest {

    @Mock
    private BoletaRepository boletaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @InjectMocks
    private BoletaService service;

    private Producto torta;

    @BeforeEach
    void preparar() {
        Categoria categoria = new Categoria();
        categoria.setId("tortas-cuadradas");
        torta = new Producto();
        torta.setId("TC001");
        torta.setNombre("Torta Cuadrada de Chocolate");
        torta.setCategoria(categoria);
        torta.setPrecio(45000);
        torta.setStock(10);
        torta.setStockCritico(5);
    }

    @Test
    void pagoAprobadoCobraPrecioDeLaBaseDeDatosYDescuentaStock() {
        when(productoRepository.bloquearPorIds(anyCollection())).thenReturn(List.of(torta));
        when(boletaRepository.save(any(Boleta.class))).thenAnswer(inv -> inv.getArgument(0));

        BoletaResponseDTO boleta = service.crear(solicitud(2, MedioPago.TARJETA, null), null);

        assertThat(boleta.estado()).isEqualTo("PAGADA");
        assertThat(boleta.subtotal()).isEqualTo(90000);
        assertThat(boleta.total()).isEqualTo(90000);
        assertThat(boleta.runCliente()).isNull();
        assertThat(torta.getStock()).isEqualTo(8);
    }

    @Test
    void stockInsuficienteRechazaLaBoletaSinTocarElStock() {
        when(productoRepository.bloquearPorIds(anyCollection())).thenReturn(List.of(torta));
        when(boletaRepository.save(any(Boleta.class))).thenAnswer(inv -> inv.getArgument(0));

        BoletaResponseDTO boleta = service.crear(solicitud(11, MedioPago.TARJETA, null), null);

        assertThat(boleta.estado()).isEqualTo("RECHAZADA");
        assertThat(boleta.motivoRechazo()).contains("Stock insuficiente");
        assertThat(torta.getStock()).isEqualTo(10);
    }

    @Test
    void medioDePruebaRechazaElPago() {
        when(productoRepository.bloquearPorIds(anyCollection())).thenReturn(List.of(torta));
        when(boletaRepository.save(any(Boleta.class))).thenAnswer(inv -> inv.getArgument(0));

        BoletaResponseDTO boleta = service.crear(solicitud(1, MedioPago.PRUEBA_RECHAZO, null), null);

        assertThat(boleta.estado()).isEqualTo("RECHAZADA");
        assertThat(torta.getStock()).isEqualTo(10);
    }

    @Test
    void clienteRegistradoMayorDe50RecibeDescuentoYQuedaAsociadoPorSuRun() {
        when(productoRepository.bloquearPorIds(anyCollection())).thenReturn(List.of(torta));
        when(boletaRepository.save(any(Boleta.class))).thenAnswer(inv -> inv.getArgument(0));
        UsuarioAutenticado cliente = new UsuarioAutenticado("111111111", "c@gmail.com", "Pedro", Rol.CLIENTE, true);

        BoletaResponseDTO boleta = service.crear(solicitud(1, MedioPago.TARJETA, "FELICES50"), cliente);

        assertThat(boleta.runCliente()).isEqualTo("111111111");
        assertThat(boleta.tipoDescuento()).isEqualTo("EDAD");
        assertThat(boleta.total()).isEqualTo(22500);
    }

    @Test
    void productoInexistenteEsUnaSolicitudInvalida() {
        when(productoRepository.bloquearPorIds(anyCollection())).thenReturn(List.of());

        assertThatThrownBy(() -> service.crear(solicitud(1, MedioPago.TARJETA, null), null))
                .isInstanceOf(SolicitudInvalidaException.class);
    }

    @Test
    void boletaDeOtroClienteNoSeRevela() {
        Boleta ajena = new Boleta();
        ajena.setRunCliente("222222222");
        when(boletaRepository.findByCodigo("abc")).thenReturn(Optional.of(ajena));
        UsuarioAutenticado intruso = new UsuarioAutenticado("111111111", "c@gmail.com", "Pedro", Rol.CLIENTE, false);

        assertThatThrownBy(() -> service.obtener("abc", intruso)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.obtener("abc", null)).isInstanceOf(ResourceNotFoundException.class);
    }

    private static SolicitudBoletaDTO solicitud(int cantidad, MedioPago medio, String cupon) {
        return new SolicitudBoletaDTO(
                List.of(new SolicitudBoletaDTO.Item("tc001", cantidad)),
                cupon,
                new SolicitudBoletaDTO.Cliente("Ana", "Pérez", "ana@gmail.com"),
                new SolicitudBoletaDTO.Envio("Av. Siempre Viva 123", null, "Región Metropolitana", "Santiago", null),
                medio);
    }
}

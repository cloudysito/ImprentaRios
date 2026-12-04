package imprenta.sistema.imprentabackend;

import imprenta.sistema.imprentabackend.calendarizacion.repository.ActividadRepository;
import imprenta.sistema.imprentabackend.exceptions.CodigoError;
import imprenta.sistema.imprentabackend.exceptions.NegocioException;
import imprenta.sistema.imprentabackend.pedidos.dtos.FaltanteMaterialDTO;
import imprenta.sistema.imprentabackend.pedidos.dtos.PedidoRequestDTO;
import imprenta.sistema.imprentabackend.pedidos.model.EstadoPedido;
import imprenta.sistema.imprentabackend.pedidos.model.MaterialApartado;
import imprenta.sistema.imprentabackend.pedidos.model.Pedido;
import imprenta.sistema.imprentabackend.pedidos.repository.ArchivoDisenioRepository;
import imprenta.sistema.imprentabackend.pedidos.repository.ClienteRepository;
import imprenta.sistema.imprentabackend.pedidos.repository.PedidoRepository;
import imprenta.sistema.imprentabackend.pedidos.repository.TipoProductoRepository;
import imprenta.sistema.imprentabackend.pedidos.service.IExistenciasService;
import imprenta.sistema.imprentabackend.pedidos.service.IFolioService;
import imprenta.sistema.imprentabackend.pedidos.service.impl.PedidoService;
import imprenta.sistema.imprentabackend.inventario.service.IMaterialService;
import imprenta.sistema.imprentabackend.usuarios.repository.EmpleadoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PedidoExistenciasTest {

    @Mock private PedidoRepository pedidoRepository;
    @Mock private ClienteRepository clienteRepository;
    @Mock private TipoProductoRepository tipoProductoRepository;
    @Mock private IMaterialService materialService;
    @Mock private ActividadRepository actividadRepository;
    @Mock private ArchivoDisenioRepository archivoDisenioRepository;
    @Mock private EmpleadoRepository empleadoRepository;
    @Mock private IFolioService folioService;
    @Mock private IExistenciasService existencias;
    @InjectMocks private PedidoService pedidoService;

    private final FaltanteMaterialDTO faltaPapel =
            new FaltanteMaterialDTO("ins-1", "Papel couché", "hojas", 500, 200, 300);

    private PedidoRequestDTO dto() {
        return new PedidoRequestDTO(LocalDateTime.now().plusDays(10), "Volantes", List.of(),
                "cliente-1", null, null, null);
    }

    private void capturaBasica() {
        when(folioService.generarFolio()).thenReturn("PED-2026-0010");
        when(clienteRepository.existsById("cliente-1")).thenReturn(true);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(i -> i.getArgument(0));
        when(existencias.requerimiento(any())).thenReturn(Map.of("ins-1", 500));
    }

    @Test
    void capturar_ConMaterialSuficiente_LoApartaYQuedaRegistrado() {
        capturaBasica();
        when(existencias.faltantes(anyMap(), anyList())).thenReturn(List.of());
        when(existencias.apartar(anyMap(), eq("PED-2026-0010"), eq("sec-1")))
                .thenReturn(List.of(new MaterialApartado("ins-1", 500)));

        var respuesta = pedidoService.capturarPedido(dto(), "sec-1");

        assertEquals(EstadoPedido.REGISTRADO, respuesta.estado());
        assertTrue(respuesta.faltantesMaterial().isEmpty());
        verify(existencias).apartar(Map.of("ins-1", 500), "PED-2026-0010", "sec-1");
    }

    @Test
    void capturar_SinMaterial_QuedaPendienteYNoDescuenta() {
        capturaBasica();
        when(existencias.faltantes(anyMap(), anyList())).thenReturn(List.of(faltaPapel));

        var respuesta = pedidoService.capturarPedido(dto(), "sec-1");

        assertEquals(EstadoPedido.PENDIENTE_DE_MATERIAL, respuesta.estado());
        assertEquals(List.of(faltaPapel), respuesta.faltantesMaterial());
        verify(existencias, never()).apartar(anyMap(), anyString(), anyString());
    }

    @Test
    void cancelar_AntesDeProduccion_DevuelveElMaterial() {
        Pedido pedido = new Pedido();
        pedido.setId("p1");
        pedido.setFolio("PED-1");
        pedido.setEstado(EstadoPedido.REGISTRADO);
        List<MaterialApartado> apartado = List.of(new MaterialApartado("ins-1", 500));
        pedido.setMaterialApartado(apartado);
        when(pedidoRepository.findById("p1")).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(pedido)).thenReturn(pedido);

        pedidoService.cambiarEstado("p1", EstadoPedido.CANCELADO, "dueno");

        verify(existencias).devolver(apartado, "PED-1", "pedido cancelado", "dueno");
        assertTrue(pedido.getMaterialApartado().isEmpty());
    }

    @Test
    void cancelar_EnProduccion_NoDevuelveMaterialYaUsado() {
        Pedido pedido = new Pedido();
        pedido.setId("p1");
        pedido.setEstado(EstadoPedido.EN_PRODUCCION);
        pedido.setMaterialApartado(List.of(new MaterialApartado("ins-1", 500)));
        when(pedidoRepository.findById("p1")).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(pedido)).thenReturn(pedido);

        pedidoService.cambiarEstado("p1", EstadoPedido.CANCELADO, "dueno");

        verify(existencias, never()).devolver(any(), any(), any(), any());
    }

    @Test
    void salirDePendiente_SinMaterial_NoSePermite() {
        Pedido pedido = new Pedido();
        pedido.setId("p1");
        pedido.setEstado(EstadoPedido.PENDIENTE_DE_MATERIAL);
        when(pedidoRepository.findById("p1")).thenReturn(Optional.of(pedido));
        when(existencias.faltantes(anyMap(), anyList())).thenReturn(List.of(faltaPapel));

        NegocioException e = assertThrows(NegocioException.class,
                () -> pedidoService.cambiarEstado("p1", EstadoPedido.EN_PRODUCCION, "dueno"));

        assertEquals(CodigoError.INVENTARIO_INSUFICIENTE, e.getCodigo());
        assertTrue(e.getMessage().contains("Papel couché"));
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    void liberarPendientes_ApartaYRegresaARegistradoSoloLosQueYaAlcanzan() {
        Pedido alcanza = new Pedido();
        alcanza.setId("p1");
        alcanza.setFolio("PED-1");
        alcanza.setEstado(EstadoPedido.PENDIENTE_DE_MATERIAL);
        alcanza.setHistorialEstados(new ArrayList<>());
        Pedido noAlcanza = new Pedido();
        noAlcanza.setId("p2");
        noAlcanza.setFolio("PED-2");
        noAlcanza.setEstado(EstadoPedido.PENDIENTE_DE_MATERIAL);
        when(pedidoRepository.findByEstadoOrderByFechaRegistroAsc(EstadoPedido.PENDIENTE_DE_MATERIAL))
                .thenReturn(List.of(alcanza, noAlcanza));
        when(existencias.requerimiento(any())).thenReturn(Map.of("ins-1", 100));
        when(existencias.faltantes(anyMap(), anyList())).thenReturn(List.of(), List.of(faltaPapel));
        when(existencias.apartar(anyMap(), eq("PED-1"), any())).thenReturn(List.of(new MaterialApartado("ins-1", 100)));

        List<String> liberados = pedidoService.liberarPedidosPendientes("dueno");

        assertEquals(List.of("PED-1"), liberados);
        assertEquals(EstadoPedido.REGISTRADO, alcanza.getEstado());
        assertEquals(EstadoPedido.PENDIENTE_DE_MATERIAL, noAlcanza.getEstado());
        verify(pedidoRepository).save(alcanza);
        verify(pedidoRepository, never()).save(noAlcanza);
    }

    @Test
    void reprogramarEntrega_PedidoCancelado_NoSePermite() {
        Pedido pedido = new Pedido();
        pedido.setEstado(EstadoPedido.CANCELADO);
        when(pedidoRepository.findById("p1")).thenReturn(Optional.of(pedido));

        NegocioException e = assertThrows(NegocioException.class,
                () -> pedidoService.reprogramarEntrega("p1", LocalDateTime.now().plusDays(3), "dueno"));
        assertEquals(CodigoError.PEDIDO_CERRADO, e.getCodigo());
    }
}

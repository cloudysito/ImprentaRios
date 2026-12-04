package imprenta.sistema.imprentabackend;

import imprenta.sistema.imprentabackend.calendarizacion.dtos.EntregaCalendarioDTO.RiesgoEntrega;
import imprenta.sistema.imprentabackend.calendarizacion.model.Actividad;
import imprenta.sistema.imprentabackend.calendarizacion.repository.ActividadRepository;
import imprenta.sistema.imprentabackend.calendarizacion.service.PlanEtapas;
import imprenta.sistema.imprentabackend.calendarizacion.service.ValidadorEmpalmes;
import imprenta.sistema.imprentabackend.calendarizacion.service.impl.CalendarioService;
import imprenta.sistema.imprentabackend.pedidos.dtos.PedidoResumenDTO;
import imprenta.sistema.imprentabackend.pedidos.model.EstadoPedido;
import imprenta.sistema.imprentabackend.pedidos.model.Pedido;
import imprenta.sistema.imprentabackend.pedidos.repository.PedidoRepository;
import imprenta.sistema.imprentabackend.pedidos.service.IPedidoService;
import imprenta.sistema.imprentabackend.usuarios.repository.EmpleadoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CalendarioServiceTest {

    @Mock private IPedidoService pedidoService;
    @Mock private PedidoRepository pedidoRepository;
    @Mock private ActividadRepository actividadRepository;
    @Mock private EmpleadoRepository empleadoRepository;
    @Mock private ValidadorEmpalmes validadorEmpalmes;
    @InjectMocks private CalendarioService calendarioService;

    private PedidoResumenDTO resumen(String id, LocalDateTime entrega, EstadoPedido estado) {
        return new PedidoResumenDTO(id, "PED-" + id, "Cliente", "Volantes", 100, entrega, estado);
    }

    private Actividad actividad(String pedidoId, String nombre, LocalDateTime inicio, LocalDateTime fin) {
        Actividad a = new Actividad();
        a.setId(pedidoId + "-" + nombre);
        a.setPedidoId(pedidoId);
        a.setNombreActividad(nombre);
        a.setFechaHoraInicio(inicio);
        a.setFechaHoraFin(fin);
        a.setTerminada(false);
        return a;
    }

    @Test
    void listar_SoloPedidosActivosYMarcaLosAtrasados() {
        LocalDateTime ahora = LocalDateTime.now();
        when(pedidoService.listarPedidos()).thenReturn(List.of(
                resumen("1", ahora.plusDays(30), EstadoPedido.REGISTRADO),
                resumen("2", ahora.plusHours(10), EstadoPedido.EN_PRODUCCION),   // el acabado ya debió terminar
                resumen("3", ahora.plusDays(5), EstadoPedido.ENTREGADO),
                resumen("4", ahora.plusDays(5), EstadoPedido.CANCELADO)));

        var entregas = calendarioService.listarEntregas();

        assertEquals(List.of("1", "2"), entregas.stream().map(e -> e.pedidoId()).sorted().toList());
        var atrasado = entregas.stream().filter(e -> e.pedidoId().equals("2")).findFirst().orElseThrow();
        assertEquals(RiesgoEntrega.ATRASADO, atrasado.riesgo());
        var aTiempo = entregas.stream().filter(e -> e.pedidoId().equals("1")).findFirst().orElseThrow();
        assertEquals(RiesgoEntrega.EN_TIEMPO, aTiempo.riesgo());
        assertEquals(PlanEtapas.fechaLimiteProduccion(aTiempo.fechaEntrega()), aTiempo.fechaLimiteProduccion());
    }

    @Test
    void listar_EtapaVencidaSinTerminar_EsAtraso() {
        LocalDateTime ahora = LocalDateTime.now();
        when(pedidoService.listarPedidos()).thenReturn(List.of(resumen("1", ahora.plusDays(20), EstadoPedido.EN_DISENIO)));
        when(actividadRepository.findAll()).thenReturn(List.of(
                actividad("1", "Diseño", ahora.minusDays(3), ahora.minusDays(1))));

        var entrega = calendarioService.listarEntregas().get(0);

        assertEquals(RiesgoEntrega.ATRASADO, entrega.riesgo());
        assertTrue(entrega.motivoRiesgo().startsWith("Diseño debió terminar"));
    }

    @Test
    void programar_CreaEntregaSoloDondeFalta_AsignadaAQuienRegistro() {
        LocalDateTime fecha = LocalDateTime.now().plusDays(15);
        when(pedidoService.listarPedidos()).thenReturn(List.of(
                resumen("1", fecha, EstadoPedido.REGISTRADO),
                resumen("2", fecha, EstadoPedido.REGISTRADO)));
        when(actividadRepository.findAll()).thenReturn(List.of(actividad("2", "Entrega", fecha, fecha)));
        Pedido p1 = new Pedido();
        p1.setEmpleadoId("secretaria");
        when(pedidoRepository.findById("1")).thenReturn(Optional.of(p1));
        when(empleadoRepository.existsById("secretaria")).thenReturn(true);

        calendarioService.programarEntregas("dueno");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Actividad>> guardadas = ArgumentCaptor.forClass(List.class);
        verify(actividadRepository).saveAll(guardadas.capture());
        assertEquals(1, guardadas.getValue().size());
        Actividad nueva = guardadas.getValue().get(0);
        assertEquals("1", nueva.getPedidoId());
        assertEquals("secretaria", nueva.getEmpleadoId());
        assertEquals(PlanEtapas.ENTREGA, nueva.getNombreActividad());
        assertEquals(fecha.toLocalDate(), nueva.getFechaHoraInicio().toLocalDate());
    }

    @Test
    void reprogramar_MueveEtapasSinAvanceYConservaLasQueYaEmpezaron() {
        LocalDateTime nueva = LocalDateTime.now().plusDays(30);
        Actividad disenoTerminado = actividad("1", "Diseño", LocalDateTime.now().minusDays(2), LocalDateTime.now().minusDays(1));
        disenoTerminado.setTerminada(true);
        LocalDateTime inicioOriginal = disenoTerminado.getFechaHoraInicio();
        Actividad impresion = actividad("1", "Impresión", LocalDateTime.now(), LocalDateTime.now().plusDays(2));
        when(actividadRepository.findByPedidoId("1")).thenReturn(List.of(disenoTerminado, impresion));

        calendarioService.reprogramarEntrega("1", nueva, "dueno");

        verify(pedidoService).reprogramarEntrega("1", nueva, "dueno");
        assertEquals(inicioOriginal, disenoTerminado.getFechaHoraInicio());
        assertEquals(PlanEtapas.etapa(nueva, PlanEtapas.IMPRESION).inicio(), impresion.getFechaHoraInicio());
        verify(validadorEmpalmes).validar(List.of(impresion), List.of(impresion.getId()));
        verify(actividadRepository).saveAll(List.of(impresion));
    }
}

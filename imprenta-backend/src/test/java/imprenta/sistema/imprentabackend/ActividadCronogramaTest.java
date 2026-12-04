package imprenta.sistema.imprentabackend;

import imprenta.sistema.imprentabackend.calendarizacion.dtos.MantenimientoActividadRequestDTO;
import imprenta.sistema.imprentabackend.calendarizacion.dtos.ReporteAvanceDTO;
import imprenta.sistema.imprentabackend.calendarizacion.model.Actividad;
import imprenta.sistema.imprentabackend.calendarizacion.repository.ActividadRepository;
import imprenta.sistema.imprentabackend.calendarizacion.service.PlanEtapas;
import imprenta.sistema.imprentabackend.calendarizacion.service.ValidadorEmpalmes;
import imprenta.sistema.imprentabackend.calendarizacion.service.impl.ActividadService;
import imprenta.sistema.imprentabackend.exceptions.CodigoError;
import imprenta.sistema.imprentabackend.exceptions.NegocioException;
import imprenta.sistema.imprentabackend.mantenimiento.model.Maquina;
import imprenta.sistema.imprentabackend.mantenimiento.repository.MaquinaRepository;
import imprenta.sistema.imprentabackend.pedidos.dtos.PedidoDetalleDTO;
import imprenta.sistema.imprentabackend.pedidos.model.EstadoPedido;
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
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActividadCronogramaTest {

    @Mock private ActividadRepository actividadRepository;
    @Mock private IPedidoService pedidoService;
    @Mock private EmpleadoRepository empleadoRepository;
    @Mock private MaquinaRepository maquinaRepository;
    @Mock private ValidadorEmpalmes validadorEmpalmes;
    @InjectMocks private ActividadService actividadService;

    private final LocalDateTime entrega = LocalDateTime.now().plusDays(20);

    private PedidoDetalleDTO pedido() {
        return new PedidoDetalleDTO("p1", "PED-2026-0001", "Cliente", "Volantes", 100, entrega,
                EstadoPedido.EN_PRODUCCION, 0, null, null, List.of());
    }

    @SuppressWarnings("unchecked")
    private void guardarDevuelveLoMismo() {
        when(actividadRepository.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void generar_AsignaEmpleadoDistintoPorEtapa() {
        when(pedidoService.obtenerDetalle("p1")).thenReturn(pedido());
        when(empleadoRepository.existsById(anyString())).thenReturn(true);
        guardarDevuelveLoMismo();

        var creadas = actividadService.generarCronograma("p1", "taller",
                Map.of(PlanEtapas.DISENO, "disenador", PlanEtapas.ENTREGA, "secretaria"), "dueno");

        Map<String, String> porEtapa = creadas.stream()
                .collect(java.util.stream.Collectors.toMap(a -> a.nombreActividad(), a -> a.empleadoId()));
        assertEquals("disenador", porEtapa.get(PlanEtapas.DISENO));
        assertEquals("taller", porEtapa.get(PlanEtapas.IMPRESION));
        assertEquals("taller", porEtapa.get(PlanEtapas.ACABADO));
        assertEquals("secretaria", porEtapa.get(PlanEtapas.ENTREGA));
        verify(validadorEmpalmes).validar(anyList(), anyList());
    }

    @Test
    void regenerar_ConservaEtapasConAvanceYSoloReemplazaLasDemas() {
        Actividad disenoConAvance = new Actividad();
        disenoConAvance.setId("a-diseno");
        disenoConAvance.setNombreActividad(PlanEtapas.DISENO);
        disenoConAvance.setFechaHoraInicio(entrega.minusDays(8));
        disenoConAvance.setFechaHoraFin(entrega.minusDays(7));
        disenoConAvance.setTerminada(true);
        Actividad impresionSinAvance = new Actividad();
        impresionSinAvance.setId("a-impresion");
        impresionSinAvance.setNombreActividad(PlanEtapas.IMPRESION);
        impresionSinAvance.setTerminada(false);

        when(pedidoService.obtenerDetalle("p1")).thenReturn(pedido());
        when(actividadRepository.findByPedidoId("p1")).thenReturn(List.of(disenoConAvance, impresionSinAvance));
        when(empleadoRepository.existsById("taller")).thenReturn(true);
        guardarDevuelveLoMismo();

        var resultado = actividadService.generarCronograma("p1", "taller", Map.of(), "dueno");

        verify(actividadRepository).deleteAll(List.of(impresionSinAvance));
        verify(actividadRepository, never()).deleteByPedidoId(any());
        ArgumentCaptor<List<Actividad>> nuevas = ArgumentCaptor.forClass(List.class);
        verify(actividadRepository).saveAll(nuevas.capture());
        assertEquals(3, nuevas.getValue().size());
        assertTrue(nuevas.getValue().stream().noneMatch(a -> a.getNombreActividad().equals(PlanEtapas.DISENO)));
        assertEquals(4, resultado.size());
        assertTrue(resultado.stream().anyMatch(a -> a.id().equals("a-diseno") && a.conAvance()));
        // La impresión que se reemplaza no cuenta como choque
        verify(validadorEmpalmes).validar(anyList(), eq(List.of("a-impresion")));
    }

    @Test
    void generar_SiHayEmpalme_NoBorraNadaNiGuarda() {
        when(pedidoService.obtenerDetalle("p1")).thenReturn(pedido());
        when(empleadoRepository.existsById("taller")).thenReturn(true);
        doThrow(new NegocioException(CodigoError.EMPLEADO_OCUPADO))
                .when(validadorEmpalmes).validar(anyList(), anyList());

        assertThrows(NegocioException.class,
                () -> actividadService.generarCronograma("p1", "taller", Map.of(), "dueno"));

        verify(actividadRepository, never()).deleteAll(anyList());
        verify(actividadRepository, never()).saveAll(anyList());
        verify(pedidoService, never()).alGenerarCronograma(any(), any());
    }

    @Test
    void asignarMantenimiento_CreaActividadLigadaALaMaquina() {
        when(maquinaRepository.findById("m1")).thenReturn(Optional.of(
                new Maquina("m1", "Prensa offset 2", null, null, null, null, 90, 0, null)));
        when(empleadoRepository.existsById("taller")).thenReturn(true);
        when(actividadRepository.save(any(Actividad.class))).thenAnswer(i -> {
            Actividad a = i.getArgument(0);
            a.setId("act-1");
            return a;
        });

        LocalDateTime inicio = LocalDateTime.now().plusDays(1).withHour(8);
        var creada = actividadService.asignarMantenimiento(new MantenimientoActividadRequestDTO(
                "m1", "taller", inicio, inicio.plusHours(3), null));

        assertEquals("Mantenimiento de Prensa offset 2", creada.nombreActividad());
        assertEquals("m1", creada.maquinaId());
        assertNull(creada.pedidoId());
        verify(validadorEmpalmes).validar(anyList(), anyList());
    }

    @Test
    void mantenimiento_NoAceptaReporteDePiezas() {
        Actividad mantenimiento = new Actividad();
        mantenimiento.setId("act-1");
        mantenimiento.setMaquinaId("m1");
        mantenimiento.setEmpleadoId("taller");
        when(actividadRepository.findById("act-1")).thenReturn(Optional.of(mantenimiento));

        NegocioException e = assertThrows(NegocioException.class, () -> actividadService.reportarAvance(
                "act-1", new ReporteAvanceDTO(10, 0, null, null), "taller", false));
        assertEquals(CodigoError.ACTIVIDAD_SIN_PEDIDO, e.getCodigo());
    }

    @Test
    void terminarMantenimiento_NoTocaPedidos() {
        Actividad mantenimiento = new Actividad();
        mantenimiento.setId("act-1");
        mantenimiento.setMaquinaId("m1");
        mantenimiento.setEmpleadoId("taller");
        when(actividadRepository.findById("act-1")).thenReturn(Optional.of(mantenimiento));
        when(actividadRepository.save(mantenimiento)).thenReturn(mantenimiento);
        when(maquinaRepository.findById("m1")).thenReturn(Optional.empty());

        var asignacion = actividadService.terminarActividad("act-1", "taller", false);

        assertTrue(asignacion.terminada());
        assertTrue(asignacion.esMantenimiento());
        verifyNoInteractions(pedidoService);
    }
}

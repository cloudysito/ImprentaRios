package imprenta.sistema.imprentabackend;

import imprenta.sistema.imprentabackend.calendarizacion.model.Actividad;
import imprenta.sistema.imprentabackend.calendarizacion.repository.ActividadRepository;
import imprenta.sistema.imprentabackend.calendarizacion.service.ValidadorEmpalmes;
import imprenta.sistema.imprentabackend.exceptions.CodigoError;
import imprenta.sistema.imprentabackend.exceptions.NegocioException;
import imprenta.sistema.imprentabackend.pedidos.repository.PedidoRepository;
import imprenta.sistema.imprentabackend.usuarios.model.Empleado;
import imprenta.sistema.imprentabackend.usuarios.repository.EmpleadoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ValidadorEmpalmesTest {

    @Mock private ActividadRepository actividadRepository;
    @Mock private EmpleadoRepository empleadoRepository;
    @Mock private PedidoRepository pedidoRepository;
    @InjectMocks private ValidadorEmpalmes validador;

    private static final LocalDateTime LUNES = LocalDateTime.of(2027, 1, 4, 8, 0);

    private Actividad actividad(String id, String nombre, LocalDateTime inicio, LocalDateTime fin) {
        Actividad a = new Actividad();
        a.setId(id);
        a.setNombreActividad(nombre);
        a.setFechaHoraInicio(inicio);
        a.setFechaHoraFin(fin);
        a.setEmpleadoId("ana");
        a.setTerminada(false);
        return a;
    }

    @Test
    void choqueDeHorario_LanzaEmpleadoOcupadoConDetalle() {
        lenient().when(empleadoRepository.findById("ana"))
                .thenReturn(Optional.of(new Empleado("ana", "Ana", "ana", null, null, true)));
        when(actividadRepository.findByEmpleadoId("ana")).thenReturn(List.of(
                actividad("a1", "Impresión", LUNES, LUNES.plusDays(2).withHour(17))));

        NegocioException e = assertThrows(NegocioException.class, () -> validador.validar(
                List.of(actividad(null, "Acabado", LUNES.plusDays(1), LUNES.plusDays(1).withHour(17))), List.of()));

        assertEquals(CodigoError.EMPLEADO_OCUPADO, e.getCodigo());
        assertTrue(e.getMessage().startsWith("Ana ya tiene asignado \"Impresión\""));
    }

    @Test
    void horariosSeguidos_NoChocan() {
        when(actividadRepository.findByEmpleadoId("ana")).thenReturn(List.of(
                actividad("a1", "Impresión", LUNES, LUNES.withHour(17))));

        assertDoesNotThrow(() -> validador.validar(
                List.of(actividad(null, "Acabado", LUNES.withHour(17), LUNES.withHour(19))), List.of()));
    }

    @Test
    void actividadTerminadaOEntrega_NoCuentan() {
        Actividad terminada = actividad("a1", "Impresión", LUNES, LUNES.withHour(17));
        terminada.setTerminada(true);
        Actividad entrega = actividad("a2", "Entrega", LUNES, LUNES.withHour(17));
        when(actividadRepository.findByEmpleadoId("ana")).thenReturn(List.of(terminada, entrega));

        assertDoesNotThrow(() -> validador.validar(
                List.of(actividad(null, "Diseño", LUNES.plusHours(1), LUNES.plusHours(3))), List.of()));
    }

    @Test
    void actividadesQueSeReemplazan_NoCuentan() {
        when(actividadRepository.findByEmpleadoId("ana")).thenReturn(List.of(
                actividad("a1", "Diseño", LUNES, LUNES.withHour(17))));

        assertDoesNotThrow(() -> validador.validar(
                List.of(actividad(null, "Diseño", LUNES, LUNES.withHour(17))), List.of("a1")));
    }
}

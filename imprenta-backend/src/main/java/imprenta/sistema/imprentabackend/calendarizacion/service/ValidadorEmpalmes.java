package imprenta.sistema.imprentabackend.calendarizacion.service;

import imprenta.sistema.imprentabackend.calendarizacion.model.Actividad;
import imprenta.sistema.imprentabackend.calendarizacion.repository.ActividadRepository;
import imprenta.sistema.imprentabackend.exceptions.CodigoError;
import imprenta.sistema.imprentabackend.exceptions.NegocioException;
import imprenta.sistema.imprentabackend.pedidos.model.Pedido;
import imprenta.sistema.imprentabackend.pedidos.repository.PedidoRepository;
import imprenta.sistema.imprentabackend.usuarios.model.Empleado;
import imprenta.sistema.imprentabackend.usuarios.repository.EmpleadoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Evita que a un empleado se le asignen dos trabajos al mismo tiempo.
 *
 * Reglas
 *  - Dos actividades chocan si sus horarios se enciman (el fin de una es después del inicio de la otra).
 *  - Las actividades ya terminadas no cuentan, ese tiempo ya quedó libre.
 *  - Las entregas no cuentan. Entregar un pedido toma minutos y la misma persona puede entregar varios en un día.
 */
@Component
@RequiredArgsConstructor
public class ValidadorEmpalmes {

    private static final DateTimeFormatter FORMATO =
            DateTimeFormatter.ofPattern("d 'de' MMM HH:mm", Locale.of("es", "MX"));

    private final ActividadRepository actividadRepository;
    private final EmpleadoRepository empleadoRepository;
    private final PedidoRepository pedidoRepository;

    /**
     * Revisa las actividades nuevas contra lo que el empleado ya tiene asignado y entre ellas mismas.
     *
     * @param nuevas     actividades que se quieren guardar
     * @param ignorarIds actividades que se van a reemplazar o mover, no cuentan como choque
     */
    public void validar(List<Actividad> nuevas, Collection<String> ignorarIds) {
        Set<String> ignorar = ignorarIds == null ? Set.of() : Set.copyOf(ignorarIds.stream().filter(Objects::nonNull).toList());

        for (int i = 0; i < nuevas.size(); i++) {
            Actividad nueva = nuevas.get(i);
            if (!cuenta(nueva)) {
                continue;
            }

            for (Actividad existente : actividadRepository.findByEmpleadoId(nueva.getEmpleadoId())) {
                if (existente.getId() != null && (ignorar.contains(existente.getId())
                        || existente.getId().equals(nueva.getId()))) {
                    continue;
                }
                if (cuenta(existente) && seEnciman(nueva, existente)) {
                    throw new NegocioException(CodigoError.EMPLEADO_OCUPADO, mensaje(nueva, existente));
                }
            }

            for (int j = 0; j < i; j++) {
                Actividad otra = nuevas.get(j);
                if (cuenta(otra) && Objects.equals(otra.getEmpleadoId(), nueva.getEmpleadoId())
                        && seEnciman(nueva, otra)) {
                    throw new NegocioException(CodigoError.EMPLEADO_OCUPADO, mensaje(nueva, otra));
                }
            }
        }
    }

    private boolean cuenta(Actividad a) {
        return a.getEmpleadoId() != null
                && a.getFechaHoraInicio() != null
                && a.getFechaHoraFin() != null
                && !Boolean.TRUE.equals(a.getTerminada())
                && !PlanEtapas.esEntrega(a.getNombreActividad());
    }

    private boolean seEnciman(Actividad a, Actividad b) {
        return a.getFechaHoraInicio().isBefore(b.getFechaHoraFin())
                && b.getFechaHoraInicio().isBefore(a.getFechaHoraFin());
    }

    private String mensaje(Actividad nueva, Actividad ocupada) {
        String empleado = empleadoRepository.findById(nueva.getEmpleadoId())
                .map(Empleado::getNombre)
                .orElse("El empleado");
        String referencia = ocupada.getPedidoId() == null
                ? ""
                : pedidoRepository.findById(ocupada.getPedidoId())
                        .map(Pedido::getFolio)
                        .map(folio -> " del folio " + folio)
                        .orElse("");
        return String.format("%s ya tiene asignado \"%s\"%s del %s al %s, que se cruza con %s",
                empleado,
                ocupada.getNombreActividad(),
                referencia,
                FORMATO.format(ocupada.getFechaHoraInicio()),
                FORMATO.format(ocupada.getFechaHoraFin()),
                nueva.getNombreActividad());
    }
}

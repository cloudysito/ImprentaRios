package imprenta.sistema.imprentabackend.calendarizacion.service.impl;

import imprenta.sistema.imprentabackend.calendarizacion.dtos.EntregaCalendarioDTO;
import imprenta.sistema.imprentabackend.calendarizacion.dtos.EntregaCalendarioDTO.RiesgoEntrega;
import imprenta.sistema.imprentabackend.calendarizacion.mapper.ActividadMapper;
import imprenta.sistema.imprentabackend.calendarizacion.model.Actividad;
import imprenta.sistema.imprentabackend.calendarizacion.repository.ActividadRepository;
import imprenta.sistema.imprentabackend.calendarizacion.service.ICalendarioService;
import imprenta.sistema.imprentabackend.calendarizacion.service.PlanEtapas;
import imprenta.sistema.imprentabackend.calendarizacion.service.ValidadorEmpalmes;
import imprenta.sistema.imprentabackend.pedidos.dtos.PedidoResumenDTO;
import imprenta.sistema.imprentabackend.pedidos.model.EstadoPedido;
import imprenta.sistema.imprentabackend.pedidos.model.Pedido;
import imprenta.sistema.imprentabackend.pedidos.repository.PedidoRepository;
import imprenta.sistema.imprentabackend.pedidos.service.IPedidoService;
import imprenta.sistema.imprentabackend.usuarios.repository.EmpleadoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CalendarioService implements ICalendarioService {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("d 'de' MMM", Locale.of("es", "MX"));

    private final IPedidoService pedidoService;
    private final PedidoRepository pedidoRepository;
    private final ActividadRepository actividadRepository;
    private final EmpleadoRepository empleadoRepository;
    private final ValidadorEmpalmes validadorEmpalmes;

    @Override
    public List<EntregaCalendarioDTO> listarEntregas() {
        Map<String, List<Actividad>> porPedido = actividadRepository.findAll().stream()
                .filter(a -> a.getPedidoId() != null)
                .collect(Collectors.groupingBy(Actividad::getPedidoId));
        Map<String, String> nombres = new HashMap<>();
        empleadoRepository.findAll().forEach(e -> nombres.put(e.getId(), e.getNombre()));
        LocalDateTime ahora = LocalDateTime.now();

        return pedidoService.listarPedidos().stream()
                .filter(this::estaActivo)
                .sorted(Comparator.comparing(PedidoResumenDTO::fechaEntrega))
                .map(p -> aEntrega(p, porPedido.getOrDefault(p.id(), List.of()), nombres, ahora))
                .toList();
    }

    @Override
    public List<EntregaCalendarioDTO> programarEntregas(String solicitanteId) {
        Map<String, List<Actividad>> porPedido = actividadRepository.findAll().stream()
                .filter(a -> a.getPedidoId() != null)
                .collect(Collectors.groupingBy(Actividad::getPedidoId));

        List<Actividad> nuevas = new ArrayList<>();
        for (PedidoResumenDTO p : pedidoService.listarPedidos()) {
            if (!estaActivo(p) || entregaDe(porPedido.getOrDefault(p.id(), List.of())).isPresent()) {
                continue;
            }
            // La entrega la hace quien registró el pedido (la secretaria), o el dueño si ya no existe
            String responsable = pedidoRepository.findById(p.id())
                    .map(Pedido::getEmpleadoId)
                    .filter(empleadoRepository::existsById)
                    .orElse(solicitanteId);

            PlanEtapas.Etapa etapa = PlanEtapas.etapa(p.fechaEntrega(), PlanEtapas.ENTREGA);
            Actividad entrega = new Actividad();
            entrega.setNombreActividad(PlanEtapas.ENTREGA);
            entrega.setDescripcion("Entrega del folio " + p.folio());
            entrega.setFechaHoraInicio(etapa.inicio());
            entrega.setFechaHoraFin(etapa.fin());
            entrega.setPedidoId(p.id());
            entrega.setEmpleadoId(responsable);
            entrega.setTerminada(false);
            nuevas.add(entrega);
        }
        if (!nuevas.isEmpty()) {
            actividadRepository.saveAll(nuevas);
        }
        return listarEntregas();
    }

    @Override
    public List<EntregaCalendarioDTO> reprogramarEntrega(String pedidoId, LocalDateTime nuevaFecha, String solicitanteId) {
        // Las etapas que no han empezado se recorren a las nuevas fechas. Las que ya tienen avance se quedan
        Map<String, PlanEtapas.Etapa> etapas = PlanEtapas.calcular(nuevaFecha).stream()
                .collect(Collectors.toMap(PlanEtapas.Etapa::nombre, e -> e));
        List<Actividad> movidas = new ArrayList<>();
        for (Actividad a : actividadRepository.findByPedidoId(pedidoId)) {
            PlanEtapas.Etapa etapa = etapas.get(a.getNombreActividad());
            if (etapa == null || ActividadMapper.tieneAvance(a)) {
                continue;
            }
            a.setFechaHoraInicio(etapa.inicio());
            a.setFechaHoraFin(etapa.fin());
            movidas.add(a);
        }
        // Primero se revisan los choques de horario, para no cambiar la fecha si algo no cabe
        validadorEmpalmes.validar(movidas, movidas.stream().map(Actividad::getId).toList());
        pedidoService.reprogramarEntrega(pedidoId, nuevaFecha, solicitanteId);
        if (!movidas.isEmpty()) {
            actividadRepository.saveAll(movidas);
        }
        return listarEntregas();
    }

    private boolean estaActivo(PedidoResumenDTO p) {
        return p.fechaEntrega() != null
                && p.estado() != EstadoPedido.ENTREGADO
                && p.estado() != EstadoPedido.CANCELADO;
    }

    private Optional<Actividad> entregaDe(List<Actividad> actividades) {
        return actividades.stream().filter(a -> PlanEtapas.esEntrega(a.getNombreActividad())).findFirst();
    }

    private EntregaCalendarioDTO aEntrega(PedidoResumenDTO p, List<Actividad> actividades,
                                          Map<String, String> nombres, LocalDateTime ahora) {
        LocalDateTime limite = PlanEtapas.fechaLimiteProduccion(p.fechaEntrega());
        LocalDateTime inicioNecesario = PlanEtapas.inicioNecesario(p.fechaEntrega());
        Optional<Actividad> entrega = entregaDe(actividades);
        boolean tieneCronograma = actividades.stream().anyMatch(a -> !PlanEtapas.esEntrega(a.getNombreActividad()));

        RiesgoEntrega riesgo = RiesgoEntrega.EN_TIEMPO;
        String motivo = null;
        if (p.estado() == EstadoPedido.TERMINADO) {
            motivo = "Terminado, listo para entregar";
        } else if (ahora.isAfter(limite)) {
            riesgo = RiesgoEntrega.ATRASADO;
            motivo = "Ya pasó la fecha límite de producción (" + DIA.format(limite) + ")";
        } else {
            Optional<Actividad> vencida = actividades.stream()
                    .filter(a -> !PlanEtapas.esEntrega(a.getNombreActividad()))
                    .filter(a -> !Boolean.TRUE.equals(a.getTerminada()))
                    .filter(a -> a.getFechaHoraFin() != null && a.getFechaHoraFin().isBefore(ahora))
                    .min(Comparator.comparing(Actividad::getFechaHoraFin));
            if (vencida.isPresent()) {
                riesgo = RiesgoEntrega.ATRASADO;
                motivo = vencida.get().getNombreActividad() + " debió terminar el "
                        + DIA.format(vencida.get().getFechaHoraFin());
            } else if (p.estado() == EstadoPedido.PENDIENTE_DE_MATERIAL) {
                riesgo = RiesgoEntrega.JUSTO;
                motivo = "Esperando material";
            } else if (!tieneCronograma && ahora.isAfter(inicioNecesario)) {
                riesgo = RiesgoEntrega.JUSTO;
                motivo = "Sin cronograma y ya no alcanzan los días de todas las etapas";
            }
        }

        return new EntregaCalendarioDTO(
                p.id(), p.folio(), p.clienteNombre(), p.producto(), p.piezas(), p.estado(),
                p.fechaEntrega(), limite, inicioNecesario,
                entrega.isPresent(),
                entrega.map(Actividad::getEmpleadoId).map(nombres::get).filter(Objects::nonNull).orElse(null),
                tieneCronograma,
                riesgo,
                motivo);
    }
}

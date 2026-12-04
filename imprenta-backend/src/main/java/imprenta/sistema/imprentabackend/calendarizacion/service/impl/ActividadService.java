package imprenta.sistema.imprentabackend.calendarizacion.service.impl;

import imprenta.sistema.imprentabackend.calendarizacion.dtos.ActividadRequestDTO;
import imprenta.sistema.imprentabackend.calendarizacion.dtos.ActividadResponseDTO;
import imprenta.sistema.imprentabackend.calendarizacion.dtos.AsignacionDTO;
import imprenta.sistema.imprentabackend.calendarizacion.dtos.MantenimientoActividadRequestDTO;
import imprenta.sistema.imprentabackend.calendarizacion.dtos.ReporteAvanceDTO;
import imprenta.sistema.imprentabackend.calendarizacion.mapper.ActividadMapper;
import imprenta.sistema.imprentabackend.calendarizacion.model.Actividad;
import imprenta.sistema.imprentabackend.calendarizacion.repository.ActividadRepository;
import imprenta.sistema.imprentabackend.calendarizacion.service.IActividadService;
import imprenta.sistema.imprentabackend.calendarizacion.service.PlanEtapas;
import imprenta.sistema.imprentabackend.calendarizacion.service.ValidadorEmpalmes;
import imprenta.sistema.imprentabackend.auth.UsuarioActual;
import imprenta.sistema.imprentabackend.exceptions.CodigoError;
import imprenta.sistema.imprentabackend.exceptions.NegocioException;
import imprenta.sistema.imprentabackend.mantenimiento.model.Maquina;
import imprenta.sistema.imprentabackend.mantenimiento.repository.MaquinaRepository;
import imprenta.sistema.imprentabackend.pedidos.dtos.PedidoDetalleDTO;
import imprenta.sistema.imprentabackend.pedidos.model.EstadoPedido;
import imprenta.sistema.imprentabackend.pedidos.service.IPedidoService;
import imprenta.sistema.imprentabackend.usuarios.repository.EmpleadoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ActividadService implements IActividadService {
    private final ActividadRepository actividadRepository;
    private final IPedidoService pedidoService;
    private final EmpleadoRepository empleadoRepository;
    private final MaquinaRepository maquinaRepository;
    private final ValidadorEmpalmes validadorEmpalmes;

    @Override
    public ActividadResponseDTO agregarActividad(ActividadRequestDTO dto) {
        validarEmpleado(dto.empleadoId());
        Actividad actividad = ActividadMapper.toEntity(dto);
        validadorEmpalmes.validar(List.of(actividad), List.of());
        pedidoService.alGenerarCronograma(dto.pedidoId(), UsuarioActual.empleadoId());
        Actividad guardado = actividadRepository.save(actividad);
        return ActividadMapper.toResponse(guardado);
    }

    @Override
    public void eliminarActividad(String id) {
        actividadRepository.delete(obtenerActividad(id));
    }

    @Override
    public ActividadResponseDTO actualizarActividad(String id, ActividadRequestDTO dto) {
        validarEmpleado(dto.empleadoId());
        Actividad actividad = obtenerActividad(id);
        ActividadMapper.actualizarEntidad(actividad, dto);
        validadorEmpalmes.validar(List.of(actividad), List.of(id));
        return ActividadMapper.toResponse(actividadRepository.save(actividad));
    }

    /**
     * Crea una actividad por etapa del pedido (Diseño, Impresión, Acabado y Entrega).
     * Cada etapa puede ir con un empleado distinto. Si ya había cronograma, las etapas
     * con avance reportado se conservan y solo se reemplazan las que no han empezado.
     */
    @Override
    public List<ActividadResponseDTO> generarCronograma(
            String pedidoId,
            String empleadoId,
            Map<String, String> empleadosPorEtapa,
            String solicitanteId
    ) {
        PedidoDetalleDTO pedido = pedidoService.obtenerDetalle(pedidoId);
        if (pedido.fechaEntrega() == null) {
            throw new NegocioException(CodigoError.PEDIDO_NO_ENCONTRADO);
        }
        if (pedido.estado() == EstadoPedido.CANCELADO) {
            throw new NegocioException(CodigoError.PEDIDO_CERRADO);
        }

        List<Actividad> anteriores = actividadRepository.findByPedidoId(pedidoId);
        List<Actividad> conservadas = anteriores.stream().filter(ActividadMapper::tieneAvance).toList();
        List<Actividad> reemplazadas = anteriores.stream().filter(a -> !ActividadMapper.tieneAvance(a)).toList();
        Set<String> etapasConAvance = conservadas.stream()
                .map(Actividad::getNombreActividad)
                .collect(Collectors.toSet());

        Map<String, String> porEtapa = empleadosPorEtapa == null ? Map.of() : empleadosPorEtapa;
        List<Actividad> nuevas = new ArrayList<>();
        for (PlanEtapas.Etapa etapa : PlanEtapas.calcular(pedido.fechaEntrega())) {
            if (etapasConAvance.contains(etapa.nombre())) {
                continue;
            }
            String responsable = textoONull(porEtapa.get(etapa.nombre()));
            if (responsable == null) {
                responsable = textoONull(empleadoId);
            }
            validarEmpleado(responsable);

            Actividad actividad = new Actividad();
            actividad.setNombreActividad(etapa.nombre());
            actividad.setDescripcion(etapa.nombre() + " del folio " + pedido.folio());
            actividad.setFechaHoraInicio(etapa.inicio());
            actividad.setFechaHoraFin(etapa.fin());
            actividad.setPedidoId(pedidoId);
            actividad.setEmpleadoId(responsable);
            actividad.setTerminada(false);
            nuevas.add(actividad);
        }

        validadorEmpalmes.validar(nuevas, reemplazadas.stream().map(Actividad::getId).toList());

        if (!reemplazadas.isEmpty()) {
            actividadRepository.deleteAll(reemplazadas);
        }
        List<Actividad> guardadas = nuevas.isEmpty() ? List.of() : actividadRepository.saveAll(nuevas);
        pedidoService.alGenerarCronograma(pedidoId, solicitanteId);

        List<Actividad> resultado = new ArrayList<>(conservadas);
        resultado.addAll(guardadas);
        resultado.sort(Comparator.comparing(Actividad::getFechaHoraInicio,
                Comparator.nullsLast(Comparator.naturalOrder())));
        Map<String, String> nombres = nombresDeEmpleados();
        return resultado.stream().map(a -> aRespuesta(a, nombres)).toList();
    }

    @Override
    public List<ActividadResponseDTO> eliminarCronograma(String pedidoId) {
        pedidoService.obtenerDetalle(pedidoId);
        actividadRepository.deleteByPedidoId(pedidoId);
        return List.of();
    }

    @Override
    public ActividadResponseDTO asignarMantenimiento(MantenimientoActividadRequestDTO dto) {
        Maquina maquina = maquinaRepository.findById(dto.maquinaId())
                .orElseThrow(() -> new NegocioException(CodigoError.MAQUINA_NO_ENCONTRADA));
        validarEmpleado(dto.empleadoId());
        if (!dto.fechaHoraFin().isAfter(dto.fechaHoraInicio())) {
            throw new NegocioException(CodigoError.RANGO_DE_FECHAS_INVALIDO);
        }

        Actividad actividad = new Actividad();
        actividad.setNombreActividad("Mantenimiento de " + maquina.getNombre());
        String descripcion = textoONull(dto.descripcion());
        actividad.setDescripcion(descripcion != null ? descripcion : "Servicio a " + maquina.getNombre());
        actividad.setFechaHoraInicio(dto.fechaHoraInicio());
        actividad.setFechaHoraFin(dto.fechaHoraFin());
        actividad.setEmpleadoId(dto.empleadoId());
        actividad.setMaquinaId(maquina.getId());
        actividad.setTerminada(false);

        validadorEmpalmes.validar(List.of(actividad), List.of());
        Actividad guardada = actividadRepository.save(actividad);
        return aRespuesta(guardada, nombresDeEmpleados());
    }

    @Override
    public ActividadResponseDTO buscarActividad(String id) {
        return ActividadMapper.toResponse(obtenerActividad(id));
    }

    @Override
    public List<ActividadResponseDTO> listarActividades(String pedidoId) {
        Map<String, String> nombres = nombresDeEmpleados();

        return actividadRepository.findAll().stream()
                .filter(a -> pedidoId == null || pedidoId.isBlank() || pedidoId.equals(a.getPedidoId()))
                .sorted(Comparator.comparing(Actividad::getFechaHoraInicio,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(a -> aRespuesta(a, nombres))
                .toList();
    }

    @Override
    public List<AsignacionDTO> misAsignaciones(String empleadoId, LocalDate fecha) {
        if (empleadoId == null) {
            return List.of();
        }
        LocalDate dia = fecha != null ? fecha : LocalDate.now();

        List<Actividad> delDia = actividadRepository.findByEmpleadoId(empleadoId).stream()
                .filter(a -> a.getFechaHoraInicio() != null && a.getFechaHoraFin() != null)
                .filter(a -> cubreElDia(a, dia) || terminadaElDiaAnterior(a, dia))
                .sorted(Comparator.comparing(Actividad::getFechaHoraInicio))
                .toList();

        // Cada pedido se consulta una sola vez aunque tenga varias actividades
        Map<String, PedidoDetalleDTO> pedidos = new HashMap<>();
        List<AsignacionDTO> resultado = new ArrayList<>();
        for (Actividad a : delDia) {
            if (esMantenimiento(a)) {
                resultado.add(aAsignacionMantenimiento(a));
                continue;
            }
            PedidoDetalleDTO pedido = pedidos.computeIfAbsent(a.getPedidoId(), this::buscarPedidoOrNull);
            if (pedido != null) {
                resultado.add(aAsignacion(a, pedido));
            }
        }
        return resultado;
    }

    @Override
    public AsignacionDTO reportarAvance(String id, ReporteAvanceDTO dto, String empleadoId, boolean esDueno) {
        Actividad actividad = obtenerActividad(id);
        validarQueEsSuya(actividad, empleadoId, esDueno);
        if (Boolean.TRUE.equals(actividad.getTerminada())) {
            throw new NegocioException(CodigoError.ACTIVIDAD_YA_TERMINADA);
        }
        if (esMantenimiento(actividad)) {
            throw new NegocioException(CodigoError.ACTIVIDAD_SIN_PEDIDO);
        }

        PedidoDetalleDTO pedido = pedidoService.obtenerDetalle(actividad.getPedidoId());
        if (dto.piezasTerminadas() > pedido.piezas()) {
            throw new NegocioException(CodigoError.PIEZAS_EXCEDEN_TOTAL);
        }

        // Antes de guardar, por si el pedido sigue esperando material
        pedidoService.iniciarProduccion(actividad.getPedidoId(), UsuarioActual.empleadoId());

        actividad.setPiezasTerminadas(dto.piezasTerminadas());
        actividad.setMerma(dto.merma());
        actividad.setMotivoMerma(textoONull(dto.motivoMerma()));
        actividad.setObservaciones(textoONull(dto.observaciones()));
        actividad.setUltimoReporte(LocalDateTime.now());

        Actividad guardada = actividadRepository.save(actividad);
        pedido = pedidoService.obtenerDetalle(actividad.getPedidoId());   // actualiza el estado

        return aAsignacion(guardada, pedido);
    }

    @Override
    public AsignacionDTO terminarActividad(String id, String empleadoId, boolean esDueno) {
        Actividad actividad = obtenerActividad(id);
        validarQueEsSuya(actividad, empleadoId, esDueno);
        if (Boolean.TRUE.equals(actividad.getTerminada())) {
            throw new NegocioException(CodigoError.ACTIVIDAD_YA_TERMINADA);
        }

        if (esMantenimiento(actividad)) {
            actividad.setTerminada(true);
            actividad.setUltimoReporte(LocalDateTime.now());
            return aAsignacionMantenimiento(actividadRepository.save(actividad));
        }

        PedidoDetalleDTO pedido = pedidoService.obtenerDetalle(actividad.getPedidoId());
        pedidoService.iniciarProduccion(actividad.getPedidoId(), UsuarioActual.empleadoId());

        actividad.setPiezasTerminadas(pedido.piezas());
        actividad.setTerminada(true);
        actividad.setUltimoReporte(LocalDateTime.now());
        Actividad guardada = actividadRepository.save(actividad);

        pedido = pedidoService.obtenerDetalle(actividad.getPedidoId());   // actualiza el estado

        // Si ya terminaron todas las actividades del pedido, el pedido pasa a Terminado
        boolean todasTerminadas = actividadRepository.findByPedidoId(actividad.getPedidoId()).stream()
                .allMatch(a -> Boolean.TRUE.equals(a.getTerminada()));
        boolean puedeTerminar = pedido.estado() != EstadoPedido.TERMINADO
                && pedido.estado() != EstadoPedido.ENTREGADO
                && pedido.estado() != EstadoPedido.CANCELADO;
        if (todasTerminadas && puedeTerminar) {
            pedido = pedidoService.cambiarEstado(
                    actividad.getPedidoId(),
                    EstadoPedido.TERMINADO,
                    UsuarioActual.empleadoId()
            );
        }

        return aAsignacion(guardada, pedido);
    }

    private boolean esMantenimiento(Actividad a) {
        return a.getPedidoId() == null && a.getMaquinaId() != null;
    }

    private void validarEmpleado(String empleadoId) {
        if (empleadoId == null || !empleadoRepository.existsById(empleadoId)) {
            throw new NegocioException(CodigoError.EMPLEADO_NO_ENCONTRADO);
        }
    }

    private Map<String, String> nombresDeEmpleados() {
        Map<String, String> nombres = new HashMap<>();
        empleadoRepository.findAll().forEach(e -> nombres.put(e.getId(), e.getNombre()));
        return nombres;
    }

    private ActividadResponseDTO aRespuesta(Actividad a, Map<String, String> nombres) {
        return new ActividadResponseDTO(
                a.getId(), a.getNombreActividad(), a.getDescripcion(),
                a.getFechaHoraInicio(), a.getFechaHoraFin(),
                a.getPedidoId(), a.getEmpleadoId(),
                nombres.get(a.getEmpleadoId()),
                a.getMaquinaId(),
                ActividadMapper.tieneAvance(a));
    }

    private boolean cubreElDia(Actividad a, LocalDate dia) {
        return !a.getFechaHoraInicio().toLocalDate().isAfter(dia)
                && !a.getFechaHoraFin().toLocalDate().isBefore(dia);
    }

    // También incluye las que se terminaron ayer
    private boolean terminadaElDiaAnterior(Actividad a, LocalDate dia) {
        return Boolean.TRUE.equals(a.getTerminada())
                && a.getUltimoReporte() != null
                && a.getUltimoReporte().toLocalDate().equals(dia.minusDays(1));
    }

    private void validarQueEsSuya(Actividad actividad, String empleadoId, boolean esDueno) {
        if (!esDueno && !Objects.equals(actividad.getEmpleadoId(), empleadoId)) {
            throw new NegocioException(CodigoError.ACTIVIDAD_NO_ASIGNADA);
        }
    }

    private PedidoDetalleDTO buscarPedidoOrNull(String pedidoId) {
        if (pedidoId == null) {
            return null;
        }
        try {
            return pedidoService.obtenerDetalle(pedidoId);
        } catch (NegocioException e) {
            return null; // pedido borrado, la actividad no se muestra
        }
    }

    private AsignacionDTO aAsignacion(Actividad a, PedidoDetalleDTO p) {
        return new AsignacionDTO(
                a.getId(), a.getNombreActividad(), a.getFechaHoraInicio(), a.getFechaHoraFin(),
                p.id(), p.folio(), p.clienteNombre(), p.producto(), p.piezas(), p.fechaEntrega(), p.estado(),
                Objects.requireNonNullElse(a.getPiezasTerminadas(), 0),
                Objects.requireNonNullElse(a.getMerma(), 0),
                a.getMotivoMerma(), a.getObservaciones(), a.getUltimoReporte(),
                Boolean.TRUE.equals(a.getTerminada()),
                false,
                null);
    }

    private AsignacionDTO aAsignacionMantenimiento(Actividad a) {
        String maquina = maquinaRepository.findById(a.getMaquinaId())
                .map(Maquina::getNombre)
                .orElse("Máquina eliminada");
        return new AsignacionDTO(
                a.getId(), a.getNombreActividad(), a.getFechaHoraInicio(), a.getFechaHoraFin(),
                null, null, null, a.getDescripcion(), 0, null, null,
                0, 0, null, a.getObservaciones(), a.getUltimoReporte(),
                Boolean.TRUE.equals(a.getTerminada()),
                true,
                maquina);
    }

    private String textoONull(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    private Actividad obtenerActividad(String id) {
        return actividadRepository.findById(id)
                .orElseThrow(() -> new NegocioException(CodigoError.ACTIVIDAD_NO_ENCONTRADA));
    }
}

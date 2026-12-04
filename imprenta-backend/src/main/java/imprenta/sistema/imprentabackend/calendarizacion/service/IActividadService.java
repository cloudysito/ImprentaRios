package imprenta.sistema.imprentabackend.calendarizacion.service;

import imprenta.sistema.imprentabackend.calendarizacion.dtos.ActividadRequestDTO;
import imprenta.sistema.imprentabackend.calendarizacion.dtos.ActividadResponseDTO;
import imprenta.sistema.imprentabackend.calendarizacion.dtos.AsignacionDTO;
import imprenta.sistema.imprentabackend.calendarizacion.dtos.MantenimientoActividadRequestDTO;
import imprenta.sistema.imprentabackend.calendarizacion.dtos.ReporteAvanceDTO;

import java.time.LocalDate;
import java.util.List;

public interface IActividadService {
    ActividadResponseDTO agregarActividad(ActividadRequestDTO dto);
    void eliminarActividad(String id);
    ActividadResponseDTO actualizarActividad(String id, ActividadRequestDTO dto);
    ActividadResponseDTO buscarActividad(String id);
    List<ActividadResponseDTO> listarActividades(String pedidoId);

    List<AsignacionDTO> misAsignaciones(String empleadoId, LocalDate fecha);
    AsignacionDTO reportarAvance(String id, ReporteAvanceDTO dto, String empleadoId, boolean esDueno);
    AsignacionDTO terminarActividad(String id, String empleadoId, boolean esDueno);
    default List<ActividadResponseDTO> generarCronograma(String pedidoId, String empleadoId, String solicitanteId) {
        return generarCronograma(pedidoId, empleadoId, java.util.Map.of(), solicitanteId);
    }

    List<ActividadResponseDTO> generarCronograma(String pedidoId, String empleadoId,
                                                 java.util.Map<String, String> empleadosPorEtapa,
                                                 String solicitanteId);

    ActividadResponseDTO asignarMantenimiento(MantenimientoActividadRequestDTO dto);
    List<ActividadResponseDTO> eliminarCronograma(String pedidoId);
}

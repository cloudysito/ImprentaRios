package imprenta.sistema.imprentabackend.calendarizacion.dtos;

import java.time.LocalDateTime;

public record ActividadResponseDTO(
        String id,
        String nombreActividad,
        String descripcion,
        LocalDateTime fechaHoraInicio,
        LocalDateTime fechaHoraFin,
        String pedidoId,
        String empleadoId,
        String empleadoNombre,
        // Solo en mantenimientos
        String maquinaId,
        // Ya tiene piezas reportadas o se terminó. Al regenerar el cronograma no se toca
        boolean conAvance
) {}

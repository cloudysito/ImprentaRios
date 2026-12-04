package imprenta.sistema.imprentabackend.calendarizacion.dtos;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

// El dueño le asigna a un empleado el mantenimiento de una máquina en un bloque de tiempo
public record MantenimientoActividadRequestDTO(
        @NotBlank(message = "La máquina es obligatoria")
        String maquinaId,
        @NotBlank(message = "El empleado es obligatorio")
        String empleadoId,
        @NotNull(message = "La fecha de inicio es obligatoria")
        LocalDateTime fechaHoraInicio,
        @NotNull(message = "La fecha de fin es obligatoria")
        LocalDateTime fechaHoraFin,
        @Size(max = 500, message = "La descripción no puede superar los 500 caracteres")
        String descripcion
) {
    @AssertTrue(message = "La fecha de fin debe ser posterior a la de inicio")
    public boolean isRangoValido() {
        return fechaHoraInicio == null || fechaHoraFin == null
                || fechaHoraFin.isAfter(fechaHoraInicio);
    }
}

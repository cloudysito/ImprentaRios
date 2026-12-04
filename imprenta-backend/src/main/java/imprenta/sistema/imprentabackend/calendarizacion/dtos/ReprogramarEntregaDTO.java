package imprenta.sistema.imprentabackend.calendarizacion.dtos;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record ReprogramarEntregaDTO(
        @NotNull(message = "La nueva fecha de entrega es obligatoria")
        @Future(message = "La fecha de entrega debe ser futura")
        LocalDateTime fechaEntrega
) {
}

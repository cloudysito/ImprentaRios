package imprenta.sistema.imprentabackend.calendarizacion.dtos;

import imprenta.sistema.imprentabackend.pedidos.model.EstadoPedido;

import java.time.LocalDateTime;

// Un pedido activo visto desde Generar calendario (Programar entregas)
public record EntregaCalendarioDTO(
        String pedidoId,
        String folio,
        String clienteNombre,
        String producto,
        int piezas,
        EstadoPedido estado,
        LocalDateTime fechaEntrega,
        // Fin del acabado. Después de esto ya no se llega a la entrega
        LocalDateTime fechaLimiteProduccion,
        // Cuándo tendría que empezar el diseño para cumplir
        LocalDateTime inicioNecesario,
        boolean entregaProgramada,
        String responsableEntrega,
        boolean tieneCronograma,
        RiesgoEntrega riesgo,
        String motivoRiesgo
) {
    public enum RiesgoEntrega {
        EN_TIEMPO,
        JUSTO,
        ATRASADO
    }
}

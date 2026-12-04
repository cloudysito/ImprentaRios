package imprenta.sistema.imprentabackend.calendarizacion.dtos;

import java.util.Map;

/**
 * Quién hace cada etapa del pedido.
 * empleadoId es el responsable por defecto, empleadosPorEtapa lo cambia para etapas concretas
 * (por ejemplo {"Diseño": "id-del-diseñador", "Entrega": "id-de-la-secretaria"}).
 */
public record GenerarCronogramaRequestDTO(
        String empleadoId,
        Map<String, String> empleadosPorEtapa
) {
}

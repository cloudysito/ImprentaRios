package imprenta.sistema.imprentabackend.calendarizacion.service;

import imprenta.sistema.imprentabackend.calendarizacion.dtos.EntregaCalendarioDTO;

import java.time.LocalDateTime;
import java.util.List;

// Caso de uso Generar calendario: fechas límite y salidas de los pedidos activos
public interface ICalendarioService {

    List<EntregaCalendarioDTO> listarEntregas();

    // Agenda la entrega de cada pedido activo que todavía no la tiene en el calendario
    List<EntregaCalendarioDTO> programarEntregas(String solicitanteId);

    // Cambia la fecha acordada y recorre las etapas que todavía no empiezan
    List<EntregaCalendarioDTO> reprogramarEntrega(String pedidoId, LocalDateTime nuevaFecha, String solicitanteId);
}

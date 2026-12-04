package imprenta.sistema.imprentabackend.pedidos.dtos;

import imprenta.sistema.imprentabackend.pedidos.model.EstadoPedido;
import imprenta.sistema.imprentabackend.pedidos.model.Producto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoResponseDTO(
        String id,
        String folio,
        LocalDateTime fechaRegistro,
        LocalDateTime fechaEntrega,
        EstadoPedido estado,
        String nombreProyecto,
        List<Producto> productos,
        String clienteId,
        String empleadoId,
        String personaSolicita,
        BigDecimal precioAcordado,
        List<String> archivosDisenioIds,
        // Material que no alcanzó. Si trae algo, el pedido quedó "Pendiente de material"
        List<FaltanteMaterialDTO> faltantesMaterial
) {
}

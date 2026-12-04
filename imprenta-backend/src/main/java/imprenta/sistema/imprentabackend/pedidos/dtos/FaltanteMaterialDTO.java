package imprenta.sistema.imprentabackend.pedidos.dtos;

// Material que no alcanza para un pedido
public record FaltanteMaterialDTO(
        String insumoId,
        String insumo,
        String unidad,
        int requerido,
        int disponible,
        int faltante
) {
}

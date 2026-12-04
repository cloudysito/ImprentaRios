package imprenta.sistema.imprentabackend.inventario.model;

// Se publica cuando aumenta la existencia de un insumo, para liberar pedidos que esperaban material
public record EntradaInventarioEvent(String insumoId, String empleadoId) {
}

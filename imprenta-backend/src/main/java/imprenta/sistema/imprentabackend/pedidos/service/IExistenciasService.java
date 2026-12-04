package imprenta.sistema.imprentabackend.pedidos.service;

import imprenta.sistema.imprentabackend.pedidos.dtos.FaltanteMaterialDTO;
import imprenta.sistema.imprentabackend.pedidos.model.MaterialApartado;
import imprenta.sistema.imprentabackend.pedidos.model.Producto;

import java.util.List;
import java.util.Map;

// Une los pedidos con el inventario
public interface IExistenciasService {

    // Unidades de cada insumo que necesitan los productos (insumoId -> cantidad)
    Map<String, Integer> requerimiento(List<Producto> productos);

    // Lo que no alcanza. "apartadoActual" es lo que el pedido ya tiene descontado y que se le devolvería
    List<FaltanteMaterialDTO> faltantes(Map<String, Integer> requerimiento, List<MaterialApartado> apartadoActual);

    // Descuenta todo o nada. Si algo no alcanza lanza INVENTARIO_INSUFICIENTE sin tocar el inventario
    List<MaterialApartado> apartar(Map<String, Integer> requerimiento, String folio, String empleadoId);

    // Regresa al inventario lo que se había apartado
    void devolver(List<MaterialApartado> apartado, String folio, String motivo, String empleadoId);
}

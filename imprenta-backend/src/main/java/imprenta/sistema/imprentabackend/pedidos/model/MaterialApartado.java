package imprenta.sistema.imprentabackend.pedidos.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Material que se descontó del inventario para un pedido. Se usa para devolverlo si el pedido se cancela
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MaterialApartado {
    private String insumoId;
    private int cantidad;
}

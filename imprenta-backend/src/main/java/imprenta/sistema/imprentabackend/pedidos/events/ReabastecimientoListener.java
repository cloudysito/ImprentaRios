package imprenta.sistema.imprentabackend.pedidos.events;

import imprenta.sistema.imprentabackend.inventario.model.EntradaInventarioEvent;
import imprenta.sistema.imprentabackend.pedidos.service.IPedidoService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

// Cuando llega material, los pedidos "Pendiente de material" que ya alcanzan pasan a Registrado
@Component
@RequiredArgsConstructor
public class ReabastecimientoListener {

    private final IPedidoService pedidoService;

    @EventListener
    public void alEntrarMaterial(EntradaInventarioEvent evento) {
        pedidoService.liberarPedidosPendientes(evento.empleadoId());
    }
}

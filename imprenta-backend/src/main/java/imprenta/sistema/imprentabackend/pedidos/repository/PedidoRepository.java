package imprenta.sistema.imprentabackend.pedidos.repository;

import imprenta.sistema.imprentabackend.pedidos.model.Pedido;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.Optional;
import imprenta.sistema.imprentabackend.pedidos.model.EstadoPedido;
import java.util.List;

public interface PedidoRepository extends MongoRepository<Pedido, String> {
    Optional<Pedido> findByFolio(String folio);

    boolean existsByClienteId(String clienteId);
    boolean existsByArchivoDisenioId(String archivoDeDisenioId);
    boolean existsByArchivosDisenioIdsContaining(String archivoDeDisenioId);
    boolean existsByProductosMaterialId(String materialId);
    boolean existsByProductosTipoProductoId(String tipoProductoId);
    boolean existsByEmpleadoId(String empleadoId);
    List<Pedido> findByEstadoOrderByFechaRegistroAsc(EstadoPedido estado);
}

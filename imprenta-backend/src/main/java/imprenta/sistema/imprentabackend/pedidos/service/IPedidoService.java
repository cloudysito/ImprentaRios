package imprenta.sistema.imprentabackend.pedidos.service;

import imprenta.sistema.imprentabackend.pedidos.dtos.PedidoDetalleDTO;
import imprenta.sistema.imprentabackend.pedidos.dtos.PedidoRequestDTO;
import imprenta.sistema.imprentabackend.pedidos.dtos.PedidoResponseDTO;
import imprenta.sistema.imprentabackend.pedidos.dtos.PedidoResumenDTO;
import imprenta.sistema.imprentabackend.pedidos.model.EstadoPedido;

import java.util.List;

public interface IPedidoService {

    PedidoResponseDTO capturarPedido(PedidoRequestDTO dto, String empleadoId);
    void eliminarPedido(String id);
    PedidoResponseDTO actualizarPedido(String id, PedidoRequestDTO dto, String empleadoId);
    PedidoResponseDTO buscarPedido(String id);

    // Pantalla "Gestionar pedidos"
    List<PedidoResumenDTO> listarPedidos();
    PedidoDetalleDTO obtenerDetalle(String id);
    PedidoDetalleDTO cambiarEstado(String id, EstadoPedido nuevoEstado, String empleadoId);
    void alGenerarCronograma(String id, String empleadoId);
    void iniciarProduccion(String id, String empleadoId);

    // Revisa los pedidos que esperaban material y aparta lo que ya alcance
    List<String> liberarPedidosPendientes(String empleadoId);

    // Generar calendario: mueve la fecha de entrega acordada
    PedidoDetalleDTO reprogramarEntrega(String id, java.time.LocalDateTime nuevaFecha, String empleadoId);

}

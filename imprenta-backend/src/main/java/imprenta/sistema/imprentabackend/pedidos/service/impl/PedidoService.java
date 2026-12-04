package imprenta.sistema.imprentabackend.pedidos.service.impl;

import imprenta.sistema.imprentabackend.calendarizacion.model.Actividad;
import imprenta.sistema.imprentabackend.calendarizacion.repository.ActividadRepository;
import imprenta.sistema.imprentabackend.exceptions.CodigoError;
import imprenta.sistema.imprentabackend.exceptions.NegocioException;
import imprenta.sistema.imprentabackend.pedidos.dtos.EventoBitacoraDTO;
import imprenta.sistema.imprentabackend.pedidos.dtos.FaltanteMaterialDTO;
import imprenta.sistema.imprentabackend.pedidos.dtos.PedidoDetalleDTO;
import imprenta.sistema.imprentabackend.pedidos.dtos.PedidoRequestDTO;
import imprenta.sistema.imprentabackend.pedidos.dtos.PedidoResponseDTO;
import imprenta.sistema.imprentabackend.pedidos.dtos.PedidoResumenDTO;
import imprenta.sistema.imprentabackend.pedidos.dtos.ProductoRequestDTO;
import imprenta.sistema.imprentabackend.pedidos.model.CambioEstadoPedido;
import imprenta.sistema.imprentabackend.inventario.service.IMaterialService;
import imprenta.sistema.imprentabackend.pedidos.mappers.PedidoMapper;
import imprenta.sistema.imprentabackend.pedidos.model.EstadoPedido;
import imprenta.sistema.imprentabackend.pedidos.model.MaterialApartado;
import imprenta.sistema.imprentabackend.pedidos.model.Pedido;
import imprenta.sistema.imprentabackend.pedidos.model.Producto;
import imprenta.sistema.imprentabackend.pedidos.repository.ArchivoDisenioRepository;
import imprenta.sistema.imprentabackend.pedidos.repository.ClienteRepository;
import imprenta.sistema.imprentabackend.pedidos.repository.PedidoRepository;
import imprenta.sistema.imprentabackend.pedidos.repository.TipoProductoRepository;
import imprenta.sistema.imprentabackend.pedidos.service.IPedidoService;
import imprenta.sistema.imprentabackend.pedidos.service.IFolioService;
import imprenta.sistema.imprentabackend.pedidos.service.IExistenciasService;
import imprenta.sistema.imprentabackend.usuarios.repository.EmpleadoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;


@Service
@RequiredArgsConstructor
public class PedidoService implements IPedidoService {
    private final PedidoRepository pedidoRepository;
    private final ClienteRepository clienteRepository;
    private final TipoProductoRepository tipoProductoRepository;
    private final IMaterialService materialService;
    private final ActividadRepository actividadRepository;
    private final ArchivoDisenioRepository archivoDisenioRepository;
    private final EmpleadoRepository empleadoRepository;
    private final IFolioService folioService;
    private final IExistenciasService existenciasService;

    @Override
    public PedidoResponseDTO capturarPedido(PedidoRequestDTO dto, String empleadoId) {
        validarReferencias(dto);

        Pedido pedido = PedidoMapper.toEntity(dto);
        pedido.setFolio(folioService.generarFolio());
        pedido.setFechaRegistro(LocalDateTime.now());
        pedido.setEstado(EstadoPedido.REGISTRADO);
        pedido.setEmpleadoId(empleadoId);
        pedido.setHistorialEstados(new ArrayList<>(List.of(
                nuevoEventoEstado(EstadoPedido.REGISTRADO, empleadoId, pedido.getFechaRegistro())
        )));

        // Existencias: si alcanza el material se descuenta, si no el pedido queda esperando material
        Map<String, Integer> requerido = existenciasService.requerimiento(pedido.getProductos());
        List<FaltanteMaterialDTO> faltantes = existenciasService.faltantes(requerido, List.of());
        if (faltantes.isEmpty()) {
            pedido.setMaterialApartado(existenciasService.apartar(requerido, pedido.getFolio(), empleadoId));
        } else {
            pedido.setMaterialApartado(List.of());
            cambiarEstadoYRegistrar(pedido, EstadoPedido.PENDIENTE_DE_MATERIAL, empleadoId);
        }
        return PedidoMapper.toResponse(pedidoRepository.save(pedido), faltantes);
    }

    private void validarReferencias(PedidoRequestDTO dto) {
        if (!clienteRepository.existsById(dto.clienteId())) {
            throw new NegocioException(CodigoError.CLIENTE_NO_ENCONTRADO);
        }
        for (ProductoRequestDTO p : dto.productos()) {
            if (!tipoProductoRepository.existsById(p.tipoProductoId())) {
                throw new NegocioException(CodigoError.TIPO_PRODUCTO_NO_ENCONTRADO);
            }
            materialService.buscarMaterialPorId(p.materialId());
        }
        List<String> archivosPorProducto = dto.productos().stream()
                .flatMap(producto -> producto.archivosDisenioIds() == null
                        ? java.util.stream.Stream.empty()
                        : producto.archivosDisenioIds().stream())
                .toList();
        if (archivosPorProducto.stream().distinct().count() != archivosPorProducto.size()) {
            throw new NegocioException(CodigoError.ARCHIVO_DE_DISENIO_REPETIDO);
        }
        validarArchivosDisenio(java.util.stream.Stream.concat(
                dto.archivosDisenioIds() == null ? java.util.stream.Stream.empty() : dto.archivosDisenioIds().stream(),
                archivosPorProducto.stream()
        ).distinct().toList());
    }

    private void validarArchivosDisenio(List<String> ids) {
        if (ids == null) {
            return;
        }
        for (String archivoId : ids) {
            if (archivoId != null && !archivoId.isBlank()
                    && !archivoDisenioRepository.existsById(archivoId)) {
                throw new NegocioException(CodigoError.ARCHIVO_DE_DISENIO_NO_ENCONTRADO);
            }
        }
    }

    @Override
    public void eliminarPedido(String id) {
        Pedido pedido = obtenerPedido(id);
        EstadoPedido estado = pedido.getEstado();
        boolean tieneHistorial = (estado != null && estado != EstadoPedido.REGISTRADO)
                || !actividadRepository.findByPedidoId(id).isEmpty();
        if (tieneHistorial) {
            throw new NegocioException(CodigoError.PEDIDO_CON_HISTORIAL_NO_SE_PUEDE_ELIMINAR);
        }
        existenciasService.devolver(pedido.getMaterialApartado(), pedido.getFolio(), "pedido eliminado", null);
        actividadRepository.deleteByPedidoId(id);
        pedidoRepository.delete(pedido);
    }

    @Override
    public PedidoResponseDTO actualizarPedido(String id, PedidoRequestDTO dto, String empleadoId) {
        Pedido pedido = obtenerPedido(id);
        EstadoPedido estado = pedido.getEstado();
        if (estado == EstadoPedido.TERMINADO || estado == EstadoPedido.ENTREGADO
                || estado == EstadoPedido.CANCELADO) {
            throw new NegocioException(CodigoError.PEDIDO_NO_EDITABLE);
        }
        validarReferencias(dto);
        List<MaterialApartado> apartadoAnterior = materialDe(pedido);
        PedidoMapper.actualizarEntidad(pedido, dto);
        List<FaltanteMaterialDTO> faltantes = ajustarMaterial(pedido, apartadoAnterior, empleadoId);
        // Si estaba esperando el diseño y ya tiene archivo, pasa a producción
        if (pedido.getEstado() == EstadoPedido.EN_DISENIO && tieneArchivoDisenio(pedido)) {
            cambiarEstadoYRegistrar(pedido, EstadoPedido.EN_PRODUCCION, empleadoId);
        }
        return PedidoMapper.toResponse(pedidoRepository.save(pedido), faltantes);
    }

    // Al editar un pedido el material se recalcula. Solo se mueve el inventario si cambió lo que se necesita
    private List<FaltanteMaterialDTO> ajustarMaterial(Pedido pedido, List<MaterialApartado> anterior, String empleadoId) {
        Map<String, Integer> requerido = existenciasService.requerimiento(pedido.getProductos());
        List<FaltanteMaterialDTO> faltantes = existenciasService.faltantes(requerido, anterior);

        if (faltantes.isEmpty()) {
            if (!requerido.equals(sumar(anterior))) {
                existenciasService.devolver(anterior, pedido.getFolio(), "cambio en el pedido", empleadoId);
                pedido.setMaterialApartado(existenciasService.apartar(requerido, pedido.getFolio(), empleadoId));
            }
            if (pedido.getEstado() == EstadoPedido.PENDIENTE_DE_MATERIAL) {
                cambiarEstadoYRegistrar(pedido, estadoAlSalirDePendiente(pedido), empleadoId);
            }
            return List.of();
        }

        // En producción ya se está imprimiendo, no se puede dejar sin material
        if (pedido.getEstado() == EstadoPedido.EN_PRODUCCION) {
            throw new NegocioException(CodigoError.INVENTARIO_INSUFICIENTE, describir(faltantes));
        }
        existenciasService.devolver(anterior, pedido.getFolio(), "cambio en el pedido", empleadoId);
        pedido.setMaterialApartado(List.of());
        cambiarEstadoYRegistrar(pedido, EstadoPedido.PENDIENTE_DE_MATERIAL, empleadoId);
        return faltantes;
    }

    // Un pedido que sale de "Pendiente de material" sigue donde se quedó: si ya tiene cronograma
    // pasa a diseño o producción, si no vuelve a Registrado
    private EstadoPedido estadoAlSalirDePendiente(Pedido pedido) {
        if (pedido.getId() == null || actividadRepository.findByPedidoId(pedido.getId()).isEmpty()) {
            return EstadoPedido.REGISTRADO;
        }
        return tieneArchivoDisenio(pedido) ? EstadoPedido.EN_PRODUCCION : EstadoPedido.EN_DISENIO;
    }

    // Antes de sacar un pedido de "Pendiente de material" se aparta lo que necesita
    private void asegurarMaterial(Pedido pedido, String empleadoId) {
        if (!materialDe(pedido).isEmpty()) {
            return;
        }
        Map<String, Integer> requerido = existenciasService.requerimiento(pedido.getProductos());
        List<FaltanteMaterialDTO> faltantes = existenciasService.faltantes(requerido, List.of());
        if (!faltantes.isEmpty()) {
            throw new NegocioException(CodigoError.INVENTARIO_INSUFICIENTE, describir(faltantes));
        }
        pedido.setMaterialApartado(existenciasService.apartar(requerido, pedido.getFolio(), empleadoId));
    }

    @Override
    public List<String> liberarPedidosPendientes(String empleadoId) {
        List<String> liberados = new ArrayList<>();
        // Los más antiguos primero, para respetar el orden en que llegaron
        for (Pedido pedido : pedidoRepository.findByEstadoOrderByFechaRegistroAsc(EstadoPedido.PENDIENTE_DE_MATERIAL)) {
            Map<String, Integer> requerido = existenciasService.requerimiento(pedido.getProductos());
            if (!existenciasService.faltantes(requerido, materialDe(pedido)).isEmpty()) {
                continue;
            }
            if (materialDe(pedido).isEmpty()) {
                pedido.setMaterialApartado(existenciasService.apartar(requerido, pedido.getFolio(), empleadoId));
            }
            cambiarEstadoYRegistrar(pedido, estadoAlSalirDePendiente(pedido), empleadoId);
            pedidoRepository.save(pedido);
            liberados.add(pedido.getFolio());
        }
        return liberados;
    }

    @Override
    public PedidoDetalleDTO reprogramarEntrega(String id, LocalDateTime nuevaFecha, String empleadoId) {
        Pedido pedido = obtenerPedido(id);
        if (pedido.getEstado() == EstadoPedido.ENTREGADO || pedido.getEstado() == EstadoPedido.CANCELADO) {
            throw new NegocioException(CodigoError.PEDIDO_CERRADO);
        }
        if (nuevaFecha == null || !nuevaFecha.isAfter(LocalDateTime.now())) {
            throw new NegocioException(CodigoError.FECHA_ENTREGA_INVALIDA);
        }
        pedido.setFechaEntrega(nuevaFecha);
        return aDetalle(pedidoRepository.save(pedido));
    }

    private List<MaterialApartado> materialDe(Pedido pedido) {
        return pedido.getMaterialApartado() == null ? List.of() : pedido.getMaterialApartado();
    }

    private Map<String, Integer> sumar(List<MaterialApartado> apartado) {
        Map<String, Integer> total = new HashMap<>();
        for (MaterialApartado m : apartado) {
            total.merge(m.getInsumoId(), m.getCantidad(), Integer::sum);
        }
        return total;
    }

    private String describir(List<FaltanteMaterialDTO> faltantes) {
        return "Falta material. " + String.join(", ", faltantes.stream()
                .map(f -> String.format("%s (faltan %d %s)", f.insumo(), f.faltante(),
                        Objects.requireNonNullElse(f.unidad(), "")).trim())
                .toList());
    }

    @Override
    public PedidoResponseDTO buscarPedido(String id) {
        return PedidoMapper.toResponse(obtenerPedido(id));
    }


    @Override
    public List<PedidoResumenDTO> listarPedidos() {
        Map<String, String> clientes = new HashMap<>();
        clienteRepository.findAll()
                .forEach(c -> clientes.put(c.getId(), Objects.requireNonNullElse(c.getNombre(), "")));

        Map<String, String> tipos = new HashMap<>();
        tipoProductoRepository.findAll()
                .forEach(t -> tipos.put(t.getId(), Objects.requireNonNullElse(t.getNombre(), "")));

        return pedidoRepository.findAll().stream()
                .map(p -> aResumen(p, clientes, tipos))
                .toList();
    }

    @Override
    public PedidoDetalleDTO obtenerDetalle(String id) {
        return aDetalle(obtenerPedido(id));
    }

    @Override
    public PedidoDetalleDTO cambiarEstado(String id, EstadoPedido nuevoEstado, String empleadoId) {
        Pedido pedido = obtenerPedido(id);

        if (nuevoEstado == EstadoPedido.ENTREGADO && pedido.getEstado() != EstadoPedido.TERMINADO) {
            throw new NegocioException(CodigoError.TRANSICION_ESTADO_INVALIDA);
        }
        if (nuevoEstado == EstadoPedido.CANCELADO && pedido.getEstado() == EstadoPedido.ENTREGADO) {
            throw new NegocioException(CodigoError.PEDIDO_ENTREGADO_NO_SE_PUEDE_CANCELAR);
        }
        if (!transicionPermitida(pedido.getEstado(), nuevoEstado)) {
            throw new NegocioException(CodigoError.TRANSICION_ESTADO_INVALIDA);
        }

        EstadoPedido anterior = pedido.getEstado();
        if (nuevoEstado == EstadoPedido.CANCELADO && anterior != EstadoPedido.CANCELADO) {
            // Si la producción no había empezado, el material regresa al inventario
            if (anterior != EstadoPedido.EN_PRODUCCION && anterior != EstadoPedido.TERMINADO) {
                existenciasService.devolver(materialDe(pedido), pedido.getFolio(), "pedido cancelado", empleadoId);
                pedido.setMaterialApartado(List.of());
            }
        } else if (anterior == EstadoPedido.PENDIENTE_DE_MATERIAL && nuevoEstado != anterior) {
            asegurarMaterial(pedido, empleadoId);
        }

        cambiarEstadoYRegistrar(pedido, nuevoEstado, empleadoId);
        return aDetalle(pedidoRepository.save(pedido));
    }

    @Override
    public void alGenerarCronograma(String id, String empleadoId) {
        Pedido pedido = obtenerPedido(id);
        if (pedido.getEstado() == EstadoPedido.REGISTRADO) {
            cambiarEstadoYRegistrar(
                    pedido,
                    tieneArchivoDisenio(pedido) ? EstadoPedido.EN_PRODUCCION : EstadoPedido.EN_DISENIO,
                    empleadoId
            );
            pedidoRepository.save(pedido);
        }
    }

    @Override
    public void iniciarProduccion(String id, String empleadoId) {
        Pedido pedido = obtenerPedido(id);
        EstadoPedido estado = pedido.getEstado();
        if (estado == EstadoPedido.REGISTRADO
                || estado == EstadoPedido.EN_DISENIO
                || estado == EstadoPedido.PENDIENTE_DE_MATERIAL) {
            if (estado == EstadoPedido.PENDIENTE_DE_MATERIAL) {
                asegurarMaterial(pedido, empleadoId);
            }
            cambiarEstadoYRegistrar(pedido, EstadoPedido.EN_PRODUCCION, empleadoId);
            pedidoRepository.save(pedido);
        }
    }

    private static final Set<EstadoPedido> ESTADOS_ABIERTOS = EnumSet.of(
            EstadoPedido.REGISTRADO,
            EstadoPedido.PENDIENTE_DE_MATERIAL,
            EstadoPedido.EN_DISENIO,
            EstadoPedido.EN_PRODUCCION
    );

    private boolean transicionPermitida(EstadoPedido actual, EstadoPedido nuevo) {
        if (actual == nuevo) {
            return true;
        }
        if (ESTADOS_ABIERTOS.contains(actual)) {
            return nuevo != EstadoPedido.ENTREGADO;
        }
        if (actual == EstadoPedido.TERMINADO) {
            return nuevo == EstadoPedido.ENTREGADO || nuevo == EstadoPedido.CANCELADO;
        }
        return false;
    }

    private void cambiarEstadoYRegistrar(Pedido pedido, EstadoPedido nuevoEstado, String empleadoId) {
        if (pedido.getEstado() == nuevoEstado) {
            return;
        }

        if (pedido.getHistorialEstados() == null) {
            pedido.setHistorialEstados(new ArrayList<>());
        }
        if (pedido.getHistorialEstados().isEmpty() && pedido.getFechaRegistro() != null) {
            pedido.getHistorialEstados().add(nuevoEventoEstado(
                    EstadoPedido.REGISTRADO, pedido.getEmpleadoId(), pedido.getFechaRegistro()
            ));
        }

        pedido.setEstado(nuevoEstado);
        pedido.getHistorialEstados().add(nuevoEventoEstado(
                nuevoEstado, empleadoId, LocalDateTime.now()
        ));
    }

    private CambioEstadoPedido nuevoEventoEstado(
            EstadoPedido estado,
            String empleadoId,
            LocalDateTime fecha
    ) {
        return new CambioEstadoPedido(estado, fecha, empleadoId, nombreEmpleado(empleadoId));
    }

    private String nombreEmpleado(String empleadoId) {
        if (empleadoId == null || empleadoId.isBlank()) {
            return "Sistema";
        }
        return empleadoRepository.findById(empleadoId)
                .map(empleado -> Objects.requireNonNullElse(empleado.getNombre(), empleadoId))
                .orElse(empleadoId);
    }

    private String descripcionEstado(EstadoPedido estado) {
        return switch (estado) {
            case REGISTRADO -> "Pedido registrado";
            case PENDIENTE_DE_MATERIAL -> "Estado cambiado a pendiente de material";
            case EN_DISENIO -> "Estado cambiado a en diseño";
            case EN_PRODUCCION -> "Estado cambiado a en producción";
            case TERMINADO -> "Estado cambiado a terminado";
            case ENTREGADO -> "Estado cambiado a entregado";
            case CANCELADO -> "Estado cambiado a cancelado";
        };
    }

    private boolean tieneArchivoDisenio(Pedido pedido) {
        return !PedidoMapper.archivosDe(pedido).isEmpty();
    }

    private PedidoResumenDTO aResumen(Pedido p, Map<String, String> clientes, Map<String, String> tipos) {
        List<Producto> productos = productosDe(p);

        String cliente = clientes.getOrDefault(p.getClienteId(), "Cliente no encontrado");

        String producto = productos.isEmpty() ? "" : tipos.getOrDefault(productos.get(0).getTipoProductoId(), "");
        if (productos.size() > 1) {
            producto += " y " + (productos.size() - 1) + " más";
        }

        int piezas = productos.stream().mapToInt(Producto::getCantidad).sum();

        return new PedidoResumenDTO(p.getId(), p.getFolio(), cliente, producto,
                piezas, p.getFechaEntrega(), p.getEstado());
    }

    private PedidoDetalleDTO aDetalle(Pedido p) {
        List<Producto> productos = productosDe(p);

        Map<String, String> clientes = new HashMap<>();
        if (p.getClienteId() != null) {
            clienteRepository.findById(p.getClienteId())
                    .ifPresent(c -> clientes.put(c.getId(), Objects.requireNonNullElse(c.getNombre(), "")));
        }
        Map<String, String> tipos = new HashMap<>();
        List<String> tipoIds = productos.stream().map(Producto::getTipoProductoId).filter(Objects::nonNull).toList();
        tipoProductoRepository.findAllById(tipoIds)
                .forEach(t -> tipos.put(t.getId(), Objects.requireNonNullElse(t.getNombre(), "")));

        PedidoResumenDTO r = aResumen(p, clientes, tipos);

        // Avance real que reporta el taller. Si no hay reportes, se usa el estado del pedido
        boolean terminado = p.getEstado() == EstadoPedido.TERMINADO || p.getEstado() == EstadoPedido.ENTREGADO;
        int piezasTerminadas = terminado ? r.piezas() : actividadRepository.findByPedidoId(p.getId()).stream()
                .map(Actividad::getPiezasTerminadas)
                .filter(Objects::nonNull)
                .max(Integer::compare)
                .orElse(0);

        List<EventoBitacoraDTO> bitacora = p.getHistorialEstados() == null || p.getHistorialEstados().isEmpty()
                ? (p.getFechaRegistro() == null
                        ? List.of()
                        : List.of(new EventoBitacoraDTO(
                                p.getFechaRegistro(),
                                "Pedido registrado",
                                nombreEmpleado(p.getEmpleadoId())
                        )))
                : p.getHistorialEstados().stream()
                        .map(evento -> new EventoBitacoraDTO(
                                evento.getFecha(),
                                descripcionEstado(evento.getEstado()),
                                evento.getEmpleadoNombre()
                        ))
                        .toList();

        List<String> idsArchivos = PedidoMapper.archivosDe(p);
        String versionDisenio = null;
        if (idsArchivos.size() == 1) {
            versionDisenio = archivoDisenioRepository.findById(idsArchivos.get(0))
                    .map(a -> "v" + Objects.requireNonNullElse(a.getVersion(), 1))
                    .orElse(null);
        } else if (idsArchivos.size() > 1) {
            versionDisenio = idsArchivos.size() + " archivos";
        }

        List<String> asignados = actividadRepository.findByPedidoId(p.getId()).stream()
                .map(Actividad::getEmpleadoId)
                .filter(Objects::nonNull)
                .distinct()
                .map(eid -> empleadoRepository.findById(eid).map(e -> e.getNombre()).orElse(null))
                .filter(Objects::nonNull)
                .toList();
        String asignadoA = asignados.isEmpty() ? null : String.join(", ", asignados);

        return new PedidoDetalleDTO(r.id(), r.folio(), r.clienteNombre(), r.producto(), r.piezas(),
                r.fechaEntrega(), r.estado(), piezasTerminadas, versionDisenio, asignadoA, bitacora);    }

    private List<Producto> productosDe(Pedido p) {
        return p.getProductos() != null ? p.getProductos() : List.of();
    }

    private Pedido obtenerPedido(String id) {
        return pedidoRepository.findById(id)
                .orElseThrow(() -> new NegocioException(CodigoError.PEDIDO_NO_ENCONTRADO));
    }
}

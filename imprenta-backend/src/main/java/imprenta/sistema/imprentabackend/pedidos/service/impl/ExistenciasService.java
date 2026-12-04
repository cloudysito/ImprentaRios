package imprenta.sistema.imprentabackend.pedidos.service.impl;

import imprenta.sistema.imprentabackend.exceptions.CodigoError;
import imprenta.sistema.imprentabackend.exceptions.NegocioException;
import imprenta.sistema.imprentabackend.inventario.model.Insumo;
import imprenta.sistema.imprentabackend.inventario.model.Material;
import imprenta.sistema.imprentabackend.inventario.model.MovimientoInventario;
import imprenta.sistema.imprentabackend.inventario.model.TipoMovimiento;
import imprenta.sistema.imprentabackend.inventario.repository.InsumoRepository;
import imprenta.sistema.imprentabackend.inventario.repository.MaterialRepository;
import imprenta.sistema.imprentabackend.inventario.repository.MovimientoInventarioRepository;
import imprenta.sistema.imprentabackend.pedidos.dtos.FaltanteMaterialDTO;
import imprenta.sistema.imprentabackend.pedidos.model.MaterialApartado;
import imprenta.sistema.imprentabackend.pedidos.model.Producto;
import imprenta.sistema.imprentabackend.pedidos.service.IExistenciasService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Regla de consumo: cada pieza del pedido usa una unidad del insumo ligado a su material
 * (por ejemplo 500 volantes en couché = 500 hojas de couché).
 */
@Service
@RequiredArgsConstructor
public class ExistenciasService implements IExistenciasService {

    private final MaterialRepository materialRepository;
    private final InsumoRepository insumoRepository;
    private final MovimientoInventarioRepository movimientoRepository;

    @Override
    public Map<String, Integer> requerimiento(List<Producto> productos) {
        Map<String, Integer> total = new LinkedHashMap<>();
        if (productos == null) {
            return total;
        }
        for (Producto producto : productos) {
            if (producto.getMaterialId() == null || producto.getCantidad() <= 0) {
                continue;
            }
            String insumoId = materialRepository.findById(producto.getMaterialId())
                    .map(Material::getInsumoId)
                    .orElseThrow(() -> new NegocioException(CodigoError.MATERIAL_NO_ENCONTRADO));
            if (insumoId != null) {
                total.merge(insumoId, producto.getCantidad(), Integer::sum);
            }
        }
        return total;
    }

    @Override
    public List<FaltanteMaterialDTO> faltantes(Map<String, Integer> requerimiento,
                                               List<MaterialApartado> apartadoActual) {
        Map<String, Integer> yaApartado = sumar(apartadoActual);
        List<FaltanteMaterialDTO> faltantes = new ArrayList<>();
        for (Map.Entry<String, Integer> req : requerimiento.entrySet()) {
            Insumo insumo = obtenerInsumo(req.getKey());
            int disponible = insumo.getCantidadDisponible() + yaApartado.getOrDefault(req.getKey(), 0);
            if (req.getValue() > disponible) {
                faltantes.add(new FaltanteMaterialDTO(
                        insumo.getId(),
                        insumo.getNombre(),
                        insumo.getUnidad(),
                        req.getValue(),
                        disponible,
                        req.getValue() - disponible));
            }
        }
        return faltantes;
    }

    @Override
    public List<MaterialApartado> apartar(Map<String, Integer> requerimiento, String folio, String empleadoId) {
        // Primero se revisa todo, para no dejar el inventario a medias
        Map<String, Insumo> insumos = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> req : requerimiento.entrySet()) {
            Insumo insumo = obtenerInsumo(req.getKey());
            if (req.getValue() > insumo.getCantidadDisponible()) {
                throw new NegocioException(CodigoError.INVENTARIO_INSUFICIENTE,
                        String.format("No alcanza %s. Se necesitan %d %s y hay %d",
                                insumo.getNombre(), req.getValue(),
                                Objects.requireNonNullElse(insumo.getUnidad(), ""),
                                insumo.getCantidadDisponible()));
            }
            insumos.put(req.getKey(), insumo);
        }

        List<MaterialApartado> apartado = new ArrayList<>();
        for (Map.Entry<String, Integer> req : requerimiento.entrySet()) {
            Insumo insumo = insumos.get(req.getKey());
            insumo.setCantidadDisponible(insumo.getCantidadDisponible() - req.getValue());
            insumoRepository.save(insumo);
            movimientoRepository.save(new MovimientoInventario(
                    null, insumo.getId(), TipoMovimiento.SALIDA, req.getValue(), LocalDate.now(),
                    "Material para el pedido " + folio, empleadoId, LocalDateTime.now()));
            apartado.add(new MaterialApartado(insumo.getId(), req.getValue()));
        }
        return apartado;
    }

    @Override
    public void devolver(List<MaterialApartado> apartado, String folio, String motivo, String empleadoId) {
        if (apartado == null) {
            return;
        }
        for (MaterialApartado m : apartado) {
            if (m.getCantidad() <= 0) {
                continue;
            }
            insumoRepository.findById(m.getInsumoId()).ifPresent(insumo -> {
                insumo.setCantidadDisponible(insumo.getCantidadDisponible() + m.getCantidad());
                insumoRepository.save(insumo);
                movimientoRepository.save(new MovimientoInventario(
                        null, insumo.getId(), TipoMovimiento.ENTRADA, m.getCantidad(), LocalDate.now(),
                        "Devolución del pedido " + folio + " (" + motivo + ")", empleadoId, LocalDateTime.now()));
            });
        }
    }

    private Map<String, Integer> sumar(List<MaterialApartado> apartado) {
        if (apartado == null) {
            return Map.of();
        }
        return apartado.stream().collect(Collectors.toMap(
                MaterialApartado::getInsumoId, MaterialApartado::getCantidad, Integer::sum));
    }

    private Insumo obtenerInsumo(String insumoId) {
        return insumoRepository.findById(insumoId)
                .orElseThrow(() -> new NegocioException(CodigoError.INSUMO_NO_ENCONTRADO));
    }
}

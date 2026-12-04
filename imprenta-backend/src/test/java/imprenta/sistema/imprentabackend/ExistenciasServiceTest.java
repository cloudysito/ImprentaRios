package imprenta.sistema.imprentabackend;

import imprenta.sistema.imprentabackend.exceptions.CodigoError;
import imprenta.sistema.imprentabackend.exceptions.NegocioException;
import imprenta.sistema.imprentabackend.inventario.model.Insumo;
import imprenta.sistema.imprentabackend.inventario.model.Material;
import imprenta.sistema.imprentabackend.inventario.model.MovimientoInventario;
import imprenta.sistema.imprentabackend.inventario.model.TipoMovimiento;
import imprenta.sistema.imprentabackend.inventario.repository.InsumoRepository;
import imprenta.sistema.imprentabackend.inventario.repository.MaterialRepository;
import imprenta.sistema.imprentabackend.inventario.repository.MovimientoInventarioRepository;
import imprenta.sistema.imprentabackend.pedidos.model.MaterialApartado;
import imprenta.sistema.imprentabackend.pedidos.model.Producto;
import imprenta.sistema.imprentabackend.pedidos.service.impl.ExistenciasService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExistenciasServiceTest {

    @Mock private MaterialRepository materialRepository;
    @Mock private InsumoRepository insumoRepository;
    @Mock private MovimientoInventarioRepository movimientoRepository;
    @InjectMocks private ExistenciasService existencias;

    private Insumo insumo(String id, int disponible) {
        Insumo i = new Insumo();
        i.setId(id);
        i.setNombre("Papel " + id);
        i.setUnidad("hojas");
        i.setCantidadDisponible(disponible);
        return i;
    }

    private Producto producto(String materialId, int cantidad) {
        Producto p = new Producto();
        p.setMaterialId(materialId);
        p.setCantidad(cantidad);
        return p;
    }

    @Test
    void requerimiento_SumaPiezasPorInsumo() {
        when(materialRepository.findById("couche")).thenReturn(Optional.of(new Material("couche", "Couché", 135, "ins-1")));
        when(materialRepository.findById("bond")).thenReturn(Optional.of(new Material("bond", "Bond", 90, "ins-2")));

        Map<String, Integer> req = existencias.requerimiento(List.of(
                producto("couche", 500), producto("bond", 100), producto("couche", 250)));

        assertEquals(Map.of("ins-1", 750, "ins-2", 100), req);
    }

    @Test
    void faltantes_CuentaLoQueElPedidoYaTieneApartado() {
        when(insumoRepository.findById("ins-1")).thenReturn(Optional.of(insumo("ins-1", 100)));

        // Necesita 300, hay 100 libres y el pedido ya tenía 200 apartados: alcanza
        assertTrue(existencias.faltantes(Map.of("ins-1", 300), List.of(new MaterialApartado("ins-1", 200))).isEmpty());

        var faltantes = existencias.faltantes(Map.of("ins-1", 350), List.of(new MaterialApartado("ins-1", 200)));
        assertEquals(1, faltantes.size());
        assertEquals(50, faltantes.get(0).faltante());
    }

    @Test
    void apartar_DescuentaYRegistraSalida() {
        Insumo papel = insumo("ins-1", 1000);
        when(insumoRepository.findById("ins-1")).thenReturn(Optional.of(papel));

        var apartado = existencias.apartar(Map.of("ins-1", 400), "PED-2026-0001", "emp-1");

        assertEquals(600, papel.getCantidadDisponible());
        assertEquals(List.of(new MaterialApartado("ins-1", 400)), apartado);
        ArgumentCaptor<MovimientoInventario> mov = ArgumentCaptor.forClass(MovimientoInventario.class);
        verify(movimientoRepository).save(mov.capture());
        assertEquals(TipoMovimiento.SALIDA, mov.getValue().getTipo());
        assertTrue(mov.getValue().getMotivo().contains("PED-2026-0001"));
    }

    @Test
    void apartar_SiUnInsumoNoAlcanza_NoTocaNingunInventario() {
        when(insumoRepository.findById("ins-1")).thenReturn(Optional.of(insumo("ins-1", 1000)));
        when(insumoRepository.findById("ins-2")).thenReturn(Optional.of(insumo("ins-2", 10)));

        var java = new java.util.LinkedHashMap<String, Integer>();
        java.put("ins-1", 100);
        java.put("ins-2", 50);
        NegocioException e = assertThrows(NegocioException.class,
                () -> existencias.apartar(java, "PED-1", "emp-1"));

        assertEquals(CodigoError.INVENTARIO_INSUFICIENTE, e.getCodigo());
        verify(insumoRepository, never()).save(any());
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    void devolver_RegresaElMaterialConEntrada() {
        Insumo papel = insumo("ins-1", 100);
        when(insumoRepository.findById("ins-1")).thenReturn(Optional.of(papel));

        existencias.devolver(List.of(new MaterialApartado("ins-1", 40)), "PED-1", "pedido cancelado", "emp-1");

        assertEquals(140, papel.getCantidadDisponible());
        ArgumentCaptor<MovimientoInventario> mov = ArgumentCaptor.forClass(MovimientoInventario.class);
        verify(movimientoRepository).save(mov.capture());
        assertEquals(TipoMovimiento.ENTRADA, mov.getValue().getTipo());
    }
}

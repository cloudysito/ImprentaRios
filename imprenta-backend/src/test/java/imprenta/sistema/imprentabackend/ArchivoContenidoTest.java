package imprenta.sistema.imprentabackend;

import imprenta.sistema.imprentabackend.exceptions.CodigoError;
import imprenta.sistema.imprentabackend.exceptions.NegocioException;
import imprenta.sistema.imprentabackend.pedidos.model.ArchivoDisenio;
import imprenta.sistema.imprentabackend.pedidos.repository.ArchivoDisenioRepository;
import imprenta.sistema.imprentabackend.pedidos.repository.PedidoRepository;
import imprenta.sistema.imprentabackend.pedidos.service.IAlmacenArchivos;
import imprenta.sistema.imprentabackend.pedidos.service.impl.ArchivoDisenioService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ArchivoContenidoTest {

    @Mock private ArchivoDisenioRepository archivoDisenioRepository;
    @Mock private PedidoRepository pedidoRepository;
    @Mock private IAlmacenArchivos almacenArchivos;
    @InjectMocks private ArchivoDisenioService service;

    private ArchivoDisenio registro() {
        ArchivoDisenio a = new ArchivoDisenio();
        a.setId("arch-1");
        a.setNombreArchivo("tarjetas.pdf");
        return a;
    }

    @Test
    void subir_GuardaElArchivoYReemplazaElAnterior() {
        ArchivoDisenio archivo = registro();
        archivo.setContenidoId("viejo");
        when(archivoDisenioRepository.findById("arch-1")).thenReturn(Optional.of(archivo));
        when(almacenArchivos.guardar(any(), eq("tarjetas_v2.pdf"), eq("application/pdf"))).thenReturn("nuevo");
        when(archivoDisenioRepository.save(archivo)).thenReturn(archivo);

        var respuesta = service.subirContenido("arch-1", "tarjetas_v2.pdf", "application/pdf", 2048,
                new ByteArrayInputStream(new byte[]{1, 2, 3}));

        assertTrue(respuesta.tieneArchivo());
        assertEquals("tarjetas_v2.pdf", respuesta.nombreArchivo());
        assertEquals(2048L, respuesta.tamanoBytes());
        verify(almacenArchivos).eliminar("viejo");
    }

    @Test
    void subir_FormatoNoPermitido_NoGuardaNada() {
        when(archivoDisenioRepository.findById("arch-1")).thenReturn(Optional.of(registro()));

        NegocioException e = assertThrows(NegocioException.class, () -> service.subirContenido(
                "arch-1", "foto.png", "image/png", 100, new ByteArrayInputStream(new byte[]{1})));

        assertEquals(CodigoError.ARCHIVO_FORMATO_NO_PERMITIDO, e.getCodigo());
        verifyNoInteractions(almacenArchivos);
    }

    @Test
    void descargar_SinArchivoCargado_Avisa() {
        when(archivoDisenioRepository.findById("arch-1")).thenReturn(Optional.of(registro()));
        when(almacenArchivos.leer(null)).thenReturn(Optional.empty());

        NegocioException e = assertThrows(NegocioException.class, () -> service.descargarContenido("arch-1"));
        assertEquals(CodigoError.ARCHIVO_SIN_CONTENIDO, e.getCodigo());
    }

    @Test
    void eliminarRegistro_BorraTambienElArchivo() {
        ArchivoDisenio archivo = registro();
        archivo.setContenidoId("cont-1");
        when(archivoDisenioRepository.findById("arch-1")).thenReturn(Optional.of(archivo));

        service.eliminarArchivoDisenio("arch-1");

        verify(archivoDisenioRepository).delete(archivo);
        verify(almacenArchivos).eliminar("cont-1");
    }
}

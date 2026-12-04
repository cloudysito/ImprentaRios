package imprenta.sistema.imprentabackend.pedidos.controller;

import imprenta.sistema.imprentabackend.exceptions.CodigoError;
import imprenta.sistema.imprentabackend.exceptions.NegocioException;
import imprenta.sistema.imprentabackend.pedidos.service.IAlmacenArchivos;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import imprenta.sistema.imprentabackend.pedidos.dtos.ArchivoDisenioRequestDTO;
import imprenta.sistema.imprentabackend.pedidos.dtos.ArchivoDisenioResponseDTO;
import imprenta.sistema.imprentabackend.pedidos.service.IArchivoDisenioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/archivo_disenio")
@RequiredArgsConstructor
public class ArchivoDisenioController {
    private final IArchivoDisenioService archivoDisenioService;

    @GetMapping
    public ResponseEntity<List<ArchivoDisenioResponseDTO>> listar() {
        return ResponseEntity.ok(archivoDisenioService.listarArchivosDisenio());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ArchivoDisenioResponseDTO> buscar(@PathVariable String id) {
        return ResponseEntity.ok(archivoDisenioService.buscarArchivoDisenio(id));
    }

    @PostMapping
    public ResponseEntity<ArchivoDisenioResponseDTO> registrar(
            @Valid @RequestBody ArchivoDisenioRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(archivoDisenioService.registrarArchivoDisenio(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ArchivoDisenioResponseDTO> actualizar(
            @PathVariable String id,
            @Valid @RequestBody ArchivoDisenioRequestDTO dto) {
        return ResponseEntity.ok(archivoDisenioService.actualizarArchivoDisenio(id, dto));
    }

    // Sube el archivo real (PDF, JPG o CorelDRAW). Si ya había uno, lo reemplaza
    @PostMapping(value = "/{id}/contenido", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ArchivoDisenioResponseDTO> subirContenido(
            @PathVariable String id,
            @RequestParam("archivo") MultipartFile archivo) throws IOException {
        if (archivo == null || archivo.isEmpty()) {
            throw new NegocioException(CodigoError.ARCHIVO_VACIO);
        }
        try (InputStream datos = archivo.getInputStream()) {
            return ResponseEntity.ok(archivoDisenioService.subirContenido(
                    id, archivo.getOriginalFilename(), archivo.getContentType(), archivo.getSize(), datos));
        }
    }

    @GetMapping("/{id}/contenido")
    public ResponseEntity<InputStreamResource> descargarContenido(@PathVariable String id) {
        IAlmacenArchivos.Contenido contenido = archivoDisenioService.descargarContenido(id);
        MediaType tipo = contenido.tipoContenido() == null
                ? MediaType.APPLICATION_OCTET_STREAM
                : MediaType.parseMediaType(contenido.tipoContenido());
        return ResponseEntity.ok()
                .contentType(tipo)
                .contentLength(contenido.tamano())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(contenido.nombre(), StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .body(new InputStreamResource(contenido.datos()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable String id) {
        archivoDisenioService.eliminarArchivoDisenio(id);
        return ResponseEntity.noContent().build();
    }
}

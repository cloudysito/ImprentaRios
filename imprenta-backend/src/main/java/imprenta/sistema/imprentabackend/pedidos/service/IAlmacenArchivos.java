package imprenta.sistema.imprentabackend.pedidos.service;

import java.io.InputStream;
import java.util.Optional;

// Dónde se guarda el contenido de los archivos de diseño (MongoDB GridFS)
public interface IAlmacenArchivos {

    String guardar(InputStream contenido, String nombre, String tipoContenido);

    Optional<Contenido> leer(String archivoId);

    void eliminar(String archivoId);

    record Contenido(String nombre, String tipoContenido, long tamano, InputStream datos) {}
}

package imprenta.sistema.imprentabackend.pedidos.service.impl;

import com.mongodb.client.gridfs.model.GridFSFile;
import imprenta.sistema.imprentabackend.exceptions.CodigoError;
import imprenta.sistema.imprentabackend.exceptions.NegocioException;
import imprenta.sistema.imprentabackend.pedidos.service.IAlmacenArchivos;
import lombok.RequiredArgsConstructor;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.gridfs.GridFsResource;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

// Guarda los archivos dentro de la misma base de MongoDB, así funcionan igual en local y en Railway
@Service
@RequiredArgsConstructor
public class AlmacenArchivosGridFs implements IAlmacenArchivos {

    private final GridFsTemplate gridFs;

    @Override
    public String guardar(InputStream contenido, String nombre, String tipoContenido) {
        ObjectId id = gridFs.store(contenido, nombre, tipoContenido);
        return id.toHexString();
    }

    @Override
    public Optional<Contenido> leer(String archivoId) {
        if (archivoId == null || !ObjectId.isValid(archivoId)) {
            return Optional.empty();
        }
        GridFSFile archivo = gridFs.findOne(porId(archivoId));
        if (archivo == null) {
            return Optional.empty();
        }
        GridFsResource recurso = gridFs.getResource(archivo);
        try {
            return Optional.of(new Contenido(
                    archivo.getFilename(),
                    recurso.getContentType(),
                    archivo.getLength(),
                    recurso.getInputStream()));
        } catch (IOException e) {
            throw new NegocioException(CodigoError.ARCHIVO_SIN_CONTENIDO);
        }
    }

    @Override
    public void eliminar(String archivoId) {
        if (archivoId != null && ObjectId.isValid(archivoId)) {
            gridFs.delete(porId(archivoId));
        }
    }

    private Query porId(String archivoId) {
        return Query.query(Criteria.where("_id").is(new ObjectId(archivoId)));
    }
}

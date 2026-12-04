package imprenta.sistema.imprentabackend.pedidos.dtos;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ArchivoDisenioResponseDTO(
        String id,
        String nombreArchivo,
        LocalDate fechaRecepcion,
        LocalDate fechaEntrega,
        Integer resolucion,
        String modoColor,
        Integer sangrado,
        String medidaArchivo,
        Integer caras,
        String prensa,
        Integer version,
        String grupoId,
        // true cuando ya se subió el archivo y se puede descargar
        boolean tieneArchivo,
        Long tamanoBytes,
        LocalDateTime fechaCarga
) {
}

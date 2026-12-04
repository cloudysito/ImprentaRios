package imprenta.sistema.imprentabackend.exceptions;

import lombok.Getter;

@Getter
public class NegocioException extends RuntimeException{
    private final CodigoError codigo;

    public NegocioException(CodigoError codigo) {
        super(codigo.getMensaje());
        this.codigo = codigo;
    }

    // Para errores que necesitan decir exactamente qué pasó (qué empleado está ocupado, qué material falta...)
    public NegocioException(CodigoError codigo, String detalle) {
        super(detalle == null || detalle.isBlank() ? codigo.getMensaje() : detalle);
        this.codigo = codigo;
    }
}

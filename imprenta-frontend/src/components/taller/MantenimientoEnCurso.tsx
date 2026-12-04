import { useState } from "react";
import type { Asignacion } from "../../types/taller";
import { formatFechaHora } from "../../utils/formato";
import { mensajeDeError } from "../../utils/errores";

interface MantenimientoEnCursoProps {
  asignacion: Asignacion;
  onTerminar: () => Promise<unknown>;
}

// Un mantenimiento no lleva piezas ni merma, solo se marca como hecho
const MantenimientoEnCurso = ({ asignacion: a, onTerminar }: MantenimientoEnCursoProps) => {
  const [enviando, setEnviando] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const terminar = async () => {
    setEnviando(true);
    setError(null);
    try {
      await onTerminar();
    } catch (err) {
      setError(mensajeDeError(err, "No se pudo marcar como terminado"));
    } finally {
      setEnviando(false);
    }
  };

  return (
    <section className="ui-card taller-curso">
      <div className="taller-curso__encabezado">
        <span className="ui-eyebrow">{a.terminada ? "Mantenimiento terminado" : "Mantenimiento asignado"}</span>
      </div>
      <h2 className="taller-curso__titulo">{a.maquinaNombre ?? "Máquina"}</h2>
      <p className="taller-curso__detalle">{a.producto}</p>
      <p className="taller-curso__detalle">
        {formatFechaHora(a.fechaHoraInicio)} a {formatFechaHora(a.fechaHoraFin)}
      </p>

      {error && <p className="ui-error" role="alert">{error}</p>}

      {!a.terminada && (
        <div className="ui-modal__acciones">
          <button type="button" className="ui-btn ui-btn--verde" disabled={enviando} onClick={() => void terminar()}>
            {enviando ? "Guardando…" : "Marcar como terminado"}
          </button>
        </div>
      )}
    </section>
  );
};
export default MantenimientoEnCurso;

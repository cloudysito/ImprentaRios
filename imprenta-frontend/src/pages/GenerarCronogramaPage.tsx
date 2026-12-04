import { useState } from "react";
import { Wrench } from "lucide-react";
import AsignarMantenimientoModal from "../components/cronograma/AsignarMantenimientoModal";
import type { AsignacionCronograma } from "../types/cronograma";
import "../styles/UI.css";
import CronogramaToolbar from "../components/cronograma/CronogramaToolbar";
import CronogramaTabla from "../components/cronograma/CronogramaTabla";
import DetalleCronograma from "../components/cronograma/DetalleCronograma";
import { useCronograma } from "../hooks/useCronograma";
import { useDetalleCronograma } from "../hooks/useDetalleCronograma";
import "../styles/GestionarPedidos.css";

const GenerarCronogramaPage = () => {
  const lista = useCronograma();
  const folio = useDetalleCronograma(lista.seleccionadoId);

  const [mantenimientoAbierto, setMantenimientoAbierto] = useState(false);

  const handleGenerar = async (asignacion: AsignacionCronograma) => {
    const actualizado = await folio.generar(asignacion);
    if (actualizado)
      lista.actualizarEstado(actualizado.id, actualizado.estadoCronograma);
    return actualizado;
  };

  const handleEliminar = async () => {
    const actualizado = await folio.eliminar();
    if (actualizado)
      lista.actualizarEstado(actualizado.id, actualizado.estadoCronograma);
    return actualizado;
  };

  return (
    <div className="gestionar-pedidos">
      <section className="gestionar-pedidos__lista">
        <CronogramaToolbar
          busqueda={lista.busqueda}
          onBusquedaChange={lista.setBusqueda}
          filtro={lista.filtro}
          onFiltroChange={lista.setFiltro}
          conteos={lista.conteos}
          accion={
            <button
              type="button"
              className="ui-btn ui-btn--contorno"
              onClick={() => setMantenimientoAbierto(true)}
            >
              <Wrench size={16} /> Asignar mantenimiento
            </button>
          }
        />
        <CronogramaTabla
          items={lista.itemsVisibles}
          seleccionadoId={lista.seleccionadoId}
          onSeleccionar={lista.seleccionar}
          cargando={lista.cargando}
          error={lista.error}
        />
      </section>

      <DetalleCronograma
        detalle={folio.detalle}
        cargando={folio.cargando}
        guardando={folio.guardando}
        error={folio.error}
        onReintentar={folio.reintentar}
        onGenerar={handleGenerar}
        onEliminar={handleEliminar}
      />

      {mantenimientoAbierto && (
        <AsignarMantenimientoModal onCerrar={() => setMantenimientoAbierto(false)} />
      )}
    </div>
  );
};
export default GenerarCronogramaPage;

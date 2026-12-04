import { useState } from "react";
import { CalendarCheck } from "lucide-react";
import Modal from "../ui/Modal";
import EstatusBadges from "../pedidos/EstatusBadges";
import { RIESGO_LABEL, type EntregaCalendario } from "../../types/calendario";
import { formatFechaCorta, formatFechaHora } from "../../utils/formato";
import { hoyISO } from "../../utils/fechas";
import { mensajeDeError } from "../../utils/errores";
import "../../styles/UI.css";

interface PanelEntregasProps {
    entregas: EntregaCalendario[];
    resumen: { sinProgramar: number; atrasados: number; justos: number };
    cargando: boolean;
    guardando: boolean;
    error: string | null;
    aviso: string | null;
    onProgramar: () => Promise<void>;
    onReprogramar: (pedidoId: string, fechaEntrega: string) => Promise<void>;
}

// Generar calendario: fechas límite de los pedidos activos y programación de sus salidas
const PanelEntregas = ({
    entregas,
    resumen,
    cargando,
    guardando,
    error,
    aviso,
    onProgramar,
    onReprogramar,
}: PanelEntregasProps) => {
    const [editando, setEditando] = useState<EntregaCalendario | null>(null);

    return (
        <div className="cal-sidebar-card panel-entregas">
            <h3>Entregas de pedidos activos</h3>

            <div className="panel-entregas__resumen">
                <div>
                    <strong>{resumen.sinProgramar}</strong>
                    <span>sin programar</span>
                </div>
                <div className={resumen.atrasados > 0 ? "is-alerta" : ""}>
                    <strong>{resumen.atrasados}</strong>
                    <span>atrasados</span>
                </div>
                <div className={resumen.justos > 0 ? "is-aviso" : ""}>
                    <strong>{resumen.justos}</strong>
                    <span>justos de tiempo</span>
                </div>
            </div>

            <button
                type="button"
                className="ui-btn ui-btn--primario panel-entregas__programar"
                onClick={() => void onProgramar()}
                disabled={guardando || cargando || resumen.sinProgramar === 0}
            >
                <CalendarCheck size={16} />
                {guardando ? "Programando…" : "Programar entregas"}
            </button>

            {error && <p className="ui-error" role="alert">{error}</p>}
            {aviso && <p className="panel-entregas__aviso" role="status">{aviso}</p>}

            {cargando ? (
                <p className="cal-sidebar-card__texto">Cargando entregas…</p>
            ) : entregas.length === 0 ? (
                <p className="cal-sidebar-card__texto">No hay pedidos activos.</p>
            ) : (
                <ul className="panel-entregas__lista">
                    {entregas.map((e) => (
                        <li key={e.pedidoId} className={`riesgo--${e.riesgo.toLowerCase()}`}>
                            <div className="panel-entregas__fila">
                                <strong>{e.folio}</strong>
                                <span className={`panel-entregas__riesgo riesgo-badge--${e.riesgo.toLowerCase()}`}>
                                    {RIESGO_LABEL[e.riesgo]}
                                </span>
                            </div>
                            <span className="panel-entregas__detalle">{e.clienteNombre} · {e.producto}</span>
                            <EstatusBadges estado={e.estado} />
                            <dl>
                                <div>
                                    <dt>Entrega</dt>
                                    <dd>{formatFechaHora(e.fechaEntrega)}</dd>
                                </div>
                                <div>
                                    <dt>Límite de producción</dt>
                                    <dd>{formatFechaCorta(e.fechaLimiteProduccion)}</dd>
                                </div>
                                <div>
                                    <dt>Entrega en calendario</dt>
                                    <dd>{e.entregaProgramada ? e.responsableEntrega ?? "Sí" : "Sin programar"}</dd>
                                </div>
                            </dl>
                            {e.motivoRiesgo && <p className="panel-entregas__motivo">{e.motivoRiesgo}</p>}
                            <button
                                type="button"
                                className="ui-btn ui-btn--contorno panel-entregas__reprogramar"
                                onClick={() => setEditando(e)}
                            >
                                Reprogramar entrega
                            </button>
                        </li>
                    ))}
                </ul>
            )}

            {editando && (
                <ReprogramarModal
                    entrega={editando}
                    onCerrar={() => setEditando(null)}
                    onGuardar={async (fecha) => {
                        await onReprogramar(editando.pedidoId, fecha);
                        setEditando(null);
                    }}
                />
            )}
        </div>
    );
};

const ReprogramarModal = ({
    entrega,
    onCerrar,
    onGuardar,
}: {
    entrega: EntregaCalendario;
    onCerrar: () => void;
    onGuardar: (fechaEntrega: string) => Promise<void>;
}) => {
    const [hoy] = useState(hoyISO);
    const [fecha, setFecha] = useState(entrega.fechaEntrega.slice(0, 10));
    const [horaEntrega, setHoraEntrega] = useState(entrega.fechaEntrega.slice(11, 16) || "12:00");
    const [guardando, setGuardando] = useState(false);
    const [error, setError] = useState<string | null>(null);

    const guardar = async () => {
        if (!fecha || !horaEntrega) return setError("Elige fecha y hora");
        if (new Date(`${fecha}T${horaEntrega}:00`) <= new Date()) return setError("La nueva fecha debe ser futura");
        setGuardando(true);
        setError(null);
        try {
            await onGuardar(`${fecha}T${horaEntrega}:00`);
        } catch (err) {
            setError(mensajeDeError(err, "No se pudo reprogramar la entrega"));
            setGuardando(false);
        }
    };

    return (
        <Modal titulo={`Reprogramar entrega del ${entrega.folio}`} onCerrar={onCerrar}>
            <form
                className="ui-grid"
                noValidate
                onSubmit={(e) => {
                    e.preventDefault();
                    void guardar();
                }}
            >
                <p className="cal-sidebar-card__texto">
                    Las etapas que todavía no empiezan se recorren a la nueva fecha. Las que ya tienen avance se quedan
                    como están.
                </p>
                <div className="ui-grid ui-grid--2">
                    <label className="ui-campo">
                        <span>Nueva fecha de entrega</span>
                        <input type="date" className="ui-input" min={hoy} value={fecha} onChange={(e) => setFecha(e.target.value)} />
                    </label>
                    <label className="ui-campo">
                        <span>Hora</span>
                        <input type="time" className="ui-input" value={horaEntrega} onChange={(e) => setHoraEntrega(e.target.value)} />
                    </label>
                </div>
                {error && <p className="ui-error" role="alert">{error}</p>}
                <div className="ui-modal__acciones">
                    <button type="button" className="ui-btn ui-btn--contorno" onClick={onCerrar}>
                        Cancelar
                    </button>
                    <button type="submit" className="ui-btn ui-btn--primario" disabled={guardando}>
                        {guardando ? "Guardando…" : "Guardar fecha"}
                    </button>
                </div>
            </form>
        </Modal>
    );
};

export default PanelEntregas;

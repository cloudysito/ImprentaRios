import { useEffect, useState } from "react";
import Modal from "../ui/Modal";
import { listarEmpleados } from "../../services/empleadoService";
import { mantenimientoService } from "../../services/mantenimientoService";
import { cronogramaService } from "../../services/cronogramaService";
import { rolLabels, type Empleado } from "../../services/authService";
import type { MaquinaResumen } from "../../types/mantenimiento";
import type { Actividad } from "../../types/cronograma";
import { aFecha, hoyISO } from "../../utils/fechas";
import { formatFechaHora } from "../../utils/formato";
import { mensajeDeError } from "../../utils/errores";
import "../../styles/UI.css";
import "../../styles/GenerarCronograma.css";

interface AsignarMantenimientoModalProps {
    onCerrar: () => void;
}

/**
 * Generar cronograma: el dueño le asigna a un empleado el mantenimiento de una máquina
 * en un bloque de tiempo. El backend revisa que el empleado no tenga otro trabajo a esa hora.
 */
const AsignarMantenimientoModal = ({ onCerrar }: AsignarMantenimientoModalProps) => {
    const [hoy] = useState(hoyISO);
    const [ahora] = useState(() => Date.now());
    const [maquinas, setMaquinas] = useState<MaquinaResumen[]>([]);
    const [empleados, setEmpleados] = useState<Empleado[]>([]);
    const [asignados, setAsignados] = useState<Actividad[]>([]);
    const [cargando, setCargando] = useState(true);

    const [maquinaId, setMaquinaId] = useState("");
    const [empleadoId, setEmpleadoId] = useState("");
    const [fecha, setFecha] = useState(hoy);
    const [inicio, setInicio] = useState("08:00");
    const [fin, setFin] = useState("11:00");
    const [descripcion, setDescripcion] = useState("");

    const [guardando, setGuardando] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [aviso, setAviso] = useState<string | null>(null);

    useEffect(() => {
        let vigente = true;
        Promise.all([mantenimientoService.listar(), listarEmpleados(), cronogramaService.listarMantenimientos()])
            .then(([m, e, a]) => {
                if (!vigente) return;
                setMaquinas(Array.isArray(m) ? m : []);
                setEmpleados(e.filter((x) => x.activo !== false));
                setAsignados(a);
            })
            .catch((err) => {
                if (vigente) setError(mensajeDeError(err, "No se pudieron cargar las máquinas y empleados"));
            })
            .finally(() => {
                if (vigente) setCargando(false);
            });
        return () => {
            vigente = false;
        };
    }, []);

    const nombreMaquina = (id?: string | null) => maquinas.find((m) => m.id === id)?.nombre ?? "Máquina";
    const nombreEmpleado = (a: Actividad) =>
        a.empleadoNombre ?? empleados.find((e) => e.id === a.empleadoId)?.nombre ?? "Sin asignar";

    const proximos = asignados
        .filter((a) => aFecha(a.fechaHoraFin).getTime() >= ahora)
        .sort((a, b) => aFecha(a.fechaHoraInicio).getTime() - aFecha(b.fechaHoraInicio).getTime());

    const guardar = async () => {
        setAviso(null);
        if (!maquinaId) return setError("Elige la máquina");
        if (!empleadoId) return setError("Elige al empleado que hará el servicio");
        if (!fecha || fecha < hoy) return setError("El mantenimiento debe ser para hoy o una fecha futura");
        if (!inicio || !fin || fin <= inicio) return setError("La hora de fin debe ser después de la de inicio");
        if (new Date(`${fecha}T${fin}:00`) < new Date()) return setError("Ese horario ya pasó");

        setGuardando(true);
        setError(null);
        try {
            const creada = await cronogramaService.asignarMantenimiento({
                maquinaId,
                empleadoId,
                fechaHoraInicio: `${fecha}T${inicio}:00`,
                fechaHoraFin: `${fecha}T${fin}:00`,
                descripcion: descripcion.trim() || null,
            });
            setAsignados((prev) => [...prev, creada]);
            setAviso(`Se asignó ${creada.nombreActividad.toLowerCase()} a ${creada.empleadoNombre ?? "el empleado"}`);
            setDescripcion("");
        } catch (err) {
            setError(mensajeDeError(err, "No se pudo asignar el mantenimiento"));
        } finally {
            setGuardando(false);
        }
    };

    const quitar = async (actividad: Actividad) => {
        setError(null);
        setAviso(null);
        try {
            await cronogramaService.quitarActividad(actividad.id);
            setAsignados((prev) => prev.filter((a) => a.id !== actividad.id));
        } catch (err) {
            setError(mensajeDeError(err, "No se pudo quitar el mantenimiento"));
        }
    };

    return (
        <Modal titulo="Asignar mantenimiento" onCerrar={onCerrar}>
            {cargando ? (
                <p className="detalle-folio__cliente">Cargando…</p>
            ) : (
                <form
                    className="ui-grid"
                    noValidate
                    onSubmit={(e) => {
                        e.preventDefault();
                        void guardar();
                    }}
                >
                    <div className="ui-grid ui-grid--2">
                        <label className="ui-campo">
                            <span>Máquina</span>
                            <select className="ui-input" value={maquinaId} onChange={(e) => setMaquinaId(e.target.value)}>
                                <option value="">Selecciona una máquina</option>
                                {maquinas.map((m) => (
                                    <option key={m.id} value={m.id}>{m.nombre}</option>
                                ))}
                            </select>
                        </label>
                        <label className="ui-campo">
                            <span>Empleado</span>
                            <select className="ui-input" value={empleadoId} onChange={(e) => setEmpleadoId(e.target.value)}>
                                <option value="">Selecciona un empleado</option>
                                {empleados.map((e) => (
                                    <option key={e.id} value={e.id}>{e.nombre} · {rolLabels[e.rol]}</option>
                                ))}
                            </select>
                        </label>
                    </div>

                    <div className="ui-grid ui-grid--3">
                        <label className="ui-campo">
                            <span>Fecha</span>
                            <input type="date" className="ui-input" min={hoy} value={fecha} onChange={(e) => setFecha(e.target.value)} />
                        </label>
                        <label className="ui-campo">
                            <span>Desde</span>
                            <input type="time" className="ui-input" value={inicio} onChange={(e) => setInicio(e.target.value)} />
                        </label>
                        <label className="ui-campo">
                            <span>Hasta</span>
                            <input type="time" className="ui-input" value={fin} onChange={(e) => setFin(e.target.value)} />
                        </label>
                    </div>

                    <label className="ui-campo">
                        <span>Qué se va a hacer (opcional)</span>
                        <input
                            className="ui-input"
                            maxLength={500}
                            placeholder="Ej. limpieza de rodillos y cambio de mantilla"
                            value={descripcion}
                            onChange={(e) => setDescripcion(e.target.value)}
                        />
                    </label>

                    {error && <p className="ui-error" role="alert">{error}</p>}
                    {aviso && <p className="cronograma-aviso" role="status">{aviso}</p>}

                    <div className="ui-modal__acciones">
                        <button type="button" className="ui-btn ui-btn--contorno" onClick={onCerrar}>
                            Cerrar
                        </button>
                        <button type="submit" className="ui-btn ui-btn--primario" disabled={guardando}>
                            {guardando ? "Guardando…" : "Asignar"}
                        </button>
                    </div>

                    <div className="mantenimientos-asignados">
                        <span className="detalle-folio__eyebrow">Próximos mantenimientos asignados</span>
                        {proximos.length === 0 ? (
                            <p className="detalle-folio__cliente">Todavía no hay mantenimientos asignados.</p>
                        ) : (
                            <ul>
                                {proximos.map((a) => (
                                    <li key={a.id}>
                                        <div>
                                            <strong>{nombreMaquina(a.maquinaId)}</strong>
                                            <span>
                                                {formatFechaHora(a.fechaHoraInicio)} a {formatFechaHora(a.fechaHoraFin)} · {nombreEmpleado(a)}
                                            </span>
                                        </div>
                                        {!a.conAvance && (
                                            <button type="button" className="ui-btn ui-btn--contorno" onClick={() => void quitar(a)}>
                                                Quitar
                                            </button>
                                        )}
                                    </li>
                                ))}
                            </ul>
                        )}
                    </div>
                </form>
            )}
        </Modal>
    );
};
export default AsignarMantenimientoModal;

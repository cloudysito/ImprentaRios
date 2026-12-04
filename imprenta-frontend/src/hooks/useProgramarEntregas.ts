import { useEffect, useMemo, useState } from "react";
import { calendarioService } from "../services/calendarioService";
import type { EntregaCalendario } from "../types/calendario";
import { mensajeDeError } from "../utils/errores";

// onCambio se llama cuando se crean o mueven actividades, para recargar el calendario
export function useProgramarEntregas(onCambio: () => void) {
    const [entregas, setEntregas] = useState<EntregaCalendario[]>([]);
    const [cargando, setCargando] = useState(true);
    const [guardando, setGuardando] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [aviso, setAviso] = useState<string | null>(null);

    useEffect(() => {
        let vigente = true;
        calendarioService
            .entregas()
            .then((data) => {
                if (vigente) setEntregas(data);
            })
            .catch((err) => {
                if (vigente) setError(mensajeDeError(err, "No se pudieron cargar las entregas"));
            })
            .finally(() => {
                if (vigente) setCargando(false);
            });
        return () => {
            vigente = false;
        };
    }, []);

    const resumen = useMemo(
        () => ({
            sinProgramar: entregas.filter((e) => !e.entregaProgramada).length,
            atrasados: entregas.filter((e) => e.riesgo === "ATRASADO").length,
            justos: entregas.filter((e) => e.riesgo === "JUSTO").length,
        }),
        [entregas],
    );

    const programar = async () => {
        setGuardando(true);
        setError(null);
        setAviso(null);
        const antes = resumen.sinProgramar;
        try {
            const data = await calendarioService.programar();
            setEntregas(data);
            const nuevas = antes - data.filter((e) => !e.entregaProgramada).length;
            setAviso(nuevas > 0
                ? `Se programaron ${nuevas} ${nuevas === 1 ? "entrega" : "entregas"} en el calendario`
                : "Todas las entregas ya estaban en el calendario");
            onCambio();
        } catch (err) {
            setError(mensajeDeError(err, "No se pudieron programar las entregas"));
        } finally {
            setGuardando(false);
        }
    };

    // Lanza el error para que el modal lo muestre
    const reprogramar = async (pedidoId: string, fechaEntrega: string) => {
        setAviso(null);
        const data = await calendarioService.reprogramar(pedidoId, fechaEntrega);
        setEntregas(data);
        setAviso("Fecha de entrega actualizada. Las etapas que no habían empezado se recorrieron");
        onCambio();
    };

    return { entregas, resumen, cargando, guardando, error, aviso, programar, reprogramar };
}

import { api } from "./api";
import { pedidosService } from "./pedidosService";
import type { PedidoDetalle, PedidoResumen } from "../types/pedido";
import type {
    Actividad,
    AsignacionCronograma,
    CronogramaDetalle,
    CronogramaResumen,
    MantenimientoRequest,
} from "../types/cronograma";

const listarActividades = async (pedidoId?: string) => {
    const { data } = await api.get<Actividad[]>("/actividad", {
        params: pedidoId ? { pedidoId } : undefined,
    });
    return data;
};

const armarDetalle = (pedido: PedidoDetalle, actividades: Actividad[]): CronogramaDetalle => ({
    ...pedido,
    actividades,
    estadoCronograma: actividades.length > 0 ? "GENERADO" : "SIN_GENERAR",
});

export const cronogramaService = {
    // Pedidos y saber cuáles ya tienen actividades
    listar: async (): Promise<CronogramaResumen[]> => {
        const [pedidos, actividades]: [PedidoResumen[], Actividad[]] = await Promise.all([
            pedidosService.listar(),
            listarActividades(),
        ]);
        const conCronograma = new Set(actividades.map((a) => a.pedidoId).filter(Boolean));
        return pedidos.map((p) => ({
            ...p,
            estadoCronograma: conCronograma.has(p.id) ? "GENERADO" : "SIN_GENERAR",
        }));
    },

    obtener: async (id: string): Promise<CronogramaDetalle> => {
        const [pedido, actividades]: [PedidoDetalle, Actividad[]] = await Promise.all([
            pedidosService.obtener(id),
            listarActividades(id),
        ]);
        return armarDetalle(pedido, actividades);
    },

    // Crea una actividad por etapa. Si ya había cronograma, el backend conserva las etapas con avance
    generar: async (id: string, asignacion: AsignacionCronograma): Promise<CronogramaDetalle> => {
        const idEmpleado = asignacion.empleadoId.trim();
        if (!idEmpleado) throw new Error("Falta el empleado");
        const empleadosPorEtapa = Object.fromEntries(
            Object.entries(asignacion.empleadosPorEtapa).filter(([, empleado]) => Boolean(empleado)),
        );
        const { data: creadas } = await api.post<Actividad[]>(`/actividad/cronograma/${id}`, {
            empleadoId: idEmpleado,
            empleadosPorEtapa,
        });
        const pedido = await pedidosService.obtener(id);
        return armarDetalle(pedido, creadas);
    },

    // Mantenimientos asignados a empleados (no pertenecen a ningún pedido)
    listarMantenimientos: async (): Promise<Actividad[]> => {
        const actividades = await listarActividades();
        return actividades.filter((a) => !a.pedidoId && a.maquinaId);
    },

    asignarMantenimiento: async (dto: MantenimientoRequest): Promise<Actividad> => {
        const { data } = await api.post<Actividad>("/actividad/mantenimiento", dto);
        return data;
    },

    quitarActividad: async (actividadId: string): Promise<void> => {
        await api.delete(`/actividad/${actividadId}`);
    },

    // Borra todas las actividades del pedido
    eliminar: async (id: string): Promise<CronogramaDetalle> => {
        await api.delete(`/actividad/cronograma/${id}`);
        const pedido = await pedidosService.obtener(id);
        return armarDetalle(pedido, []);
    },
};
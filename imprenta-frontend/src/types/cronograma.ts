import type { PedidoDetalle, PedidoResumen } from "./pedido";

export type EstadoCronograma = "SIN_GENERAR" | "GENERADO";
export type FiltroCronograma = "TODOS" | EstadoCronograma;

export const ESTADO_CRONOGRAMA_LABEL: Record<EstadoCronograma, string> = {
    SIN_GENERAR: "Sin generar",
    GENERADO: "Generado",
};

// Lo que devuelve GET /api/actividad
export interface Actividad {
    id: string;
    nombreActividad: string;
    descripcion: string | null;
    fechaHoraInicio: string; // "2026-09-22T08:00:00"
    fechaHoraFin: string;
    pedidoId: string | null;
    empleadoId: string;
    empleadoNombre?: string | null;
    // Solo en mantenimientos
    maquinaId?: string | null;
    // Ya tiene piezas reportadas o se terminó. Al regenerar el cronograma se conserva
    conAvance?: boolean;
}

// Lo que se manda en POST /api/actividad
export type ActividadRequest = Omit<Actividad, "id" | "empleadoNombre" | "maquinaId" | "conAvance">;

// Etapas que arma el backend, en orden
export const ETAPAS_CRONOGRAMA = ["Diseño", "Impresión", "Acabado", "Entrega"] as const;
export type EtapaCronograma = (typeof ETAPAS_CRONOGRAMA)[number];

// Responsable general y, si se quiere, uno distinto por etapa
export interface AsignacionCronograma {
    empleadoId: string;
    empleadosPorEtapa: Partial<Record<EtapaCronograma, string>>;
}

// POST /api/actividad/mantenimiento
export interface MantenimientoRequest {
    maquinaId: string;
    empleadoId: string;
    fechaHoraInicio: string;
    fechaHoraFin: string;
    descripcion: string | null;
}

// Un pedido mas el estado de su cronograma
export interface CronogramaResumen extends PedidoResumen {
    estadoCronograma: EstadoCronograma;
}

export interface CronogramaDetalle extends PedidoDetalle {
    estadoCronograma: EstadoCronograma;
    actividades: Actividad[];
}
import type { EstadoPedido } from "./pedido";

export type RiesgoEntrega = "EN_TIEMPO" | "JUSTO" | "ATRASADO";

export const RIESGO_LABEL: Record<RiesgoEntrega, string> = {
    EN_TIEMPO: "A tiempo",
    JUSTO: "Justo",
    ATRASADO: "Atrasado",
};

// GET /api/calendario/entregas
export interface EntregaCalendario {
    pedidoId: string;
    folio: string;
    clienteNombre: string;
    producto: string;
    piezas: number;
    estado: EstadoPedido;
    fechaEntrega: string;
    // Fin del acabado, después de esto ya no se llega a la entrega
    fechaLimiteProduccion: string;
    // Cuándo debería empezar el diseño para cumplir
    inicioNecesario: string;
    entregaProgramada: boolean;
    responsableEntrega: string | null;
    tieneCronograma: boolean;
    riesgo: RiesgoEntrega;
    motivoRiesgo: string | null;
}

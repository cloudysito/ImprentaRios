import { api } from "./api";
import type { EntregaCalendario } from "../types/calendario";

// Generar calendario (pantalla "Programar entregas"), solo el dueño
export const calendarioService = {
    entregas: async () => {
        const { data } = await api.get<EntregaCalendario[]>("/calendario/entregas");
        return Array.isArray(data) ? data : [];
    },

    // Agenda la entrega de los pedidos activos que todavía no la tienen
    programar: async () => {
        const { data } = await api.post<EntregaCalendario[]>("/calendario/entregas/programar");
        return Array.isArray(data) ? data : [];
    },

    // Cambia la fecha acordada y recorre las etapas que todavía no empiezan
    reprogramar: async (pedidoId: string, fechaEntrega: string) => {
        const { data } = await api.put<EntregaCalendario[]>(`/calendario/entregas/${pedidoId}`, { fechaEntrega });
        return Array.isArray(data) ? data : [];
    },
};

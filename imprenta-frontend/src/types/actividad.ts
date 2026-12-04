export interface ActividadResponse {
    id: string;
    nombreActividad: string;
    descripcion: string;
    fechaHoraInicio: string;
    fechaHoraFin: string;
    pedidoId: string | null;
    empleadoId: string;
    empleadoNombre: string | null;
    // Solo en mantenimientos asignados desde Generar cronograma
    maquinaId?: string | null;
    conAvance?: boolean;
}
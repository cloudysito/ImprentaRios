export interface EtapaCalculada {
    nombre: string;
    fechaHoraInicio: string;
    fechaHoraFin: string;
}

const ETAPAS_BASE = [
    { nombre: "Diseño", dias: 2 },
    { nombre: "Impresión", dias: 3 },
    { nombre: "Acabado", dias: 2 },
    { nombre: "Entrega", dias: 1 },
];

const HORA_INICIO = "08:00:00";
const HORA_FIN = "17:00:00";

const dos = (n: number) => String(n).padStart(2, "0");

// Convertir fecha local a medianoche "2026-09-22T00:00:00"
const aFecha = (iso: string) => new Date(`${iso.slice(0, 10)}T00:00:00`);

// Formato que entiende LocalDateTime en Java: "2026-09-22T08:00:00"
const aISO = (f: Date, hora: string) =>
    `${f.getFullYear()}-${dos(f.getMonth() + 1)}-${dos(f.getDate())}T${hora}`;

const sumarDias = (f: Date, dias: number) => {
    const r = new Date(f);
    r.setDate(r.getDate() + dias);
    return r;
};

// El día anterior que no sea domingo (la imprenta trabaja de lunes a sábado)
const diaHabilAnterior = (f: Date) => {
    let dia = sumarDias(f, -1);
    while (dia.getDay() === 0) dia = sumarDias(dia, -1);
    return dia;
};

// Se planea hacia atrás: la entrega es el día acordado y las demás etapas
// cuentan solo días hábiles, igual que el backend
export function calcularEtapas(fechaEntrega: string): EtapaCalculada[] {
    const entrega = aFecha(fechaEntrega);
    const etapas: EtapaCalculada[] = [];
    let fin = entrega;

    for (let i = ETAPAS_BASE.length - 1; i >= 0; i--) {
        const { nombre, dias } = ETAPAS_BASE[i];
        if (i < ETAPAS_BASE.length - 1) fin = diaHabilAnterior(fin);
        let inicio = fin;
        for (let d = 1; d < dias; d++) inicio = diaHabilAnterior(inicio);
        etapas.unshift({
            nombre,
            fechaHoraInicio: aISO(inicio, HORA_INICIO),
            fechaHoraFin: aISO(fin, HORA_FIN),
        });
        fin = inicio;
    }
    return etapas;
}
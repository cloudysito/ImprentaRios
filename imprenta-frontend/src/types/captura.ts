export interface TipoProducto {
    id: string;
    nombre: string;
    descripcion?: string;
}

export interface Material {
    id: string;
    nombre: string;
    gramaje: number;
    insumoId: string;
}

export const TINTAS = ["CMYK", "PANTONE", "UNA_TINTA"] as const;
export const ACABADOS = [
    "NINGUNO", "BARNIZ", "LAMINADO", "SUAJADO", "DOBLEZ", "ENGRAPADO", "ENCUADERNADO",
] as const;
export const PRIORIDADES = ["BAJA", "MEDIA", "ALTA"] as const;

export interface ProductoForm {
    tipoProductoId: string;
    cantidad: string;
    materialId: string;
    medidas: string;
    tinta: string;
    tipoAcabado: string;
    prioridad: string;
    observaciones: string;
    archivosDisenioIds?: string[];
}

export const productoVacio = (): ProductoForm => ({
    tipoProductoId: "",
    cantidad: "",
    materialId: "",
    medidas: "",
    tinta: "CMYK",
    tipoAcabado: "NINGUNO",
    prioridad: "MEDIA",
    observaciones: "",
});

export interface ClienteRequest {
    nombre: string;
    telefono: string;
    correo: string;
}

export interface Cliente extends ClienteRequest {
    id: string;
}

export interface PedidoRequest {
    nombreProyecto: string;
    fechaEntrega: string;
    clienteId: string;
    productos: (Omit<ProductoForm, "cantidad"> & { cantidad: number })[];
    personaSolicita?: string | null;
    precioAcordado?: number | null;
    archivosDisenioIds?: string[];
}

// Material que no alcanzó al registrar o editar un pedido
export interface FaltanteMaterial {
    insumoId: string;
    insumo: string;
    unidad: string | null;
    requerido: number;
    disponible: number;
    faltante: number;
}

export interface PedidoCreado {
    id: string;
    folio: string;
    estado?: string;
    // Si trae algo, el pedido quedó "Pendiente de material"
    faltantesMaterial?: FaltanteMaterial[];
}

export interface ArchivoDisenio {
    id: string;
    nombreArchivo: string;
    version: number | null;
}

export interface ClienteCompleto extends ClienteRequest {
    id: string;
}

export interface PedidoCompleto {
    id: string;
    folio: string;
    estado: string;
    nombreProyecto: string;
    fechaEntrega: string;
    clienteId: string;
    personaSolicita: string | null;
    precioAcordado: number | null;
    archivosDisenioIds: string[];
    productos: (Omit<ProductoForm, "cantidad" | "observaciones"> & {
        cantidad: number;
        observaciones: string | null;
        archivosDisenioIds?: string[];
    })[];
}
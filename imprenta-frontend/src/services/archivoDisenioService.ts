import { api } from "./api";
import type {
  ArchivoDisenio,
  ArchivoDisenioRequest,
} from "../types/archivoDisenio";

export const archivoDisenioService = {
  listar: async () => {
    const { data } = await api.get<ArchivoDisenio[]>("/archivo_disenio");
    return Array.isArray(data) ? data : [];
  },

  obtener: async (id: string) => {
    const { data } = await api.get<ArchivoDisenio>(`/archivo_disenio/${id}`);
    return data;
  },

  crear: async (archivo: ArchivoDisenioRequest) => {
    const { data } = await api.post<ArchivoDisenio>(
      "/archivo_disenio",
      archivo,
    );
    return data;
  },

  actualizar: async (id: string, archivo: ArchivoDisenioRequest) => {
    const { data } = await api.put<ArchivoDisenio>(
      `/archivo_disenio/${id}`,
      archivo,
    );
    return data;
  },

  eliminar: async (id: string) => {
    await api.delete(`/archivo_disenio/${id}`);
  },

  // Sube el archivo real. Sin límite de tiempo porque puede pesar varios MB
  subirContenido: async (id: string, archivo: File) => {
    const datos = new FormData();
    datos.append("archivo", archivo);
    const { data } = await api.post<ArchivoDisenio>(`/archivo_disenio/${id}/contenido`, datos, {
      timeout: 0,
      headers: { "Content-Type": "multipart/form-data" },
    });
    return data;
  },

  // Descarga el archivo con el token de la sesión y lo guarda en el equipo
  descargarContenido: async (id: string, nombre: string) => {
    const { data } = await api.get<Blob>(`/archivo_disenio/${id}/contenido`, {
      responseType: "blob",
      timeout: 0,
    });
    const url = URL.createObjectURL(data);
    const enlace = document.createElement("a");
    enlace.href = url;
    enlace.download = nombre;
    document.body.appendChild(enlace);
    enlace.click();
    enlace.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  },
};

// Se mantiene para la pantalla de registro, que solo crea la primera versión.
export const registrarArchivoDisenio = archivoDisenioService.crear;

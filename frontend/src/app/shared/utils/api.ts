/** Mensaje de error de la API para mostrarlo tal cual (el backend ya lo escribe para las personas). */
export function mensajeError(err: unknown, porDefecto: string): string {
  const e = err as { status?: number; error?: { message?: string; detail?: string; details?: string[] } };
  const detalles = e?.error?.details?.filter(Boolean) ?? [];
  if (detalles.length) return detalles.join(' ');
  if (e?.status === 0) return 'No hay conexión con el servidor. Revisa tu conexión e inténtalo de nuevo.';
  return e?.error?.message ?? e?.error?.detail ?? porDefecto;
}

/** Fecha de hoy (hora local) como yyyy-MM-dd, para los campos de fecha. */
export function hoyIso(desplazamientoDias = 0): string {
  const ahora = new Date();
  ahora.setDate(ahora.getDate() + desplazamientoDias);
  const local = new Date(ahora.getTime() - ahora.getTimezoneOffset() * 60000);
  return local.toISOString().slice(0, 10);
}

/** Descarga un archivo recibido como blob con su nombre. */
export function descargarArchivo(contenido: Blob, nombre: string): void {
  const url = URL.createObjectURL(contenido);
  const enlace = document.createElement('a');
  enlace.href = url;
  enlace.download = nombre;
  enlace.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

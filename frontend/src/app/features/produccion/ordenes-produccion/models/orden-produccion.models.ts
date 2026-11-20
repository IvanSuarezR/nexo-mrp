export type EstadoOrdenProduccion = 'PLANIFICADA' | 'LIBERADA' | 'EN_PROCESO' | 'CERRADA' | 'ANULADA';

export interface OrdenProduccion {
  id: number;
  codigo: string;
  articuloId: number;
  articuloCodigo: string;
  articuloDescripcion: string;
  unidad: string | null;
  cantidadPlanificada: number;
  cantidadProducida: number;
  cantidadPendiente: number;
  estado: EstadoOrdenProduccion;
  fechaInicio: string;
  fechaEntrega: string;
  almacenComponentesId: number | null;
  almacenComponentes: string;
  almacenDestinoId: number;
  almacenDestino: string;
  ordenPlanificadaId: number | null;
  observaciones: string | null;
  motivoAnulacion: string | null;
  creadoPor: string | null;
  liberadoPor: string | null;
  fechaLiberacion: string | null;
  cerradoPor: string | null;
  fechaCierre: string | null;
  creadoEn: string;
  atrasada: boolean;
}

export interface ConsumoProduccion {
  articuloId: number;
  codigo: string;
  descripcion: string;
  unidad: string | null;
  cantidadProducida: number;
  cantidadEstandar: number;
  cantidadTeorica: number;
  cantidadReal: number;
  mermaTeorica: number;
  mermaReal: number;
  fecha: string;
  registradoPor: string | null;
}

export interface DetalleOrdenProduccion {
  orden: OrdenProduccion;
  consumos: ConsumoProduccion[];
}

export interface ComponenteDisponibilidad {
  articuloId: number;
  codigo: string;
  descripcion: string;
  unidad: string | null;
  requerido: number;
  disponible: number;
  faltante: number;
}

export interface Disponibilidad {
  ordenId: number;
  codigo: string;
  cantidad: number;
  almacen: string;
  completa: boolean;
  componentes: ComponenteDisponibilidad[];
  mensaje: string;
}

export interface CandidataMrp {
  ordenPlanificadaId: number;
  corridaId: number;
  articuloId: number;
  articuloCodigo: string;
  articuloDescripcion: string;
  cantidad: number;
  fechaLiberacion: string;
  fechaRequerida: string;
  semana: number;
  estado: string;
  tieneEstructura: boolean;
}

export interface ConversionResultado {
  creadas: OrdenProduccion[];
  omitidas: string[];
}

export interface OpcionesProduccion {
  almacenes: { id: number; nombre: string }[];
  articulos: { id: number; codigo: string; descripcion: string; unidad: string | null }[];
}

export interface MermaComponente {
  articuloId: number;
  codigo: string;
  descripcion: string;
  unidad: string | null;
  ordenes: number;
  cantidadEstandar: number;
  cantidadTeorica: number;
  cantidadReal: number;
  mermaTeorica: number;
  mermaReal: number;
  desvio: number;
}

export interface ReporteMermas {
  desde: string;
  hasta: string;
  componentes: MermaComponente[];
}

export interface CrearOrdenProduccion {
  articuloId: number;
  cantidad: number;
  fechaInicio: string;
  fechaEntrega: string;
  almacenComponentesId: number | null;
  almacenDestinoId: number;
  observaciones?: string | null;
}

export interface CierreOrden {
  cantidadProducida: number;
  definitivo: boolean;
  consumos: { articuloId: number; cantidadReal: number }[];
  observaciones?: string | null;
}

export const ESTADO_OP: Record<EstadoOrdenProduccion, { label: string; clase: string }> = {
  PLANIFICADA: { label: 'Planificada', clase: 'bg-slate-100 text-slate-700 border-slate-200' },
  LIBERADA: { label: 'Liberada', clase: 'bg-blue-50 text-blue-700 border-blue-200' },
  EN_PROCESO: { label: 'En proceso', clase: 'bg-amber-50 text-amber-800 border-amber-200' },
  CERRADA: { label: 'Cerrada', clase: 'bg-emerald-50 text-emerald-700 border-emerald-200' },
  ANULADA: { label: 'Anulada', clase: 'bg-red-50 text-red-700 border-red-200' },
};

/** Fecha de hoy en Bolivia como yyyy-MM-dd, para los campos de fecha. */
export function hoyIso(): string {
  const ahora = new Date();
  const local = new Date(ahora.getTime() - ahora.getTimezoneOffset() * 60000);
  return local.toISOString().slice(0, 10);
}

/** El almacén de producto terminado si existe (por su nombre); si no, el primero. */
export function almacenDeTerminados(almacenes: { id: number; nombre: string }[]): number | null {
  const terminados = almacenes.find((a) => /termin/i.test(a.nombre));
  return terminados?.id ?? almacenes[0]?.id ?? null;
}

/** Mensaje de error de la API para mostrarlo tal cual. */
export function mensajeError(err: unknown, porDefecto: string): string {
  const e = err as { error?: { message?: string; detail?: string; details?: string[] } };
  const detalles = e?.error?.details?.filter(Boolean) ?? [];
  if (detalles.length) return detalles.join(' ');
  return e?.error?.message ?? e?.error?.detail ?? porDefecto;
}

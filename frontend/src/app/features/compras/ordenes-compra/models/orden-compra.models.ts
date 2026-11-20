export type EstadoOrdenCompra =
  | 'BORRADOR'
  | 'POR_APROBAR'
  | 'APROBADA'
  | 'RECHAZADA'
  | 'PARCIAL'
  | 'RECIBIDA'
  | 'CANCELADA';

export interface LineaOrdenCompra {
  id: number;
  articuloId: number;
  articuloCodigo: string;
  articuloDescripcion: string;
  unidad: string | null;
  cantidad: number;
  precioUnitario: number;
  importe: number;
  cantidadRecibida: number;
  cantidadPendiente: number;
  fechaRequerida: string | null;
  ordenPlanificadaId: number | null;
  /** El artículo se controla por lote: al recibirlo hay que indicar el lote. */
  controlaLote: boolean;
}

export interface OrdenCompra {
  id: number;
  codigo: string;
  proveedorId: number;
  proveedor: string;
  proveedorEmail: string | null;
  estado: EstadoOrdenCompra;
  fechaEmision: string;
  fechaEntrega: string;
  total: number;
  moneda: string;
  observaciones: string | null;
  motivo: string | null;
  creadoPor: string | null;
  enviadoPor: string | null;
  fechaEnvio: string | null;
  aprobadoPor: string | null;
  fechaAprobacion: string | null;
  atrasada: boolean;
  desdeMrp: boolean;
  lineas: LineaOrdenCompra[];
}

export interface RecepcionCompra {
  id: number;
  codigo: string;
  fecha: string;
  almacen: string;
  recibidoPor: string | null;
  observaciones: string | null;
  lineas: { articuloCodigo: string; articuloDescripcion: string; cantidad: number; lote: string | null; fechaVencimiento: string | null }[];
}

export interface DetalleOrdenCompra {
  orden: OrdenCompra;
  recepciones: RecepcionCompra[];
}

export interface OpcionesCompra {
  proveedores: { id: number; nombre: string }[];
  almacenes: { id: number; nombre: string }[];
  articulos: { id: number; codigo: string; descripcion: string; unidad: string | null }[];
  moneda: string;
}

export interface PrecioProveedor {
  articuloId: number;
  precioUnitario: number;
  tiempoEntregaDias: number;
  predeterminado: boolean;
}

export interface CandidataCompra {
  ordenPlanificadaId: number;
  articuloId: number;
  articuloCodigo: string;
  articuloDescripcion: string;
  unidad: string;
  cantidad: number;
  fechaLiberacion: string;
  fechaRequerida: string;
  semana: number;
  proveedorId: number | null;
  proveedor: string | null;
  precioUnitario: number | null;
}

export interface EvaluacionProveedor {
  proveedorId: number;
  proveedor: string;
  ordenesEvaluadas: number;
  recepciones: number;
  cumplimientoFecha: number;
  cumplimientoCantidad: number;
  puntaje: number;
  calificacion: 'A' | 'B' | 'C';
  diasAtrasoPromedio: number;
}

export interface OrdenCompraRequest {
  proveedorId: number;
  fechaEntrega: string;
  observaciones: string | null;
  lineas: { articuloId: number; cantidad: number; precioUnitario: number | null }[];
}

export interface RecepcionRequest {
  almacenId: number;
  fecha: string | null;
  observaciones: string | null;
  lineas: { lineaId: number; cantidad: number; lote: string | null; fechaVencimiento: string | null }[];
}

export const ESTADO_OC: Record<EstadoOrdenCompra, { label: string; clase: string }> = {
  BORRADOR: { label: 'Borrador', clase: 'bg-slate-100 text-slate-700 border-slate-200' },
  POR_APROBAR: { label: 'Por aprobar', clase: 'bg-amber-50 text-amber-800 border-amber-200' },
  APROBADA: { label: 'Aprobada', clase: 'bg-blue-50 text-blue-700 border-blue-200' },
  RECHAZADA: { label: 'Rechazada', clase: 'bg-red-50 text-red-700 border-red-200' },
  PARCIAL: { label: 'Recibida en parte', clase: 'bg-indigo-50 text-indigo-700 border-indigo-200' },
  RECIBIDA: { label: 'Recibida', clase: 'bg-emerald-50 text-emerald-700 border-emerald-200' },
  CANCELADA: { label: 'Cancelada', clase: 'bg-slate-100 text-slate-500 border-slate-200' },
};

export const CALIFICACION_CLASE: Record<'A' | 'B' | 'C', string> = {
  A: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  B: 'bg-amber-50 text-amber-800 border-amber-200',
  C: 'bg-red-50 text-red-700 border-red-200',
};

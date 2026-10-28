export type TipoCorridaMrp = 'OFICIAL' | 'SIMULACION';
export type EstadoCorridaMrp = 'COMPLETADA' | 'FALLIDA' | 'EN_PROCESO';

export interface EjecutarMrpRequest {
  codigo?: string;
  tipo: TipoCorridaMrp;
  observaciones?: string;
}

export interface MrpCorridaResponse {
  id: number;
  empresaId: number;
  codigo: string;
  fechaEjecucion: string;
  tipo: TipoCorridaMrp;
  estado: EstadoCorridaMrp;
  observaciones?: string;
  totalArticulosProcesados: number;
  totalOrdenesGeneradas: number;
}

export interface MrpMatrizFilaResponse {
  id: number;
  corridaId: number;
  articuloId: number;
  articuloCodigo: string;
  articuloDescripcion: string;
  unidadMedida: string;
  periodoSemana: number;
  anio: number;
  necesidadesBrutas: number;
  recepcionesProgramadas: number;
  inventarioProyectado: number;
  necesidadesNetas: number;
  recepcionOrdenesPlanificadas: number;
  liberacionOrdenes: number;
}

export interface OrdenPlanificadaResponse {
  id: number;
  corridaId: number;
  articuloId: number;
  articuloCodigo: string;
  articuloDescripcion: string;
  tipoOrden: 'COMPRA' | 'PRODUCCION';
  cantidad: number;
  fechaRequerida: string;
  fechaLiberacion: string;
  semanaPeriodo: number;
  estado: 'PLANIFICADA' | 'LIBERADA' | 'CANCELADA';
}

export interface MensajeExcepcionResponse {
  id: number;
  corridaId: number | null;
  articuloId: number;
  articuloCodigo: string;
  tipoExcepcion: string;
  severidad: 'INFORMATIVA' | 'ADVERTENCIA' | 'CRITICA';
  descripcion: string;
  fechaGeneracion: string;
  resuelto: boolean;
}

export interface FiltrosCorridaMrp {
  q?: string;
  tipo?: TipoCorridaMrp | '';
  estado?: EstadoCorridaMrp | '';
}

/** Fila de rastreo de origen (pegging, HU-23). */
export interface PeggingFilaResponse {
  id: number;
  ordenPlanificadaId: number;
  corridaId: number | null;
  articuloId: number;
  articuloCodigo: string;
  articuloDescripcion: string;
  articuloPadreId: number | null;
  articuloPadreCodigo: string | null;
  pedidoOrigenId: number | null;
  cantidadAsignada: number;
  semanaPeriodo: number;
}

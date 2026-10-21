export interface PeriodoInventarioItem {
  semana: number;
  anio: number;
  fechaInicio: string;
  inventarioProyectado: number;
  alerta: 'NORMAL' | 'SEGURIDAD' | 'QUIEBRE' | string;
}

export interface ArticuloInventarioItem {
  articuloId: number;
  codigo: string;
  descripcion: string;
  unidad: string;
  clasificacionAbc?: string;
  stockActual: number;
  stockSeguridad: number;
  periodos: PeriodoInventarioItem[];
}

export interface InventarioProyectadoReportResponse {
  corridaId: number;
  codigoCorrida: string;
  fechaEjecucion: string;
  totalArticulos: number;
  paginaActual?: number;
  totalPaginas?: number;
  items: ArticuloInventarioItem[];
}

export interface FaltanteCriticoItem {
  articuloId: number;
  codigo: string;
  descripcion: string;
  unidad: string;
  clasificacionAbc?: string;
  stockActual: number;
  stockSeguridad: number;
  semanaPrimerQuiebre: number;
  fechaEstimada: string;
  cantidadFaltante: number;
  tipoAccionRecomendada: 'PRODUCCION' | 'COMPRA' | string;
}

/**
 * Modelo aplanado para la tabla de inventario proyectado período a período.
 */
export interface FilaInventarioProyectadoUi {
  articuloId: number;
  codigo: string;
  descripcion: string;
  unidad: string;
  clasificacionAbc?: string;
  periodoSemana: number;
  anio: number;
  fechaInicio?: string;
  inventarioInicial: number;
  necesidadesBrutas: number;
  recepciones: number;
  inventarioProyectado: number;
  stockSeguridad: number;
  alerta: 'NORMAL' | 'SEGURIDAD' | 'QUIEBRE' | string;
  esCritico: boolean;
  accionRecomendada?: string;
}

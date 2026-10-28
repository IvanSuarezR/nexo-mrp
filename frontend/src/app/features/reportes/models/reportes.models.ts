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

// =============================================================================
// Interfaces Nivel 2: QBE (Query By Example)
// =============================================================================

export interface QbeCampoMetadato {
  campo: string;
  etiqueta: string;
  tipo: 'TEXTO' | 'NUMERO' | 'FECHA' | 'BOOLEANO' | 'OPCION';
  opciones: string[];
}

export interface QbeEntidadMetadato {
  entidad: string;
  etiqueta: string;
  descripcion: string;
  campos: QbeCampoMetadato[];
}

export interface QbeFiltro {
  campo: string;
  operador: 'IGUAL' | 'DIFERENTE' | 'CONTIENE' | 'MAYOR_QUE' | 'MENOR_QUE' | 'ENTRE';
  valor: string;
  valorHasta?: string;
}

export interface QbeConsultaRequest {
  entidad: string;
  filtros: QbeFiltro[];
  columnas?: string[];
  ordenCampo?: string;
  ordenDireccion?: 'ASC' | 'DESC';
  pagina: number;
  tamano: number;
}

export interface QbeResultadoResponse {
  entidad: string;
  totalRegistros: number;
  pagina: number;
  totalPaginas: number;
  columnas: string[];
  filas: Record<string, any>[];
}

export interface QbeInterpretacionRequest {
  prompt: string;
}

export interface QbeInterpretacionResponse {
  consulta: QbeConsultaRequest;
  explicacion: string;
  entidadDetectada: string;
  sugerencias: string[];
}

export type TipoGraficoQbe = 'tabla' | 'barras' | 'donut' | 'lineas';
export type TipoAgregacionQbe = 'CONTEO' | 'SUMA' | 'PROMEDIO';

export interface QbeGraficoSerieItem {
  etiqueta: string;
  valor: number;
  porcentaje: number;
  color: string;
  detalle?: string;
  registros: number;
}

// =============================================================================
// Interfaces Nivel 3: BI y Tablero Analítico
// =============================================================================

export interface BiKpiItem {
  clave: string;
  etiqueta: string;
  valor: number;
  unidad: string;
  tendencia: 'POSITIVA' | 'NEUTRA' | 'ATENCION';
  estado: 'EXCELENTE' | 'NORMAL' | 'ALERTA';
}

export interface BiSerieDato {
  etiqueta: string;
  valor: number;
  color: string;
  detalle: string;
}

export interface BiArticuloDemandaItem {
  articuloId: number;
  codigo: string;
  descripcion: string;
  claseAbc: string;
  cantidadDemanda: number;
  valorEstimado: number;
}

export interface BiDashboardResponse {
  kpis: BiKpiItem[];
  inventarioPorClaseAbc: BiSerieDato[];
  stockPorAlmacen: BiSerieDato[];
  demandaVsMpsPorPeriodo: BiSerieDato[];
  topFaltantesCriticos: FaltanteCriticoItem[];
  topArticulosDemanda: BiArticuloDemandaItem[];
}

// =============================================================================
// Interfaces Nivel 4: Asistente por Voz & IA
// =============================================================================

export interface AsistenteIaConsultaRequest {
  pregunta: string;
}

export interface AsistenteIaConsultaResponse {
  habilitadoPorPlan: boolean;
  intencion: string;
  preguntaOriginal: string;
  mensajeTexto: string;
  mensajeVoz: string;
  tipoVisualizacion: 'TABLA' | 'KPI' | 'LISTA' | 'TEXTO';
  metadata: Record<string, any>;
  datos: Record<string, any>[];
}


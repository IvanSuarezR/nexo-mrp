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
  /** IA: la tradujo un modelo de lenguaje; LOCAL: el intérprete por palabras clave. */
  motor: 'IA' | 'LOCAL';
  /** false si la frase no se relacionó con ninguna entidad: no hay consulta que ejecutar. */
  entendido: boolean;
}

export type FormatoExportacionQbe = 'xlsx' | 'csv' | 'pdf';

/** Lo que se guarda de una consulta QBE para volver a aplicarla. */
export interface ConfiguracionConsultaQbe {
  entidad: string;
  filtros: QbeFiltro[];
  pregunta?: string;
}

export type TipoGraficoQbe = 'tabla' | 'barras' | 'donut' | 'lineas';
export type TipoAgregacionQbe = 'CONTEO' | 'SUMA' | 'PROMEDIO';

export interface QbeGraficoSerieItem {
  /** Valor real del campo: con él se filtra. */
  clave: string;
  etiqueta: string;
  valor: number;
  porcentaje: number;
  /** Porcentaje acumulado de las categorías anteriores: dónde empieza su sector en el donut. */
  inicio: number;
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
  valorEstimado: number | null;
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

// =============================================================================
// Interfaces: Catálogo de Reportes Generales con Filtros y Paginación
// =============================================================================

export interface FiltroDefinicion {
  clave: string;
  etiqueta: string;
  tipo: 'TEXTO' | 'OPCION' | 'NUMERO' | 'FECHA' | 'BOOLEANO' | 'CORRIDA' | 'ALMACEN' | 'ARTICULO';
  opciones: string[];
  requerido: boolean;
}

export interface CatalogoReporteItem {
  codigo: string;
  nombre: string;
  categoria: string;
  descripcion: string;
  filtros: FiltroDefinicion[];
  formatosExportacion: string[];
}

export interface ReportePaginadoResponse<T> {
  codigoReporte: string;
  titulo: string;
  totalRegistros: number;
  paginaActual: number;
  totalPaginas: number;
  tamanioPagina: number;
  datos: T[];
}

export interface KardexMovimientoItem {
  idMovimiento: number;
  fecha: string;
  tipoMovimiento: string;
  codigoArticulo: string;
  nombreArticulo: string;
  nombreAlmacen: string;
  cantidad: number;
  motivo: string;
  usuarioNombre: string;
}

export interface ArticuloAbcReporteItem {
  idArticulo: number;
  codigo: string;
  descripcion: string;
  unidad: string;
  tipo: string;
  origen: string;
  clasificacionAbc: string;
  costoUnitario: number | null;
  stockSeguridad: number;
  loteMinimo: number;
  stockActual: number;
  valorTotalEstimado: number | null;
}

export interface MpsCumplimientoItem {
  idMps: number;
  semana: number;
  anio: number;
  codigoArticulo: string;
  nombreArticulo: string;
  pronostico: number;
  pedidosFirmes: number;
  mpsFinal: number;
  disponibleParaPrometer: number;
}

export interface PedidoClienteReporteItem {
  idPedido: number;
  codigoPedido: string;
  cliente: string;
  fechaEmision: string;
  fechaComprometida: string;
  estado: string;
  totalLineas: number;
  cantidadTotal: number;
}

// =============================================================================
// Interfaces: Guardar y Reutilizar Consultas Dinámicas QBE
// =============================================================================

export interface GuardarConsultaQbeRequest {
  nombre: string;
  descripcion: string;
  entidad: string;
  configuracionJson: string;
}

export interface ConsultaQbeGuardadaItem {
  id: number;
  nombre: string;
  descripcion: string;
  entidad: string;
  configuracionJson: string;
  usuarioEmail: string;
  fechaCreacion: string;
}

// =============================================================================
// Interfaces Analítica para Toma de Decisiones (Catálogo de Reportes)
// =============================================================================

export interface ItemEvolucionSemanal {
  semana: number;
  inventarioProyectado: number;
  esQuiebre: boolean;
  esSeguridad: boolean;
}

export interface AnaliticaInventarioEvolucionDto {
  corridaId: number;
  corridaCodigo: string;
  articuloId: number;
  articuloCodigo: string;
  articuloDescripcion: string;
  periodos: ItemEvolucionSemanal[];
}

export interface CategoriaAbcResumen {
  clase: string;
  totalArticulos: number;
  valorTotal: number;
  porcentajeCapital: number;
}

export interface TopArticuloCapital {
  codigo: string;
  descripcion: string;
  clase: string;
  existencia: number;
  costoUnitario: number;
  valorTotal: number;
  porcentajeAcumulado: number;
}

export interface AnaliticaParetoAbcDto {
  capitalTotalInventario: number;
  moneda: string;
  articulosSinCosto: number;
  totalArticulos: number;
  categorias: CategoriaAbcResumen[];
  topArticulos: TopArticuloCapital[];
}

export interface SemanaMpsResumen {
  semana: number;
  anio: number;
  pronosticoTotal: number;
  pedidosFirmesTotal: number;
  mpsFinalTotal: number;
  atpTotal: number;
  sobrecarga: boolean;
}

export interface AnaliticaMpsCumplimientoDto {
  anio: number;
  totalDemandaPronosticada: number;
  totalPedidosFirmes: number;
  totalMpsProgramado: number;
  semanas: SemanaMpsResumen[];
}

export interface PeriodoFlujoKardex {
  periodo: string;
  entradas: number;
  salidas: number;
  balanceNeto: number;
  ajustesMermas: number;
}

export interface AnaliticaKardexFlujoDto {
  totalEntradas: number;
  totalSalidas: number;
  saldoNetoFlujo: number;
  seriesFlujo: PeriodoFlujoKardex[];
}

export interface EstadoPedidoResumen {
  estado: string;
  cantidadPedidos: number;
  totalUnidades: number;
}

export interface AnaliticaCarteraPedidosDto {
  totalPedidos: number;
  pedidosATiempo: number;
  pedidosEnRiesgo: number;
  pedidosAtrasados: number;
  pedidosCompletados: number;
  tasaCumplimiento: number;
  unidadesTotalesComprometidas: number;
  distribucionPorEstado: EstadoPedidoResumen[];
}




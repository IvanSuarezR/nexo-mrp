/**
 * Modelos del Plan Maestro de Producción (HU-17) y del ATP (HU-18).
 *
 * Espejo de `bo.edu.uagrm.nexomrp.mrp.MpsDtos`. El MPS es una grilla de filas
 * (artículo × período semanal); la demanda que consume el motor MRP es `cantidadMpsFinal`.
 * `anio` debe ser >= 2026 y `semanaPeriodo` estar entre 1 y 53.
 */

export interface MpsRequest {
  idArticulo: number;
  anio: number;
  semanaPeriodo: number;
  cantidadPronosticada: number | null;
  cantidadPedidosFirmes: number | null;
  cantidadMpsFinal: number | null;
  disponibleParaPrometer: number | null;
}

export interface MpsResponse {
  id: number;
  idArticulo: number;
  codigoArticulo: string;
  descripcionArticulo: string;
  unidadMedida: string | null;
  anio: number;
  semanaPeriodo: number;
  cantidadPronosticada: number | null;
  cantidadPedidosFirmes: number | null;
  cantidadMpsFinal: number | null;
  disponibleParaPrometer: number | null;
}

export interface MpsFiltros {
  idArticulo?: number;
  anio?: number;
  semanaDesde?: number;
  semanaHasta?: number;
}

/** Rango de fechas (ISO) de consolidación de pedidos firmes; vacío = horizonte configurado. */
export interface ConsolidarRequest {
  desde?: string | null;
  hasta?: string | null;
}

export interface ConsolidacionResponse {
  filas: number;
  mps: MpsResponse[];
}

/** ATP de un período con recepción del MPS; puede ser negativo (sobreventa). */
export interface AtpPeriodo {
  anio: number;
  semanaPeriodo: number;
  mps: number | null;
  pedidosFirmes: number | null;
  atp: number | null;
}

export interface AtpResponse {
  idArticulo: number;
  codigoArticulo: string;
  descripcionArticulo: string;
  unidadMedida: string | null;
  stockInicial: number | null;
  periodos: AtpPeriodo[];
}

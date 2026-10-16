/** Política de lote (parámetros de planificación) */
export type PoliticaLote = 'LOTE_A_LOTE' | 'CANTIDAD_FIJA' | 'POQ';

export interface ParametroPlanificacionResponse {
  id: number;
  idArticulo: number;
  codigoArticulo: string;
  descripcionArticulo?: string;
  stockSeguridad: number;
  puntoReorden: number;
  loteMinimo: number;
  loteMultiplo: number;
  politicaLote: PoliticaLote;
  periodosPoq?: number;
}

export interface UpdateParametroPlanificacionRequest {
  stockSeguridad: number;
  puntoReorden: number;
  loteMinimo: number;
  loteMultiplo: number;
  politicaLote: PoliticaLote;
  periodosPoq?: number;
}

export const POLITICAS_LOTE: { value: PoliticaLote; label: string }[] = [
  { value: 'LOTE_A_LOTE', label: 'Lote a lote' },
  { value: 'CANTIDAD_FIJA', label: 'Cantidad fija' },
  { value: 'POQ', label: 'Período orden (POQ)' },
];


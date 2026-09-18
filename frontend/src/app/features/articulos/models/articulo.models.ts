export type TipoArticulo = 'PRODUCTO_TERMINADO' | 'SUBENSAMBLE' | 'COMPONENTE' | 'MATERIA_PRIMA';
export type OrigenArticulo = 'FABRICADO' | 'COMPRADO' | 'FANTASMA';
export type ClasificacionAbc = 'A' | 'B' | 'C';

export interface ArticuloResponse {
  id: number;
  idUnidad: number;
  nombreUnidad: string;
  simboloUnidad: string;
  codigo: string;
  descripcion: string;
  tipo: TipoArticulo;
  origen: OrigenArticulo;
  leadTime: number;
  clasificacionAbc: ClasificacionAbc | null;
  lowLevelCode: number | null;
  activo: boolean;
  consumoAnual: number;
  abcManual: boolean;
  creadoEn: string;
}

/** Alias para compatibilidad en todo el frontend */
export type Articulo = ArticuloResponse;

export interface CreateArticuloRequest {
  idUnidad: number;
  codigo: string;
  descripcion: string;
  tipo: TipoArticulo;
  origen: OrigenArticulo;
  leadTime: number;
  consumoAnual: number;
}

export interface UpdateArticuloRequest {
  idUnidad: number;
  codigo: string;
  descripcion: string;
  tipo: TipoArticulo;
  origen: OrigenArticulo;
  leadTime: number;
  activo: boolean;
  consumoAnual: number;
}

export interface ArticuloFiltros {
  q?: string;
  tipo?: TipoArticulo;
  clase?: ClasificacionAbc;
}

/** Política de lote (parámetros de planificación) */
export type PoliticaLote = 'LOTE_A_LOTE' | 'CANTIDAD_FIJA';

export interface UpdateClaseAbcRequest {
  clase: ClasificacionAbc;
}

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
}

export interface UpdateParametroPlanificacionRequest {
  stockSeguridad: number;
  puntoReorden: number;
  loteMinimo: number;
  loteMultiplo: number;
  politicaLote: PoliticaLote;
}

export const POLITICAS_LOTE: { value: PoliticaLote; label: string }[] = [
  { value: 'LOTE_A_LOTE', label: 'Lote a lote' },
  { value: 'CANTIDAD_FIJA', label: 'Cantidad fija' },
];
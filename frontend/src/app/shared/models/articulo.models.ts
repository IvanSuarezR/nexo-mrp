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
  manejaLotes?: boolean;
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
  manejaLotes?: boolean;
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
  manejaLotes?: boolean;
}

export interface ArticuloFiltros {
  q?: string;
  tipo?: TipoArticulo;
  clase?: ClasificacionAbc;
}

export interface UpdateClaseAbcRequest {
  clase: ClasificacionAbc;
}

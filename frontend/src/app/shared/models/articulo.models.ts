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
  /** HU-14: se recibe y se despacha por lote, primero el que vence antes. */
  controlaLote?: boolean;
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
  controlaLote?: boolean;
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
  controlaLote?: boolean;
}

/** Cómo se clasificó: por consumo por costo o, sin ningún precio registrado, por unidades. */
export interface ResultadoCalculoAbc {
  porValor: boolean;
  sinCosto: number;
}

export interface ArticuloFiltros {
  q?: string;
  tipo?: TipoArticulo;
  clase?: ClasificacionAbc;
}

export interface UpdateClaseAbcRequest {
  clase: ClasificacionAbc;
}

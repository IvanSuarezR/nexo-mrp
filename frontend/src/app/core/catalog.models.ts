export type ArticleType = 'PRODUCTO_TERMINADO' | 'SUBENSAMBLE' | 'COMPONENTE' | 'MATERIA_PRIMA';
export type ArticleOrigin = 'COMPRADO' | 'FABRICADO' | 'FANTASMA';
export type AbcClass = 'A' | 'B' | 'C';

export interface UnitOfMeasure {
  id: number;
  nombre: string;
  simbolo: string;
}

export interface Article {
  id: number;
  idUnidad: number;
  nombreUnidad: string;
  simboloUnidad: string;
  codigo: string;
  descripcion: string;
  tipo: ArticleType;
  origen: ArticleOrigin;
  leadTime: number;
  clasificacionAbc: AbcClass;
  activo: boolean;
  consumoAnual: number;
  abcManual: boolean;
}

export interface ArticleRequest {
  idUnidad: number;
  codigo: string;
  descripcion: string;
  tipo: ArticleType;
  origen: ArticleOrigin;
  leadTime: number;
  activo?: boolean;
}

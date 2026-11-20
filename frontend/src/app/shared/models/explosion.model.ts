/**
 * Estados BOM oficiales del backend (EstadoBom.java): ACTIVO | INACTIVO | BORRADOR.
 */
export type EstadoBom = 'ACTIVO' | 'INACTIVO' | 'BORRADOR' | 'PROGRAMADA';

export interface ExplosionNodoResponse {
  nivel: number;
  idArticulo: number;
  codigo: string;
  descripcion: string;
  unidadMedida?: string;
  cantidadPorUnidad: number;
  merma?: number;
  cantidadRequeridaAcumulada: number;
  leadTime?: number;
  lowLevelCode?: number;
  componentes?: ExplosionNodoResponse[];
}

export interface ImplosionItemResponse {
  idBom: number;
  idArticuloPadre: number;
  codigoPadre: string;
  descripcionPadre: string;
  cantidadRequerida: number;
  merma: number;
  estadoBom: EstadoBom;
}

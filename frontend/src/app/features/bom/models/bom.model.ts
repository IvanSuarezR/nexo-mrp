/**
 * Estados BOM oficiales del backend (EstadoBom.java): ACTIVO | INACTIVO | BORRADOR.
 */
export type EstadoBom = 'ACTIVO' | 'INACTIVO' | 'BORRADOR';

export interface BomDetalleRequest {
  idComponente: number;
  cantidad: number;
  merma: number;
}

export interface CreateBomRequest {
  idArticulo: number;
  fecha: string; // Formato YYYY-MM-DD
  estado: EstadoBom;
  componentes: BomDetalleRequest[];
}

export interface UpdateBomRequest {
  fecha?: string;
  estado?: EstadoBom;
  componentes: BomDetalleRequest[];
}

export interface BomDetalleResponse {
  id?: number;
  idComponente: number;
  codigoComponente: string;
  descripcionComponente: string;
  unidadMedidaComponente?: string;
  cantidad: number;
  merma?: number;
}

export interface BomResponse {
  id: number;
  idArticulo: number;
  codigoArticulo: string;
  descripcionArticulo: string;
  fecha: string;
  estado: EstadoBom;
  componentes: BomDetalleResponse[];
}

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

import { EstadoBom } from '@shared/models/explosion.model';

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
  /** HU-09: número de versión y vigencia. */
  version?: number;
  vigenteDesde?: string | null;
  vigenteHasta?: string | null;
  notaVersion?: string | null;
}

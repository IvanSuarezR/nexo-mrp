export interface SaldoInventario {
  id?: number;
  idArticulo: number;
  codigoArticulo: string;
  descripcionArticulo: string;
  unidadMedida?: string;
  idAlmacen: number;
  nombreAlmacen: string;
  idUbicacion?: number | null;
  nombreUbicacion?: string | null;
  cantidadDisponible: number;
  cantidadReservada: number;
  manejaLotes?: boolean;
}

export type CampoOrdenacionSaldos =
  | 'codigoArticulo'
  | 'descripcionArticulo'
  | 'nombreAlmacen'
  | 'cantidadDisponible'
  | 'cantidadReservada';

export interface SaldosFiltros {
  almacenId?: number | null;
  ubicacionId?: number | null;
  search?: string;
}

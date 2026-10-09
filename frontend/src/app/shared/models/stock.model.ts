export interface StockResponse {
  id?: number;
  idArticulo: number;
  codigoArticulo: string;
  descripcionArticulo: string;
  unidadMedida?: string;
  idAlmacen: number;
  nombreAlmacen: string;
  cantidadDisponible: number;
  cantidadReservada: number;
}

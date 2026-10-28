export type EstadoOrdenCompra = 'PENDIENTE' | 'PARCIAL' | 'COMPLETADA';

export interface CrearOrdenCompraRequest {
  codigo: string;
  idProveedor: number;
  detalles: { idArticulo: number; cantidad: number }[];
}

export interface OrdenCompraResumen {
  id: number;
  codigo: string;
  razonSocialProveedor: string;
  estado: EstadoOrdenCompra;
  creadaEn: string;
}

export interface OrdenCompraDetalle {
  id: number;
  idArticulo: number;
  codigoArticulo: string;
  descripcionArticulo: string;
  unidadMedida: string | null;
  cantidadOrdenada: number;
  cantidadRecibida: number;
  cantidadPendiente: number;
}

export interface OrdenCompra extends OrdenCompraResumen {
  idProveedor: number;
  detalles: OrdenCompraDetalle[];
}

export interface CrearRecepcionRequest {
  idAlmacen: number;
  claveIdempotencia: string;
  detalles: { idDetalle: number; cantidad: number }[];
}

export interface RecepcionCompra {
  id: number;
  idOrdenCompra: number;
  idAlmacen: number;
  nombreAlmacen: string;
  emailUsuario: string;
  claveIdempotencia: string;
  recibidaEn: string;
  detalles: {
    idDetalleOrden: number;
    idArticulo: number;
    codigoArticulo: string;
    descripcionArticulo: string;
    cantidad: number;
  }[];
}

export interface PageResponse<T> {
  content: T[];
  number: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

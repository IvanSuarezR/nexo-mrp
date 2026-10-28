export type EstadoSolicitudMaterial = 'PENDIENTE' | 'PARCIAL' | 'COMPLETA';

export interface CrearSolicitudMaterialRequest {
  idArticuloFabricar: number;
  cantidadPlanificada: number;
  idOrdenPlanificada?: number | null;
}

export interface SolicitudMaterialResumen {
  id: number;
  idArticuloFabricar: number;
  codigoArticuloFabricar: string;
  descripcionArticuloFabricar: string;
  cantidadPlanificada: number;
  idOrdenPlanificada: number | null;
  estado: EstadoSolicitudMaterial;
  creadaEn: string;
}

export interface SolicitudMaterialDetalle {
  id: number;
  idArticulo: number;
  codigoArticulo: string;
  descripcionArticulo: string;
  unidadMedida: string | null;
  cantidadSolicitada: number;
  cantidadEntregada: number;
  cantidadPendiente: number;
}

export interface SolicitudMaterial extends SolicitudMaterialResumen {
  detalles: SolicitudMaterialDetalle[];
}

export interface RegistrarEntregaMaterialRequest {
  idAlmacen: number;
  claveIdempotencia: string;
  detalles: { idDetalle: number; cantidad: number }[];
}

export interface EntregaMaterial {
  id: number;
  idSolicitud: number;
  idAlmacen: number;
  nombreAlmacen: string;
  idUsuario: number;
  emailUsuario: string;
  claveIdempotencia: string;
  entregadaEn: string;
  detalles: {
    idDetalleSolicitud: number;
    idArticulo: number;
    codigoArticulo: string;
    cantidad: number;
    idMovimiento: number;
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

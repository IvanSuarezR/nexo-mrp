export type EstadoLote = 'ACTIVO' | 'CUARENTENA' | 'AGOTADO' | 'VENCIDO';
export type SubtipoMovimiento = 'ORDINARIO' | 'BAJA_VENCIMIENTO' | 'BAJA_CUARENTENA' | 'REGULARIZACION';

export interface LoteResponse {
  id: number;
  idArticulo: number;
  codigoArticulo?: string;
  descripcionArticulo?: string;
  numeroLote: string;
  fechaFabricacion?: string;
  fechaVencimiento?: string;
  estado: EstadoLote;
  costoUnitarioAdquisicion?: number;
  idProveedor?: number;
  razonSocialProveedor?: string;
  notas?: string;
  creadoPor?: string;
  creadoEn: string;
  stockTotal?: number;
}

export type Lote = LoteResponse;

export interface CreateLoteRequest {
  idArticulo: number;
  numeroLote: string;
  fechaFabricacion?: string;
  fechaVencimiento?: string;
  costoUnitarioAdquisicion?: number;
  idProveedor?: number;
  notas?: string;
}

export interface UpdateLoteEstadoRequest {
  nuevoEstado: EstadoLote;
  motivo: string;
}

export interface StockLoteResponse {
  idStockLote: number;
  idLote: number;
  numeroLote: string;
  idAlmacen: number;
  nombreAlmacen: string;
  cantidadDisponible: number;
  fechaVencimiento?: string;
  estadoLote: EstadoLote;
}

export interface SalidaFefoRequest {
  idArticulo: number;
  idAlmacen: number;
  idUbicacion?: number;
  cantidadTotal: number;
  motivo: string;
}

export interface AsignacionLoteDto {
  idLote: number;
  numeroLote: string;
  fechaVencimiento?: string;
  estadoLote?: EstadoLote;
  cantidadAsignada: number;
}

export interface DetalleAsignacionLoteDto {
  idLote: number;
  numeroLote: string;
  fechaVencimiento?: string | null;
  estadoLote: EstadoLote;
  saldoDisponibleLote: number;
  cantidadAExtraer: number;
}

export interface SalidaFefoPreviewResponse {
  idArticulo: number;
  idAlmacen: number;
  cantidadSolicitada: number;
  cantidadTotalAsignada: number;
  cantidadDisponibleAlmacen: number;
  suficiente: boolean;
  asignaciones: DetalleAsignacionLoteDto[];
}

export interface SalidaFefoResponse {
  referenciaGrupo: string;
  idArticulo: number;
  idAlmacen: number;
  cantidadTotalDespachada: number;
  lotesConsumidos: AsignacionLoteDto[];
  movimientosGenerados: number[];
}

export interface RegularizacionRequest {
  idArticulo: number;
  idAlmacen: number;
  idLoteOrigen: number;
  idLoteDestino: number;
  cantidad: number;
  motivo: string;
}

export interface RegularizacionResponse {
  referenciaGrupo: string;
  idArticulo: number;
  idAlmacen: number;
  idLoteOrigen: number;
  numeroLoteOrigen: string;
  idLoteDestino: number;
  numeroLoteDestino: string;
  cantidad: number;
  estadoOperacion: string;
}

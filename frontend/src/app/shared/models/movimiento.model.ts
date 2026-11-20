export type TipoMovimiento =
  | 'ENTRADA'
  | 'SALIDA'
  | 'AJUSTE_POSITIVO'
  | 'AJUSTE_NEGATIVO';

export type MotivoMovimiento =
  | 'Compra de materiales'
  | 'Orden de compra'
  | 'Producción terminada'
  | 'Consumo en producción'
  | 'Inventario físico'
  | 'Ajuste de inventario'
  | 'Merma o daño'
  | 'Devolución'
  | 'Transferencia interna';

export interface Movimiento {
  id: number;
  idArticulo: number;
  codigoArticulo: string;
  descripcionArticulo: string;
  unidadMedida?: string;
  idAlmacen: number;
  nombreAlmacen: string;
  idUbicacion?: number;
  nombreUbicacion?: string;
  idUsuario?: number;
  emailUsuario?: string;
  tipo: TipoMovimiento;
  cantidad: number;
  fecha: string;
  motivo: string;
  saldoResultante?: number;
  idLote?: number;
  numeroLote?: string;
  subtipo?: string;
  referenciaGrupo?: string;
  /** Propiedad auxiliar de UI extraída del texto de motivo (no devuelta directamente por la API) */
  documentoReferencia?: string;
}

export interface CreateMovimientoRequest {
  idArticulo: number;
  idAlmacen: number;
  idUbicacion: number | null;
  tipo: TipoMovimiento;
  cantidad: number;
  motivo: string;
  idLote?: number | null;
  subtipo?: string;
}

export type CreateMovimientoDto = CreateMovimientoRequest;

export interface MovimientoFiltros {
  articuloId?: number;
  almacenId?: number;
  desde?: string;
  hasta?: string;
  tipo?: TipoMovimiento | '';
  motivo?: string;
  search?: string;
}

export const MOTIVOS_DEFAULT: string[] = [
  'Compra de materiales',
  'Consumo en producción',
  'Producción terminada',
  'Inventario físico',
  'Ajuste de inventario',
  'Merma o daño',
  'Devolución de material',
  'Transferencia entre almacenes',
];

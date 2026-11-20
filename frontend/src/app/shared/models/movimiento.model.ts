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
  /** Propiedad auxiliar de UI extraída del texto de motivo (no devuelta directamente por la API) */
  documentoReferencia?: string;
  /** Sprint 3: quién originó el movimiento y el código del documento (OP-…, OC-…, TI-…). */
  origen?: 'MANUAL' | 'RECEPCION_COMPRA' | 'PRODUCCION' | 'INVENTARIO_FISICO';
  referencia?: string | null;
  /** HU-14: lote y vencimiento. */
  lote?: string | null;
  fechaVencimiento?: string | null;
}

/** Cómo se lee el origen de un movimiento en el Kárdex. */
export const ORIGEN_MOVIMIENTO_LABEL: Record<string, string> = {
  MANUAL: 'Manual',
  RECEPCION_COMPRA: 'Recepción de compra',
  PRODUCCION: 'Producción',
  INVENTARIO_FISICO: 'Inventario físico',
};

export interface CreateMovimientoRequest {
  idArticulo: number;
  idAlmacen: number;
  idUbicacion: number | null;
  tipo: TipoMovimiento;
  cantidad: number;
  motivo: string;
  /** HU-14: obligatorio en las entradas de artículos con lote; en una salida, vacío toma el que vence primero. */
  lote?: string | null;
  fechaVencimiento?: string | null;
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

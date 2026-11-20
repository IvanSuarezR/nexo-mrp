export type TipoNotificacion = 'STOCK_BAJO' | 'EXCEPCION_MRP' | 'COMPRA_POR_APROBAR' | 'LOTE_POR_VENCER' | 'ANOMALIA';

export const TIPO_NOTIFICACION_LABEL: Record<TipoNotificacion, string> = {
  STOCK_BAJO: 'Stock bajo',
  EXCEPCION_MRP: 'Excepción MRP',
  COMPRA_POR_APROBAR: 'Compra por aprobar',
  LOTE_POR_VENCER: 'Lote por vencer',
  ANOMALIA: 'Anomalía',
};
export type SeveridadNotificacion = 'INFORMATIVA' | 'ADVERTENCIA' | 'CRITICA';

export interface Notificacion {
  id: number;
  tipo: TipoNotificacion;
  severidad: SeveridadNotificacion;
  titulo: string;
  detalle: string;
  articuloId: number | null;
  articuloCodigo: string | null;
  origen: string;
  referenciaEvento: string;
  rutaDestino: string | null;
  leida: boolean;
  creadaEn: string;
  leidaEn: string | null;
}

export interface PreferenciaNotificacion {
  tipo: TipoNotificacion;
  habilitada: boolean;
}

export interface FiltrosNotificacion {
  tipo?: TipoNotificacion;
  severidad?: SeveridadNotificacion;
  desde?: string;
  hasta?: string;
  soloNoLeidas?: boolean;
}

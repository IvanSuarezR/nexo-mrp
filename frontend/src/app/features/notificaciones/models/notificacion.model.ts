export type TipoNotificacion = 'STOCK_BAJO' | 'EXCEPCION_MRP';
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

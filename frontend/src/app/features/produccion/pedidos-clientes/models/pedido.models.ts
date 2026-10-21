/**
 * Modelos de pedidos de clientes (HU-16).
 *
 * Espejo de `bo.edu.uagrm.nexomrp.demand.PedidoClienteDtos` y `EstadoPedido`.
 * Reglas del backend a reflejar en la UI:
 * - `codigoPedido` es opcional al crear (si se omite, el servicio genera uno).
 * - `fechaComprometida` no puede ser anterior a la fecha de emisión.
 * - Las líneas solo admiten artículos `PRODUCTO_TERMINADO` activos.
 * - Cancelar es baja lógica (`DELETE`): el pedido queda en estado `CANCELADO`.
 */

export type EstadoPedido =
  | 'BORRADOR'
  | 'CONFIRMADO'
  | 'EN_PRODUCCION'
  | 'COMPLETADO'
  | 'CANCELADO';

/** Línea del pedido: producto terminado y cantidad solicitada. */
export interface LineaPedidoRequest {
  idArticulo: number;
  cantidad: number;
}

/** Cuerpo para crear (POST) y editar (PUT) un pedido. Al editar se reemplazan las líneas. */
export interface PedidoRequest {
  codigoPedido?: string | null;
  cliente: string;
  fechaComprometida: string;
  lineas: LineaPedidoRequest[];
}

export interface LineaPedidoResponse {
  id: number;
  idArticulo: number;
  codigoArticulo: string;
  descripcionArticulo: string;
  unidadMedida: string | null;
  cantidad: number;
}

export interface PedidoResponse {
  id: number;
  codigoPedido: string;
  cliente: string;
  fechaEmision: string;
  fechaComprometida: string;
  estado: EstadoPedido;
  lineas: LineaPedidoResponse[];
}

/** Filtros admitidos por el listado (todos opcionales). */
export interface PedidoFiltros {
  estado?: EstadoPedido;
  cliente?: string;
  desde?: string;
  hasta?: string;
}

export interface EtiquetaEstado {
  label: string;
  badgeClass: string;
}

export const ESTADO_PEDIDO_LABELS: Record<EstadoPedido, EtiquetaEstado> = {
  BORRADOR: {
    label: 'Borrador',
    badgeClass: 'bg-slate-100 text-slate-600 border-slate-200',
  },
  CONFIRMADO: {
    label: 'Confirmado',
    badgeClass: 'bg-blue-50 text-blue-700 border-blue-200',
  },
  EN_PRODUCCION: {
    label: 'En producción',
    badgeClass: 'bg-amber-50 text-amber-700 border-amber-200',
  },
  COMPLETADO: {
    label: 'Completado',
    badgeClass: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  },
  CANCELADO: {
    label: 'Cancelado',
    badgeClass: 'bg-red-50 text-red-700 border-red-200',
  },
};

export const ESTADO_PEDIDO_OPCIONES: EstadoPedido[] = [
  'BORRADOR',
  'CONFIRMADO',
  'EN_PRODUCCION',
  'COMPLETADO',
  'CANCELADO',
];

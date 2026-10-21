/**
 * Modelos de la gestión de proveedores (HU-25).
 *
 * Espejo de `bo.edu.uagrm.nexomrp.compras.ProveedorDtos`. El identificador funcional del
 * proveedor es la razón social (única por empresa, `uq_proveedor_empresa_razon`); no existe
 * columna de código.
 */

export interface ProveedorResponse {
  id: number;
  razonSocial: string;
  contacto: string | null;
  telefono: string | null;
  email: string | null;
  leadTimeDias: number | null;
  activo: boolean;
}

/** Cuerpo para crear (POST) y editar (PUT) un proveedor. */
export interface ProveedorRequest {
  razonSocial: string;
  contacto?: string | null;
  telefono?: string | null;
  email?: string | null;
  leadTimeDias?: number | null;
}

/** Artículo suministrado por un proveedor, con su precio y tiempo de entrega. */
export interface ArticuloProveedorResponse {
  id: number;
  idArticulo: number;
  codigoArticulo: string;
  descripcionArticulo: string;
  unidadMedida: string | null;
  precioUnitario: number | null;
  tiempoEntregaDias: number | null;
  esPredeterminado: boolean;
}

/** Cuerpo para asociar un artículo nuevo a un proveedor. */
export interface ArticuloProveedorRequest {
  idArticulo: number;
  precioUnitario?: number | null;
  tiempoEntregaDias: number;
  esPredeterminado?: boolean;
}

/** Edición de una asociación ya existente (el artículo no cambia). */
export interface ArticuloProveedorUpdateRequest {
  precioUnitario?: number | null;
  tiempoEntregaDias?: number | null;
  esPredeterminado?: boolean;
}

/** Filtros admitidos por el listado de proveedores (todos opcionales). */
export interface ProveedorFiltros {
  razonSocial?: string;
  activo?: boolean;
}

/** Estado seleccionable en la UI (se resuelve en cliente, como en artículos). */
export type EstadoProveedorFiltro = 'TODOS' | 'ACTIVOS' | 'INACTIVOS';

export type CampoOrdenacionProveedor = 'razonSocial' | 'leadTimeDias';

/**
 * Modelos alineados con RolDtos del backend.
 */

export interface PermisoResponse {
  id: number;
  modulo: string;
  accion: string;
  authority: string;
}

export interface RolResponse {
  id: number;
  nombre: string;
  permisos: PermisoResponse[];
}

export interface UpsertRolRequest {
  nombre: string;
  permisoIds: number[];
}


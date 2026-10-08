/**
 * Modelos alineados con UsuarioDtos del backend (Sprint 1).
 * No reemplazan CurrentUser de autenticación.
 */

export interface UsuarioResponse {
  id: number;
  nombre: string;
  apellido: string;
  email: string;
  telefono?: string | null;
  activo: boolean;
  roles: string[];
  creadoEn?: string;
}

export interface CreateUsuarioRequest {
  nombre: string;
  apellido: string;
  email: string;
  telefono?: string;
  password: string;
  passwordConfirmation: string;
  rolIds: number[];
}

export interface UpdateUsuarioRequest {
  nombre: string;
  apellido: string;
  email: string;
  telefono?: string;
  password?: string;
  passwordConfirmation?: string;
  activo: boolean;
  rolIds: number[];
}

import { AppRole } from '../../../core/permissions/role.model';

export interface RolCatalogo {
  id: number;
  nombre: AppRole;
  label: string;
}

export const ROLES_CATALOGO: RolCatalogo[] = [
  { id: 1, nombre: 'ADMINISTRADOR', label: 'Administrador' },
  { id: 2, nombre: 'PLANIFICADOR', label: 'Planificador' },
  { id: 3, nombre: 'COMPRADOR', label: 'Comprador' },
  { id: 4, nombre: 'ALMACENERO', label: 'Almacenero' },
  { id: 5, nombre: 'JEFE_PRODUCCION', label: 'Jefe de producción' },
];


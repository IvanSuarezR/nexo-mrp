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

/**
 * Catálogo único de roles para formularios de usuarios.
 *
 * Fuente verificable: backend/src/main/resources/db/migration/V2__seguridad_seeds.sql
 * INSERT INTO rol (nombre) en orden IDENTITY → ids 1..5.
 * No existe GET /api/roles en api-sprint1.md; no inventar otros IDs.
 */
export interface RolCatalogo {
  id: number;
  nombre: string;
  label: string;
}

export const ROLES_CATALOGO: RolCatalogo[] = [
  { id: 1, nombre: 'ADMINISTRADOR', label: 'Administrador' },
  { id: 2, nombre: 'PLANIFICADOR', label: 'Planificador' },
  { id: 3, nombre: 'COMPRADOR', label: 'Comprador' },
  { id: 4, nombre: 'ALMACENERO', label: 'Almacenero' },
  { id: 5, nombre: 'JEFE_PRODUCCION', label: 'Jefe de producción' },
];

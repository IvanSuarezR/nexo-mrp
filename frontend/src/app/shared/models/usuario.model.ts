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
  almacenIds?: number[];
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
  almacenIds?: number[];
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
  almacenIds?: number[];
}

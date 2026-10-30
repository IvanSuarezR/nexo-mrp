/**
 * Modelos alineados con UsuarioDtos del backend.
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
  /** Nivel de la cuenta: plataforma, administrador de empresa o usuario con roles. */
  nivel?: 'SUPER_ADMIN' | 'ADMIN' | 'USUARIO';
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

import { AppRole } from '@core/permissions/role.model';

/** Re-exporta AppRole para uso directo desde auth.models */
export type { AppRole };

/** Alias de compatibilidad retroactiva */
export type UserRole = AppRole;

// ─── Interfaces de usuario ─────────────────────────────────────────────────

export interface CurrentUser {
  id: string;
  fullName: string;
  email: string;
  nombre?: string;
  apellido?: string;
  telefono?: string | null;
  activo?: boolean;
  creadoEn?: string;
  roles: AppRole[];
  role?: AppRole;
  initials?: string;
  /** Permisos granulares (claim "permisos" del JWT), formato MODULO_ACCION. */
  permissions?: string[];
  /** Módulos SaaS habilitados para la empresa del usuario. */
  modulos?: string[];
}

// ─── Respuestas de la API de autenticación ────────────────────────────────

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  user: CurrentUser;
  modulos?: string[];
}

export interface UpdateProfileRequest {
  nombre: string;
  apellido: string;
  telefono?: string;
  password?: string;
  passwordConfirmation?: string;
}

// ─── Gestión de usuarios ──────────────────────────────────────────────────

export interface UserAccount extends CurrentUser {
  enabled: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface CreateUserRequest {
  fullName: string;
  email: string;
  password: string;
  role: AppRole;
}

// ─── Errores de la API ────────────────────────────────────────────────────

export interface ApiError {
  message: string;
  details?: string[];
}

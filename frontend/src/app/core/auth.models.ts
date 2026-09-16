export type UserRole =
  | 'ADMINISTRADOR'
  | 'PLANIFICADOR'
  | 'COMPRADOR'
  | 'ALMACENERO'
  | 'JEFE_PRODUCCION';

export interface CurrentUser {
  id: string;
  fullName: string;
  email: string;
  role: UserRole;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  user: CurrentUser;
}

export interface UserAccount extends CurrentUser {
  enabled: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface CreateUserRequest {
  fullName: string;
  email: string;
  password: string;
  role: UserRole;
}

export interface ApiError {
  message: string;
  details?: string[];
}

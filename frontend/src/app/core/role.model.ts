/**
 * Roles canónicos del sistema Nexo MRP alineados con el backend Spring Security.
 * Fuente de verdad: V2__seguridad_seeds.sql / UsuarioController / SecurityConfig.
 *
 * Roles en backend:
 * - ADMINISTRADOR
 * - PLANIFICADOR
 * - COMPRADOR
 * - ALMACENERO
 * - JEFE_PRODUCCION
 *
 * Rol de planta (frontend/operación):
 * - OPERADOR_DE_PLANTA
 */
export type AppRole =
  | 'ADMINISTRADOR'
  | 'PLANIFICADOR'
  | 'COMPRADOR'
  | 'ALMACENERO'
  | 'JEFE_PRODUCCION'
  | 'OPERADOR_DE_PLANTA';

/** Alias para compatibilidad retroactiva */
export type UserRole = AppRole;

export const ALL_ROLES: AppRole[] = [
  'ADMINISTRADOR',
  'PLANIFICADOR',
  'COMPRADOR',
  'ALMACENERO',
  'JEFE_PRODUCCION',
  'OPERADOR_DE_PLANTA',
];

/** Normaliza alias de roles para comparación uniforme */
export function normalizeRole(role?: string | null): string {
  if (!role) return '';
  const r = role.trim().toUpperCase();
  if (r === 'JEFE_DE_PRODUCCION') return 'JEFE_PRODUCCION';
  if (r === 'OPERADOR_PLANTA') return 'OPERADOR_DE_PLANTA';
  return r;
}

/** Normaliza una lista de roles recibida del backend o formulario */
export function normalizeRoles(roles?: (string | null | undefined)[]): AppRole[] {
  if (!roles || roles.length === 0) return [];
  return roles
    .filter((r): r is string => Boolean(r && r.trim()))
    .map((r) => normalizeRole(r) as AppRole);
}

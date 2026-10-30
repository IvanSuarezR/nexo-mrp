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
 * - SUPER_ADMIN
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
  | 'OPERADOR_DE_PLANTA'
  | 'SUPER_ADMIN';

/** Alias para compatibilidad retroactiva */
export type UserRole = AppRole;

export const ALL_ROLES: AppRole[] = [
  'ADMINISTRADOR',
  'PLANIFICADOR',
  'COMPRADOR',
  'ALMACENERO',
  'JEFE_PRODUCCION',
  'OPERADOR_DE_PLANTA',
  'SUPER_ADMIN',
];

const ROL_LABELS: Record<string, string> = {
  ADMINISTRADOR: 'Administrador',
  PLANIFICADOR: 'Planificador',
  COMPRADOR: 'Comprador',
  ALMACENERO: 'Almacenero',
  JEFE_PRODUCCION: 'Jefe de producción',
  OPERADOR_DE_PLANTA: 'Operador de planta',
  SUPER_ADMIN: 'Super Admin',
};

/** Etiqueta legible de un rol del backend; si no está mapeado, se humaniza el nombre. */
export function rolLabel(nombre: string): string {
  const known = ROL_LABELS[nombre];
  if (known) return known;
  const text = nombre.replace(/_/g, ' ').toLowerCase();
  return text.charAt(0).toUpperCase() + text.slice(1);
}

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

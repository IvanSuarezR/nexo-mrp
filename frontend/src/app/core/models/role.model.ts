/**
 * Tipo canónico de roles del sistema.
 * Fuente de verdad para todo el RBAC de la aplicación.
 * Permite tanto la variante corta como la variante con conectores.
 */
export type AppRole =
  | 'ADMINISTRADOR'
  | 'PLANIFICADOR'
  | 'COMPRADOR'
  | 'ALMACENERO'
  | 'JEFE_PRODUCCION'
  | 'JEFE_DE_PRODUCCION'
  | 'OPERADOR_DE_PLANTA'
  | 'OPERADOR_PLANTA';

/** Alias para compatibilidad retroactiva */
export type UserRole = AppRole;

/** Normaliza alias de roles para comparación uniforme */
export function normalizeRole(role?: string | null): string {
  if (!role) return '';
  if (role === 'JEFE_DE_PRODUCCION') return 'JEFE_PRODUCCION';
  if (role === 'OPERADOR_PLANTA') return 'OPERADOR_DE_PLANTA';
  return role;
}


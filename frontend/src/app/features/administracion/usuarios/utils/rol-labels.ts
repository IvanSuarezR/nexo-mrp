export { rolLabel } from '@core/permissions/role.model';

/** Pastilla de color consistente por rol en todo el sistema */
export function getRoleBadgeClass(name: string): string {
  const map: Record<string, string> = {
    ADMINISTRADOR: 'bg-purple-50 text-purple-700 border-purple-200',
    PLANIFICADOR: 'bg-blue-50 text-blue-700 border-blue-200',
    COMPRADOR: 'bg-amber-50 text-amber-700 border-amber-200',
    ALMACENERO: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    JEFE_PRODUCCION: 'bg-rose-50 text-rose-700 border-rose-200',
  };
  return map[name] ?? 'bg-indigo-50 text-indigo-700 border-indigo-200';
}

/** Acción de un permiso en texto legible: CONSULTAR → Consultar. */
export function accionLabel(accion: string): string {
  const texto = accion.replaceAll('_', ' ').toLowerCase();
  return texto.charAt(0).toUpperCase() + texto.slice(1);
}

/**
 * LEER y ELIMINAR se sembraron con los roles base, pero ningún endpoint los exige (salvo eliminar en MPS):
 * marcarlos no da ni quita nada, así que no se ofrecen.
 */
export function permisoConEfecto(permiso: { modulo: string; accion: string }): boolean {
  if (permiso.accion === 'LEER') return false;
  return permiso.accion !== 'ELIMINAR' || permiso.modulo === 'MPS';
}

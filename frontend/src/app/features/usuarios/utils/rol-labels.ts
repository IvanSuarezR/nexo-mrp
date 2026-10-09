const ROL_LABELS: Record<string, string> = {
  ADMINISTRADOR: 'Administrador',
  PLANIFICADOR: 'Planificador',
  COMPRADOR: 'Comprador',
  ALMACENERO: 'Almacenero',
  JEFE_PRODUCCION: 'Jefe de producción',
  OPERADOR_DE_PLANTA: 'Operador de planta',
};

/** Etiqueta legible de un rol del backend; si no está mapeado, se humaniza el nombre. */
export function rolLabel(nombre: string): string {
  const known = ROL_LABELS[nombre];
  if (known) return known;
  const text = nombre.replace(/_/g, ' ').toLowerCase();
  return text.charAt(0).toUpperCase() + text.slice(1);
}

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


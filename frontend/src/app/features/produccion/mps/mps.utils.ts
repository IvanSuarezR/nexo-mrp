/**
 * Utilidades compartidas por la grilla MPS (HU-17) y la vista ATP (HU-18).
 *
 * El backend exige `anio >= 2026` y `semanaPeriodo` entre 1 y 53 (`MpsDtos`), por lo que las
 * opciones de los selectores se construyen a partir de estas constantes.
 */

export const ANIO_MINIMO = 2026;

/** Año por defecto de un período nuevo: el año actual, nunca anterior a 2026. */
export function anioPorDefecto(): number {
  return Math.max(ANIO_MINIMO, new Date().getFullYear());
}

/** Años seleccionables: desde 2026 hasta el año actual + 4. */
export function anioOpciones(): { value: number; label: string }[] {
  const ultimo = Math.max(ANIO_MINIMO, new Date().getFullYear() + 4);
  const total = ultimo - ANIO_MINIMO + 1;
  return Array.from({ length: total }, (_, i) => {
    const anio = ANIO_MINIMO + i;
    return { value: anio, label: String(anio) };
  });
}

/** Semanas ISO del año: 1 a 53. */
export const SEMANA_OPCIONES: { value: number; label: string }[] = Array.from(
  { length: 53 },
  (_, i) => ({ value: i + 1, label: `S${i + 1}` }),
);

/** Opciones del filtro de año, con la opción "todos". */
export function anioFiltroOpciones(): { value: number | null; label: string }[] {
  return [{ value: null, label: 'Todos los años' }, ...anioOpciones()];
}

/** Opciones del filtro de semana, con la opción "todas". */
export function semanaFiltroOpciones(): { value: number | null; label: string }[] {
  return [{ value: null, label: 'Todas' }, ...SEMANA_OPCIONES];
}

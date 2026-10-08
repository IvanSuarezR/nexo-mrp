/**
 * Funciones de utilidad para el cálculo y formateo de fechas del calendario
 * respetando la hora local (evita desfases UTC como el de Bolivia UTC-4).
 */

export function parsearFechaIso(iso: string): Date {
  const [anio, mes, dia] = iso.split('-').map(Number);
  // Hora 12:00 al mediodía para evitar cualquier salto de día por cambio de horario o zona
  return new Date(anio, mes - 1, dia, 12, 0, 0);
}

export function formatearFechaIso(fecha: Date): string {
  const anio = fecha.getFullYear();
  const mes = String(fecha.getMonth() + 1).padStart(2, '0');
  const dia = String(fecha.getDate()).padStart(2, '0');
  return `${anio}-${mes}-${dia}`;
}

export const MESES_ES = [
  'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
  'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'
];

export const DIAS_SEMANA_CORTO = ['Lun', 'Mar', 'Mié', 'Jue', 'Vie', 'Sáb', 'Dom'];

/**
 * Obtiene el nombre del día en español (ej: "Lun", "Mar") para una fecha ISO.
 */
export function obtenerNombreDiaSemana(fechaIso: string): string {
  const d = parsearFechaIso(fechaIso);
  // getDay(): 0 = Domingo, 1 = Lunes, ..., 6 = Sábado
  const dayIndex = (d.getDay() + 6) % 7; // 0 = Lunes, 6 = Domingo
  return DIAS_SEMANA_CORTO[dayIndex];
}

/**
 * Formatea un rango mensual en español. Ejemplo: "1 – 30 de noviembre de 2026"
 */
export function formatearRangoMes(anio: number, mes: number): string {
  const primerDia = 1;
  const ultimoDia = new Date(anio, mes, 0).getDate();
  const nombreMes = MESES_ES[mes - 1];
  return `${primerDia} – ${ultimoDia} de ${nombreMes} de ${anio}`;
}

/**
 * Formato dd/mm/aaaa para mostrar fechas en tablas
 */
export function formatearFechaVisual(fechaIso: string): string {
  const [anio, mes, dia] = fechaIso.split('-');
  return `${dia}/${mes}/${anio}`;
}

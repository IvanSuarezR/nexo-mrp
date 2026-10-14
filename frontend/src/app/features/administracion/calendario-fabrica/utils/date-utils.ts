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

export const MESES_ES_CAPITALIZADOS = [
  'Enero', 'Febrero', 'Marzo', 'Abril', 'Mayo', 'Junio',
  'Julio', 'Agosto', 'Septiembre', 'Octubre', 'Noviembre', 'Diciembre'
];

export const MESES_ES_CORTO = [
  'ene', 'feb', 'mar', 'abr', 'may', 'jun',
  'jul', 'ago', 'sep', 'oct', 'nov', 'dic'
];

export const DIAS_SEMANA_CORTO = ['Lun', 'Mar', 'Mié', 'Jue', 'Vie', 'Sáb', 'Dom'];

export const DIAS_SEMANA_COMPLETO = [
  'Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado', 'Domingo'
];

/**
 * Obtiene el nombre del día en español (ej: "Lun", "Mar") para una fecha ISO.
 */
export function obtenerNombreDiaSemana(fechaIso: string): string {
  const d = parsearFechaIso(fechaIso);
  const dayIndex = (d.getDay() + 6) % 7; // 0 = Lunes, 6 = Domingo
  return DIAS_SEMANA_CORTO[dayIndex];
}

/**
 * Obtiene el nombre completo del día en español (ej: "Lunes", "Martes").
 */
export function obtenerNombreDiaSemanaCompleto(fechaIso: string): string {
  const d = parsearFechaIso(fechaIso);
  const dayIndex = (d.getDay() + 6) % 7; // 0 = Lunes, 6 = Domingo
  return DIAS_SEMANA_COMPLETO[dayIndex];
}

/**
 * Formatea a día y mes abreviado (ej: "12 oct").
 */
export function formatearDiaMesCorto(fechaIso: string): string {
  const [_, mes, dia] = fechaIso.split('-').map(Number);
  const nombreMes = MESES_ES_CORTO[mes - 1] ?? '';
  return `${dia} ${nombreMes}`;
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

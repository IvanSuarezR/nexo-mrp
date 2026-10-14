import { describe, expect, it } from 'vitest';
import {
  formatearFechaIso,
  formatearFechaVisual,
  formatearRangoMes,
  obtenerNombreDiaSemana,
  parsearFechaIso,
} from './date-utils';

describe('date-utils', () => {
  it('debe parsear y formatear una fecha ISO sin desfase de zona horaria', () => {
    const iso = '2026-11-02';
    const fecha = parsearFechaIso(iso);
    expect(fecha.getFullYear()).toBe(2026);
    expect(fecha.getMonth() + 1).toBe(11);
    expect(fecha.getDate()).toBe(2);

    expect(formatearFechaIso(fecha)).toBe(iso);
  });

  it('debe devolver el día de la semana correcto en español', () => {
    // 2026-11-02 es Lunes
    expect(obtenerNombreDiaSemana('2026-11-02')).toBe('Lun');
    // 2026-11-08 es Domingo
    expect(obtenerNombreDiaSemana('2026-11-08')).toBe('Dom');
  });

  it('debe formatear el rango mensual correctamente', () => {
    const rango = formatearRangoMes(2026, 11);
    expect(rango).toBe('1 – 30 de noviembre de 2026');
  });

  it('debe formatear fecha visual en dd/mm/aaaa', () => {
    expect(formatearFechaVisual('2026-11-02')).toBe('02/11/2026');
  });
});

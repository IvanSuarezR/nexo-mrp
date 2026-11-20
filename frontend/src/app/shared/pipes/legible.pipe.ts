import { Pipe, PipeTransform } from '@angular/core';

const CON_TILDE: Record<string, string> = {
  EN_PRODUCCION: 'En producción',
  PRODUCCION: 'Producción',
  SIMULACION: 'Simulación',
  LEAD_TIME_VENCIDO: 'Plazo de entrega vencido',
  CRITICA: 'Crítica',
  EXCEPCION_MRP: 'Excepción MRP',
  ANOMALIA: 'Anomalía',
  RECEPCION_COMPRA: 'Recepción de compra',
  INVENTARIO_FISICO: 'Inventario físico',
};

/** Código interno en texto para las personas: PRODUCTO_TERMINADO → Producto terminado; las siglas quedan igual. */
@Pipe({ name: 'legible' })
export class LegiblePipe implements PipeTransform {
  transform(codigo: string | null | undefined): string {
    if (!codigo) return '';
    if (CON_TILDE[codigo]) return CON_TILDE[codigo];
    if (codigo.length <= 3) return codigo;
    const texto = codigo.replaceAll('_', ' ').toLowerCase();
    return texto.charAt(0).toUpperCase() + texto.slice(1);
  }
}

/** Para celdas y listas: el código en palabras, o un guion si está vacío. */
export function legible(codigo: unknown): string {
  if (codigo === null || codigo === undefined || codigo === '') return '-';
  return new LegiblePipe().transform(String(codigo));
}

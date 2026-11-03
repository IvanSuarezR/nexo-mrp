import { Pipe, PipeTransform } from '@angular/core';

const CON_TILDE: Record<string, string> = {
  EN_PRODUCCION: 'En producción',
  PRODUCCION: 'Producción',
  SIMULACION: 'Simulación',
  LEAD_TIME_VENCIDO: 'Plazo de entrega vencido',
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

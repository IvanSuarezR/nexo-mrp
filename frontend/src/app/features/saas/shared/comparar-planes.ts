import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { PlanSuscripcionResponse, nombrePlan } from '../data/saas.models';
import { compararPlanes, ordenarPlanes, precioPlan } from './planes-resumen';

/**
 * Comparación detallada de los planes: capacidad, módulos y lo que traen todos. Es el lugar para
 * quien quiere ver cada detalle; las tarjetas solo muestran lo que cambia de un plan a otro.
 */
@Component({
  selector: 'app-comparar-planes',
  standalone: true,
  imports: [DecimalPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="overflow-x-auto rounded-xl border border-line">
      <table class="w-full min-w-[640px] text-left text-meta">
        <caption class="sr-only">Comparación de los planes de NexoMRP</caption>
        <thead class="bg-subtle">
          <tr>
            <th scope="col" class="sticky left-0 bg-subtle px-3 py-2.5 text-meta font-semibold uppercase tracking-wider text-muted">
              Qué incluye
            </th>
            @for (plan of ordenados(); track plan.id) {
              <th scope="col" class="px-3 py-2.5 text-center" [class.bg-brand-soft]="plan.id === resaltar()">
                <span class="block text-sm font-bold text-ink">{{ nombre(plan.nombre) }}</span>
                <span class="block text-meta font-medium text-muted">
                  @if (plan.precioMensual) {
                    USD {{ precio(plan) | number: '1.0-2' }} / {{ periodicidad() === 'ANUAL' ? 'año' : 'mes' }}
                  } @else {
                    Prueba de 14 días
                  }
                </span>
              </th>
            }
          </tr>
        </thead>
        <tbody>
          @for (fila of filas(); track fila.grupo + fila.texto; let i = $index) {
            @if (i === 0 || filas()[i - 1].grupo !== fila.grupo) {
              <tr class="border-t border-line">
                <th scope="colgroup" [attr.colspan]="ordenados().length + 1"
                  class="bg-card px-3 pb-1 pt-3 text-meta font-bold uppercase tracking-wider text-muted">
                  {{ fila.grupo }}
                </th>
              </tr>
            }
            <tr class="border-t border-line">
              <th scope="row" class="sticky left-0 bg-card px-3 py-2 font-medium text-ink">{{ fila.texto }}</th>
              @for (valor of fila.valores; track $index; let j = $index) {
                <td class="px-3 py-2 text-center" [class.bg-brand-soft]="ordenados()[j].id === resaltar()">
                  @if (valor === true) {
                    <i class="pi pi-check text-emerald-600" aria-label="Incluido"></i>
                  } @else if (valor === false) {
                    <span class="text-muted" aria-label="No incluido">—</span>
                  } @else {
                    <span class="font-semibold text-ink">{{ valor }}</span>
                  }
                </td>
              }
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class CompararPlanes {
  readonly planes = input<PlanSuscripcionResponse[]>([]);
  readonly periodicidad = input<'MENSUAL' | 'ANUAL'>('MENSUAL');
  /** Plan a destacar (el elegido o el que se está viendo). */
  readonly resaltar = input<number | null>(null);

  protected readonly ordenados = computed(() => ordenarPlanes(this.planes()));
  protected readonly filas = computed(() => compararPlanes(this.planes()));
  protected readonly nombre = nombrePlan;

  protected precio(plan: PlanSuscripcionResponse): number {
    return precioPlan(plan, this.periodicidad());
  }
}

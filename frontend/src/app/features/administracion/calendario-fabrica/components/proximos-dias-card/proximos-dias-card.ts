import {
  ChangeDetectionStrategy,
  Component,
  input,
  output,
} from '@angular/core';
import { TooltipModule } from 'primeng/tooltip';
import { CalendarioResponse } from '../../models/calendario-fabrica.model';
import { formatearDiaMesCorto } from '../../utils/date-utils';

@Component({
  selector: 'app-proximos-dias-card',
  standalone: true,
  imports: [TooltipModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="bg-white rounded-xl border border-[#E2E8F0] p-4 shadow-xs space-y-3">
      <div class="flex items-center justify-between border-b border-[#E2E8F0] pb-2.5">
        <h3 class="text-sm font-bold text-[#0F172A] truncate">
          Próximos días especiales
        </h3>
        <i class="pi pi-calendar-plus text-slate-400 text-xs"></i>
      </div>

      <div class="space-y-2">
        @for (item of items(); track item.id) {
          <div
            class="flex items-start justify-between gap-2 p-2 rounded-lg border transition-colors hover:bg-slate-50/80"
            [class.border-rose-200]="!item.esLaborable"
            [class.bg-rose-50/30]="!item.esLaborable"
            [class.border-emerald-200]="item.esLaborable"
            [class.bg-emerald-50/30]="item.esLaborable">
            
            <div class="flex items-start gap-2.5 min-w-0">
              <!-- Día y Mes Abreviado (ej. 12 oct) -->
              <div
                class="px-2 py-1 rounded-md text-center shrink-0 font-mono text-xs font-bold leading-tight"
                [class.bg-rose-100]="!item.esLaborable"
                [class.text-rose-800]="!item.esLaborable"
                [class.bg-emerald-100]="item.esLaborable"
                [class.text-emerald-800]="item.esLaborable">
                {{ formatDiaMes(item.fecha) }}
              </div>

              <!-- Etiqueta y Motivo -->
              <div class="min-w-0">
                <div class="flex items-center gap-1.5 flex-wrap">
                  <span
                    class="text-[10px] font-semibold px-1.5 py-0.2 rounded-full uppercase"
                    [class.bg-rose-100]="!item.esLaborable"
                    [class.text-rose-700]="!item.esLaborable"
                    [class.bg-emerald-100]="item.esLaborable"
                    [class.text-emerald-700]="item.esLaborable">
                    {{ item.esLaborable ? 'Laborable especial' : 'No laborable' }}
                  </span>
                </div>
                <p
                  class="text-xs text-[#0F172A] font-medium truncate mt-0.5 max-w-[170px]"
                  [pTooltip]="item.motivoNoLaborable || 'Sin motivo'"
                  tooltipPosition="top">
                  {{ item.motivoNoLaborable || 'Laborable programado' }}
                </p>
              </div>
            </div>

            <!-- Acciones (según permisos) -->
            <div class="flex items-center gap-1 shrink-0 pt-0.5">
              @if (canEditar()) {
                <button
                  type="button"
                  (click)="onEditar.emit(item)"
                  pTooltip="Editar"
                  tooltipPosition="top"
                  aria-label="Editar excepción"
                  class="w-6 h-6 inline-flex items-center justify-center rounded text-blue-600 hover:bg-blue-50 transition cursor-pointer">
                  <i class="pi pi-pencil text-[11px]"></i>
                </button>
              }
              @if (canEliminar()) {
                <button
                  type="button"
                  (click)="onEliminar.emit(item)"
                  pTooltip="Eliminar"
                  tooltipPosition="top"
                  aria-label="Eliminar excepción"
                  class="w-6 h-6 inline-flex items-center justify-center rounded text-rose-600 hover:bg-rose-50 transition cursor-pointer">
                  <i class="pi pi-trash text-[11px]"></i>
                </button>
              }
            </div>

          </div>
        } @empty {
          <div class="py-6 text-center text-slate-400 space-y-1">
            <i class="pi pi-calendar text-2xl text-slate-300"></i>
            <p class="text-xs text-slate-500 font-medium">Sin días especiales próximos</p>
            <p class="text-[11px] text-slate-400">No hay excepciones en los próximos 90 días.</p>
          </div>
        }
      </div>
    </div>
  `,
})
export class ProximosDiasCard {
  readonly items = input.required<CalendarioResponse[]>();
  readonly canEditar = input<boolean>(false);
  readonly canEliminar = input<boolean>(false);

  readonly onEditar = output<CalendarioResponse>();
  readonly onEliminar = output<CalendarioResponse>();

  formatDiaMes(fechaIso: string): string {
    return formatearDiaMesCorto(fechaIso);
  }
}

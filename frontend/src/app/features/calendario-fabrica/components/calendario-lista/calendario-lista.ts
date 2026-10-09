import {
  ChangeDetectionStrategy,
  Component,
  input,
  output,
} from '@angular/core';
import { TableModule } from 'primeng/table';
import { TooltipModule } from 'primeng/tooltip';
import { CalendarioResponse } from '../../models/calendario-fabrica.model';
import {
  formatearFechaVisual,
  obtenerNombreDiaSemanaCompleto,
} from '../../utils/date-utils';

@Component({
  selector: 'app-calendario-lista',
  standalone: true,
  imports: [TableModule, TooltipModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="bg-white rounded-xl border border-[#E2E8F0] shadow-xs overflow-hidden">
      <p-table
        [value]="items()"
        [rowHover]="true"
        styleClass="p-datatable-sm w-full text-[0.8125rem]">
        
        <ng-template #header>
          <tr class="border-b border-[#E2E8F0] bg-[#F8FAFC] text-[0.6875rem] font-semibold text-[#64748B] uppercase tracking-wider">
            <th class="py-2.5 px-3.5 w-48 text-left">Fecha</th>
            <th class="py-2.5 px-3.5 w-40 text-left">Tipo</th>
            <th class="py-2.5 px-3.5 text-left">Motivo</th>
            <th class="py-2.5 px-3.5 w-24 text-center">Acciones</th>
          </tr>
        </ng-template>

        <ng-template #body let-item>
          <tr class="border-b border-slate-100 hover:bg-slate-50/80 transition-colors">
            
            <!-- Fecha (dd/MM/yyyy + día de la semana) -->
            <td class="py-2.5 px-3.5 font-mono text-xs font-semibold text-[#0F172A] whitespace-nowrap">
              {{ formatFechaCompleta(item.fecha) }}
            </td>

            <!-- Tipo (pill) -->
            <td class="py-2.5 px-3.5 whitespace-nowrap">
              @if (item.esLaborable) {
                <span class="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
                  <span class="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                  <span>Laborable especial</span>
                </span>
              } @else {
                <span class="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-rose-50 text-rose-700 border border-rose-200">
                  <span class="w-1.5 h-1.5 rounded-full bg-rose-500"></span>
                  <span>No laborable</span>
                </span>
              }
            </td>

            <!-- Motivo -->
            <td class="py-2.5 px-3.5 text-slate-700">
              <span [pTooltip]="item.motivoNoLaborable" tooltipPosition="top">
                {{ item.motivoNoLaborable || '—' }}
              </span>
            </td>

            <!-- Acciones -->
            <td class="py-2.5 px-3.5 text-center">
              <div class="flex items-center justify-center gap-1">
                @if (canEditar()) {
                  <button
                    type="button"
                    (click)="onEditar.emit(item)"
                    pTooltip="Editar día especial"
                    tooltipPosition="top"
                    aria-label="Editar"
                    class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-blue-600 hover:bg-blue-50 transition cursor-pointer">
                    <i class="pi pi-pencil text-xs"></i>
                  </button>
                }
                @if (canEliminar()) {
                  <button
                    type="button"
                    (click)="onEliminar.emit(item)"
                    pTooltip="Eliminar día especial"
                    tooltipPosition="top"
                    aria-label="Eliminar"
                    class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-rose-600 hover:bg-rose-50 transition cursor-pointer">
                    <i class="pi pi-trash text-xs"></i>
                  </button>
                }
              </div>
            </td>

          </tr>
        </ng-template>

        <ng-template #emptymessage>
          <tr>
            <td colspan="4" class="py-12 text-center text-[#64748B]">
              <div class="flex flex-col items-center justify-center space-y-1">
                <i class="pi pi-calendar-times text-2xl text-slate-300 mb-1"></i>
                <p class="font-medium text-slate-700">No hay días especiales en este mes</p>
                <p class="text-[11px] text-slate-400">Puedes registrar feriados o jornadas especiales desde el calendario.</p>
              </div>
            </td>
          </tr>
        </ng-template>

      </p-table>
    </div>
  `,
})
export class CalendarioLista {
  readonly items = input.required<CalendarioResponse[]>();
  readonly canEditar = input<boolean>(false);
  readonly canEliminar = input<boolean>(false);

  readonly onEditar = output<CalendarioResponse>();
  readonly onEliminar = output<CalendarioResponse>();

  formatFechaCompleta(fechaIso: string): string {
    const visual = formatearFechaVisual(fechaIso);
    const diaSemana = obtenerNombreDiaSemanaCompleto(fechaIso);
    return `${visual} (${diaSemana})`;
  }
}

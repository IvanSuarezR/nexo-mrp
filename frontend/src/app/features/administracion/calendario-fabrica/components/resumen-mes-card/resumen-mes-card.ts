import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { ResumenMes } from '../../models/calendario-fabrica.model';

@Component({
  selector: 'app-resumen-mes-card',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="bg-white rounded-xl border border-[#E2E8F0] p-4 shadow-xs space-y-3">
      <div class="flex items-center justify-between border-b border-[#E2E8F0] pb-2.5">
        <h3 class="text-sm font-bold text-[#0F172A] truncate">
          Resumen de {{ tituloMes() }}
        </h3>
        <i class="pi pi-chart-pie text-slate-400 text-xs"></i>
      </div>

      <div class="grid grid-cols-3 gap-2 text-center">
        <!-- Días Laborales -->
        <div class="p-2.5 rounded-lg bg-emerald-50/60 border border-emerald-100 flex flex-col justify-between">
          <span class="text-[11px] font-medium text-emerald-800 leading-tight">Laborales</span>
          <span class="text-xl font-bold text-emerald-700 mt-1 font-mono">
            {{ resumen().diasLaborales }}
          </span>
        </div>

        <!-- Días No Laborables -->
        <div class="p-2.5 rounded-lg bg-rose-50/60 border border-rose-100 flex flex-col justify-between">
          <span class="text-[11px] font-medium text-rose-800 leading-tight">No laborales</span>
          <span class="text-xl font-bold text-[#DC2626] mt-1 font-mono">
            {{ resumen().diasNoLaborables }}
          </span>
        </div>

        <!-- Fines de semana -->
        <div class="p-2.5 rounded-lg bg-slate-50 border border-slate-200 flex flex-col justify-between">
          <span class="text-[11px] font-medium text-[#64748B] leading-tight">Fines de semana</span>
          <span class="text-xl font-bold text-[#64748B] mt-1 font-mono">
            {{ resumen().finesDeSemana }}
          </span>
        </div>
      </div>
    </div>
  `,
})
export class ResumenMesCard {
  readonly tituloMes = input.required<string>();
  readonly resumen = input.required<ResumenMes>();
}

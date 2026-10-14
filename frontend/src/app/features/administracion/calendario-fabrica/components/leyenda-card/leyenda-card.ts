import { ChangeDetectionStrategy, Component } from '@angular/core';

@Component({
  selector: 'app-leyenda-card',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="bg-white rounded-xl border border-[#E2E8F0] p-4 shadow-xs space-y-3">
      <div class="flex items-center justify-between border-b border-[#E2E8F0] pb-2.5">
        <h3 class="text-sm font-bold text-[#0F172A]">
          Leyenda
        </h3>
        <i class="pi pi-info-circle text-slate-400 text-xs"></i>
      </div>

      <div class="space-y-2 text-xs">
        <!-- Laborable normal -->
        <div class="flex items-center gap-2.5">
          <span class="w-3 h-3 rounded-full bg-emerald-500 shrink-0"></span>
          <span class="text-[#0F172A] font-medium">Laborable</span>
        </div>

        <!-- No laborable -->
        <div class="flex items-center gap-2.5">
          <span class="w-3 h-3 rounded-full bg-[#DC2626] shrink-0"></span>
          <span class="text-[#0F172A] font-medium">No laborable</span>
        </div>

        <!-- Fin de semana -->
        <div class="flex items-center gap-2.5">
          <span class="w-3 h-3 rounded-full bg-slate-400 shrink-0"></span>
          <span class="text-[#0F172A] font-medium">Fin de semana (Descanso)</span>
        </div>

        <!-- Laborable especial -->
        <div class="flex items-center gap-2.5">
          <span class="w-3 h-3 rounded-full bg-emerald-500 ring-2 ring-emerald-300 shrink-0"></span>
          <span class="text-[#0F172A] font-medium">Laborable especial</span>
        </div>
      </div>
    </div>
  `,
})
export class LeyendaCard {}

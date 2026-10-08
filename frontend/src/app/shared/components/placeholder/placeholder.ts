import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';

@Component({
  selector: 'app-placeholder-feature',
  standalone: true,
  template: `
    <div class="p-8 text-slate-800 max-w-5xl mx-auto space-y-4">
      <div class="bg-white rounded-2xl p-6 border border-slate-200/80 shadow-xs">
        <div class="flex items-center gap-2 mb-2">
          <span class="text-[10px] font-bold text-blue-600 bg-blue-50 px-2 py-0.5 rounded uppercase tracking-wider">
            Módulo NexoMRP
          </span>
        </div>
        <h1 class="text-2xl font-black text-[#0C2340] tracking-tight">{{ title }}</h1>
        <p class="text-xs text-slate-500 mt-1">{{ description }}</p>
        <div class="mt-6 p-4 rounded-xl bg-blue-50/60 border border-blue-200/60 text-blue-900 text-xs flex items-center gap-3">
          <span class="w-2.5 h-2.5 rounded-full bg-blue-600 animate-pulse shrink-0"></span>
          <span>Este módulo se encuentra configurado en la arquitectura RBAC y listo para su desarrollo de negocio.</span>
        </div>
      </div>
    </div>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PlaceholderFeature {
  private readonly route = inject(ActivatedRoute);
  protected readonly title = this.route.snapshot.data['title'] ?? 'Módulo del Sistema';
  protected readonly description = this.route.snapshot.data['description'] ?? 'Vista en construcción.';
}

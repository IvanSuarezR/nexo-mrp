import { ChangeDetectionStrategy, Component } from '@angular/core';

@Component({
  selector: 'app-ejecucion-mrp',
  standalone: true,
  template: `
    <section class="p-6">
      <h1 class="text-2xl font-semibold text-slate-900">Ejecución del MRP</h1>
      <p class="text-slate-500 mt-1">HU-19 · en construcción</p>
    </section>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EjecucionMrpPage {}

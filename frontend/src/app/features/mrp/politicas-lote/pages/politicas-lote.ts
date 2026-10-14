import { ChangeDetectionStrategy, Component } from '@angular/core';

@Component({
  selector: 'app-politicas-lote',
  standalone: true,
  template: `
    <section class="p-6">
      <h1 class="text-2xl font-semibold text-slate-900">Políticas de lote</h1>
      <p class="text-slate-500 mt-1">HU-20 · en construcción</p>
    </section>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PoliticasLotePage {}

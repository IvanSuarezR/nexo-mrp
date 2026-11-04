import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { ModuloRespaldo } from '../services/respaldos.service';

/** Casillas de módulos con lo que guarda cada uno, para no adivinar qué incluye un respaldo. */
@Component({
  selector: 'app-selector-modulos',
  host: { class: 'block' },
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="grid gap-2 sm:grid-cols-2" role="group" [attr.aria-label]="etiqueta()">
      @for (m of modulos(); track m.codigo) {
        <label
          class="flex cursor-pointer items-start gap-2 rounded-lg border p-2.5"
          [class]="elegidos().has(m.codigo) ? 'border-brand bg-brand-soft' : 'border-line hover:bg-subtle'">
          <input type="checkbox" class="mt-0.5 h-4 w-4 shrink-0" [checked]="elegidos().has(m.codigo)" (change)="alternar.emit(m.codigo)" />
          <span class="min-w-0">
            <span class="block text-meta font-semibold text-ink">{{ m.nombre }}</span>
            @if (m.descripcion) {
              <span class="block text-meta text-muted">{{ m.descripcion }}</span>
            }
          </span>
        </label>
      }
    </div>
  `,
})
export class SelectorModulos {
  readonly modulos = input.required<ModuloRespaldo[]>();
  readonly elegidos = input.required<ReadonlySet<string>>();
  readonly etiqueta = input('Módulos');
  readonly alternar = output<string>();
}

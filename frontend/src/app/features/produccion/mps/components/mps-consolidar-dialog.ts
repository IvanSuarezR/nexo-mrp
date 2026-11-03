import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DialogModule } from 'primeng/dialog';
import { ConsolidarRequest } from '../models/mps.models';

@Component({
  selector: 'app-mps-consolidar-dialog',
  standalone: true,
  imports: [CommonModule, FormsModule, DialogModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog
      [visible]="visible()"
      (visibleChange)="onVisibleChange($event)"
      [modal]="true"
      [dismissableMask]="true"
      [closeOnEscape]="true"
      [draggable]="false"
      [resizable]="false"
      [style]="{ width: '34rem', maxWidth: '95vw' }"
      header="Consolidar pedidos firmes">

      <div class="space-y-4 pt-1">
        <p class="text-xs text-muted leading-relaxed">
          Los pedidos <strong>CONFIRMADO</strong> del rango de fechas comprometidas se agregan por
          artículo y semana ISO como demanda del MPS. Si dejas el rango vacío se usa el horizonte
          configurado (12 semanas desde la semana actual).
        </p>

        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label for="consolidar-desde" class="block text-xs font-semibold text-ink mb-1">
              Desde (comprometido)
            </label>
            <input
              type="date"
              id="consolidar-desde"
              [ngModel]="desde()"
              (ngModelChange)="desde.set($event)"
              class="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink focus:outline-none focus:ring-2 focus:ring-brand/20 focus:border-brand focus:bg-white transition-all"
            />
          </div>
          <div>
            <label for="consolidar-hasta" class="block text-xs font-semibold text-ink mb-1">
              Hasta (comprometido)
            </label>
            <input
              type="date"
              id="consolidar-hasta"
              [ngModel]="hasta()"
              (ngModelChange)="hasta.set($event)"
              class="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink focus:outline-none focus:ring-2 focus:ring-brand/20 focus:border-brand focus:bg-white transition-all"
            />
          </div>
        </div>

        @if (rangoInvalido()) {
          <p class="text-meta text-red-600 flex items-center gap-1.5">
            <i class="pi pi-exclamation-circle"></i>
            <span>La fecha 'desde' no puede ser posterior a la fecha 'hasta'.</span>
          </p>
        }

        <div class="flex items-center justify-end gap-2 pt-3 border-t border-line">
          <button
            type="button"
            (click)="cerrar()"
            [disabled]="consolidando()"
            class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg transition-colors cursor-pointer">
            Cancelar
          </button>
          <button
            type="button"
            (click)="consolidar()"
            [disabled]="consolidando() || rangoInvalido()"
            class="inline-flex items-center gap-1.5 px-4 py-2 bg-brand hover:bg-brand-strong disabled:opacity-50 text-brand-contrast rounded-lg text-xs font-semibold shadow-xs transition-all cursor-pointer">
            @if (consolidando()) {
              <i class="pi pi-spinner animate-spin text-xs"></i>
              <span>Consolidando...</span>
            } @else {
              <i class="pi pi-sitemap text-xs"></i>
              <span>Consolidar</span>
            }
          </button>
        </div>
      </div>
    </p-dialog>
  `,
})
export class MpsConsolidarDialog {
  readonly visible = input<boolean>(false);
  readonly consolidando = input<boolean>(false);

  readonly visibleChange = output<boolean>();
  readonly confirmar = output<ConsolidarRequest>();

  readonly desde = signal<string>('');
  readonly hasta = signal<string>('');

  readonly rangoInvalido = () =>
    Boolean(this.desde()) && Boolean(this.hasta()) && this.desde() > this.hasta();

  onVisibleChange(v: boolean): void {
    if (!v) {
      this.desde.set('');
      this.hasta.set('');
    }
    this.visibleChange.emit(v);
  }

  cerrar(): void {
    this.desde.set('');
    this.hasta.set('');
    this.visibleChange.emit(false);
  }

  consolidar(): void {
    if (this.rangoInvalido()) return;
    this.confirmar.emit({
      desde: this.desde() || null,
      hasta: this.hasta() || null,
    });
  }
}

import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { ArticulosService } from '../services/articulos.service';

@Component({
  selector: 'app-calcular-abc-dialog',
  standalone: true,
  imports: [CommonModule, DialogModule],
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
      [style]="{ width: '28rem', maxWidth: '95vw' }"
      header="Calcular clasificación ABC">

      <div class="space-y-4 pt-1">
        
        <!-- Icono y Explicación -->
        <div class="flex items-start gap-3.5 p-3.5 bg-blue-50/70 border border-blue-200/80 rounded-xl">
          <div class="w-10 h-10 rounded-lg bg-blue-100 flex items-center justify-center text-blue-600 shrink-0">
            <i class="pi pi-cog text-xl animate-spin-slow"></i>
          </div>
          <div class="space-y-1.5 text-xs text-blue-950">
            <h4 class="font-bold text-[#0F172A] text-sm">Recálculo automático</h4>
            <p class="leading-relaxed text-[#334155]">
              Se recalculará la clase ABC de todos los artículos activos según su consumo anual
              (<strong>A: 80 %</strong>, <strong>B: 15 %</strong>, <strong>C: 5 %</strong>).
            </p>
            <p class="text-[11px] text-[#64748B]">
              Los artículos con clase manual no se modificarán.
            </p>
          </div>
        </div>

        <!-- Error si ocurre -->
        @if (errorMsg()) {
          <div class="p-2.5 bg-red-50 border border-red-200 text-red-700 rounded-lg text-xs">
            {{ errorMsg() }}
          </div>
        }

        <!-- Botones de Acción -->
        <div class="flex items-center justify-end gap-2 pt-3 border-t border-[#E2E8F0]">
          <button
            type="button"
            (click)="cerrar()"
            [disabled]="loading()"
            class="px-3.5 py-2 text-xs font-semibold text-[#64748B] hover:text-[#0F172A] hover:bg-slate-100 rounded-lg transition-colors cursor-pointer">
            Cancelar
          </button>
          <button
            type="button"
            (click)="ejecutarCalculo()"
            [disabled]="loading()"
            class="inline-flex items-center gap-1.5 px-4 py-2 bg-[#2563EB] hover:bg-[#1D4ED8] disabled:opacity-50 text-white rounded-lg text-xs font-semibold shadow-xs transition-all cursor-pointer">
            @if (loading()) {
              <i class="pi pi-spinner animate-spin text-xs"></i>
              <span>Calculando...</span>
            } @else {
              <i class="pi pi-check text-xs"></i>
              <span>Calcular</span>
            }
          </button>
        </div>

      </div>

    </p-dialog>
  `,
})
export class CalcularAbcDialog {
  private readonly articulosService = inject(ArticulosService);
  private readonly messageService = inject(MessageService);

  readonly visible = input<boolean>(false);
  readonly visibleChange = output<boolean>();
  readonly calculado = output<void>();

  readonly loading = signal<boolean>(false);
  readonly errorMsg = signal<string | null>(null);

  onVisibleChange(v: boolean): void {
    if (!this.loading()) {
      this.visibleChange.emit(v);
    }
  }

  cerrar(): void {
    if (!this.loading()) {
      this.visibleChange.emit(false);
    }
  }

  ejecutarCalculo(): void {
    this.loading.set(true);
    this.errorMsg.set(null);

    this.articulosService.calcularAbc().subscribe({
      next: () => {
        this.loading.set(false);
        this.messageService.add({
          severity: 'success',
          summary: 'Clasificación ABC recalculada',
          detail: 'Se actualizaron las clases de los artículos activos',
        });
        this.calculado.emit();
        this.cerrar();
      },
      error: (err) => {
        this.loading.set(false);
        const msg = err.error?.message ?? err.error?.detail ?? 'No se pudo recalcular la clasificación ABC.';
        this.errorMsg.set(msg);
      },
    });
  }
}

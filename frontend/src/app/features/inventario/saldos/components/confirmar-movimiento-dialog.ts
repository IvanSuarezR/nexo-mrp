import { CommonModule, DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  input,
  output,
} from '@angular/core';
import { DialogModule } from 'primeng/dialog';

export interface ConfirmarMovimientoData {
  tipo: 'SALIDA' | 'AJUSTE_NEGATIVO';
  cantidad: number;
  unidad: string;
  codigoArticulo: string;
  nombreAlmacen: string;
  saldoActual: number;
  saldoResultante: number;
}

@Component({
  selector: 'app-confirmar-movimiento-dialog',
  standalone: true,
  imports: [CommonModule, DialogModule, DecimalPipe],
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
      styleClass="w-full max-w-md mx-4 !rounded-2xl overflow-hidden shadow-2xl"
      header="Confirmar movimiento de salida"
    >
      <div class="space-y-4 pt-1">
        <!-- Icono de advertencia semántica -->
        <div class="flex items-start gap-3 p-3.5 bg-amber-50 border border-amber-200/80 rounded-xl text-amber-900">
          <div class="w-8 h-8 rounded-full bg-amber-100 flex items-center justify-center shrink-0 text-amber-600 mt-0.5">
            <i class="pi pi-exclamation-triangle text-base"></i>
          </div>
          <div class="text-xs leading-relaxed">
            @if (data(); as d) {
              <p>
                Vas a registrar una
                <strong class="font-bold text-amber-950">
                  {{ d.tipo === 'SALIDA' ? 'salida' : 'ajuste negativo' }}
                </strong>
                de
                <strong class="font-mono font-bold text-amber-950">
                  {{ d.cantidad | number:'1.2-2' }} {{ d.unidad || 'un' }}
                </strong>
                del artículo
                <strong class="font-mono font-bold text-amber-950">
                  {{ d.codigoArticulo }}
                </strong>
                en el almacén
                <strong class="font-bold text-amber-950">
                  {{ d.nombreAlmacen }}
                </strong>.
              </p>
              <div class="mt-2.5 pt-2 border-t border-amber-200/60 flex items-center justify-between text-[11px]">
                <span class="text-amber-800">Saldo proyectado:</span>
                <span class="font-mono font-bold text-amber-950">
                  {{ d.saldoResultante | number:'1.2-2' }} {{ d.unidad || 'un' }}
                </span>
              </div>
            }
          </div>
        </div>

        <p class="text-xs text-[#64748B]">
          Esta acción descontará las existencias de inmediato y quedará auditada con tu usuario. ¿Deseas continuar?
        </p>

        <!-- Botones de Acción -->
        <div class="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
          <button
            type="button"
            (click)="cancelar.emit()"
            class="px-3.5 py-2 text-xs font-semibold text-[#64748B] hover:text-[#0F172A] hover:bg-slate-100 rounded-lg transition-colors cursor-pointer"
          >
            Cancelar
          </button>
          <button
            type="button"
            (click)="confirmar.emit()"
            class="px-4 py-2 text-xs font-semibold text-white bg-red-600 hover:bg-red-700 active:scale-98 rounded-lg shadow-xs transition-all cursor-pointer"
          >
            Confirmar movimiento
          </button>
        </div>
      </div>
    </p-dialog>
  `,
})
export class ConfirmarMovimientoDialog {
  readonly visible = input<boolean>(false);
  readonly data = input<ConfirmarMovimientoData | null>(null);

  readonly visibleChange = output<boolean>();
  readonly confirmar = output<void>();
  readonly cancelar = output<void>();

  onVisibleChange(val: boolean): void {
    this.visibleChange.emit(val);
    if (!val) {
      this.cancelar.emit();
    }
  }
}

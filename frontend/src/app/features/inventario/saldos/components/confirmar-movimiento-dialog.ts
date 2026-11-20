import { CommonModule, DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  input,
  output,
} from '@angular/core';
import { DialogModule } from 'primeng/dialog';
import { SalidaFefoPreviewResponse } from '@shared/models/lote.model';

export interface ConfirmarMovimientoData {
  tipo: 'SALIDA' | 'AJUSTE_NEGATIVO';
  cantidad: number;
  unidad: string;
  codigoArticulo: string;
  nombreAlmacen: string;
  saldoActual: number;
  saldoResultante: number;
  fefoActivo?: boolean;
  previewFefo?: SalidaFefoPreviewResponse | null;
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
      styleClass="w-full max-w-xl mx-4 !rounded-2xl overflow-hidden shadow-2xl"
      header="Confirmar movimiento de salida"
    >
      <div class="space-y-4 pt-1">
        <!-- Resumen General -->
        <div class="flex items-start gap-3 p-3.5 bg-amber-50 border border-amber-200/80 rounded-xl text-amber-900">
          <div class="w-8 h-8 rounded-full bg-amber-100 flex items-center justify-center shrink-0 text-amber-600 mt-0.5">
            <i class="pi pi-exclamation-triangle text-base"></i>
          </div>
          <div class="text-xs leading-relaxed flex-1">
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

        <!-- Detalle de Asignación FEFO (si aplica) -->
        @if (data()?.fefoActivo) {
          @if (data()?.previewFefo; as prev) {
            <div class="space-y-2 border border-slate-200 rounded-xl p-3 bg-slate-50/50">
              <div class="flex items-center justify-between">
                <span class="text-xs font-bold text-slate-800 flex items-center gap-1.5">
                  <i class="pi pi-list text-primary text-xs"></i>
                  Vista previa de asignación FEFO
                </span>
                @if (prev.suficiente) {
                  <span class="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
                    <i class="pi pi-check text-[10px]"></i> Coincidencia exacta
                  </span>
                } @else {
                  <span class="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-red-50 text-red-700 border border-red-200">
                    <i class="pi pi-times text-[10px]"></i> Saldo insuficiente
                  </span>
                }
              </div>

              <!-- Alerta de Saldo Insuficiente -->
              @if (!prev.suficiente) {
                <div class="p-2.5 bg-red-50 border border-red-200 rounded-lg text-xs text-red-800 flex items-start gap-2">
                  <i class="pi pi-exclamation-circle text-red-600 mt-0.5"></i>
                  <div>
                    <p class="font-semibold">Existencias aptas insuficientes</p>
                    <p class="text-[11px] text-red-700 mt-0.5">
                      Se solicitaron {{ prev.cantidadSolicitada | number:'1.2-2' }} {{ data()?.unidad || 'un' }}, pero solo se cubren {{ prev.cantidadTotalAsignada | number:'1.2-2' }} {{ data()?.unidad || 'un' }}. No es posible confirmar esta salida sin disponibilidad completa.
                    </p>
                  </div>
                </div>
              }

              <!-- Tabla de Lotes -->
              <div class="overflow-x-auto rounded-lg border border-slate-200 bg-white">
                <table class="w-full text-left text-xs text-slate-600">
                  <thead class="bg-slate-100 text-slate-700 uppercase font-bold text-[10px] tracking-wider border-b border-slate-200">
                    <tr>
                      <th class="py-2 px-2.5">Lote</th>
                      <th class="py-2 px-2.5">Vencimiento</th>
                      <th class="py-2 px-2.5">Estado</th>
                      <th class="py-2 px-2.5 text-right">Disponible</th>
                      <th class="py-2 px-2.5 text-right">A Retirar</th>
                    </tr>
                  </thead>
                  <tbody class="divide-y divide-slate-100 text-[11px]">
                    @for (item of prev.asignaciones; track item.idLote) {
                      <tr class="hover:bg-slate-50/80 transition-colors">
                        <td class="py-2 px-2.5 font-mono font-semibold text-slate-900">
                          {{ item.numeroLote }}
                        </td>
                        <td class="py-2 px-2.5">
                          @if (item.fechaVencimiento) {
                            <span class="font-mono text-slate-700">{{ item.fechaVencimiento }}</span>
                          } @else {
                            <span class="text-slate-400 italic text-[10px]">Sin vencimiento</span>
                          }
                        </td>
                        <td class="py-2 px-2.5">
                          <span
                            class="px-1.5 py-0.5 rounded text-[10px] font-bold uppercase tracking-wider"
                            [ngClass]="{
                              'bg-emerald-100 text-emerald-800': item.estadoLote === 'ACTIVO',
                              'bg-amber-100 text-amber-800': item.estadoLote === 'CUARENTENA',
                              'bg-red-100 text-red-800': item.estadoLote === 'VENCIDO' || item.estadoLote === 'AGOTADO'
                            }"
                          >
                            {{ item.estadoLote }}
                          </span>
                        </td>
                        <td class="py-2 px-2.5 text-right font-mono text-slate-600">
                          {{ item.saldoDisponibleLote | number:'1.2-2' }}
                        </td>
                        <td class="py-2 px-2.5 text-right font-mono font-bold text-red-600">
                          {{ item.cantidadAExtraer | number:'1.2-2' }}
                        </td>
                      </tr>
                    } @empty {
                      <tr>
                        <td colspan="5" class="py-4 text-center text-slate-400 text-xs italic">
                          No se encontraron lotes aptos ni con existencias para este artículo.
                        </td>
                      </tr>
                    }
                  </tbody>
                  <tfoot class="bg-slate-50 font-semibold text-slate-700 border-t border-slate-200 text-[11px]">
                    <tr>
                      <td colspan="4" class="py-2 px-2.5 text-right font-bold text-slate-800">
                        Total asignado:
                      </td>
                      <td class="py-2 px-2.5 text-right font-mono font-bold text-red-700">
                        {{ prev.cantidadTotalAsignada | number:'1.2-2' }} {{ data()?.unidad || 'un' }}
                      </td>
                    </tr>
                  </tfoot>
                </table>
              </div>
            </div>
          }
        }

        <p class="text-xs text-muted">
          Esta acción descontará las existencias de inmediato y quedará auditada con tu usuario. ¿Deseas continuar?
        </p>

        <!-- Botones de Acción -->
        <div class="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
          <button
            type="button"
            (click)="cancelar.emit()"
            class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg transition-colors cursor-pointer"
          >
            Cancelar
          </button>
          <button
            type="button"
            (click)="confirmar.emit()"
            [disabled]="puedeConfirmar()"
            [class.opacity-50]="puedeConfirmar()"
            [class.cursor-not-allowed]="puedeConfirmar()"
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

  puedeConfirmar(): boolean {
    const d = this.data();
    if (!d) return true;
    if (d.fefoActivo) {
      if (!d.previewFefo) return true;
      return !d.previewFefo.suficiente;
    }
    return false;
  }

  onVisibleChange(val: boolean): void {
    this.visibleChange.emit(val);
    if (!val) {
      this.cancelar.emit();
    }
  }
}

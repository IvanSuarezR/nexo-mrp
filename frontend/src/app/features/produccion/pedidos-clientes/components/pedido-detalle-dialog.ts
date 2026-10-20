import { CommonModule, DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { DialogModule } from 'primeng/dialog';
import { ESTADO_PEDIDO_LABELS, PedidoResponse } from '../models/pedido.models';

@Component({
  selector: 'app-pedido-detalle-dialog',
  standalone: true,
  imports: [CommonModule, DatePipe, DecimalPipe, DialogModule],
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
      [style]="{ width: '48rem', maxWidth: '95vw' }"
      header="Detalle del pedido">

      @if (pedido(); as p) {
        <div class="space-y-4 pt-1">
          <div class="flex items-start justify-between gap-3">
            <div>
              <div class="flex items-center gap-2">
                <h3 class="text-base font-bold text-[#0F172A] font-mono leading-tight">
                  {{ p.codigoPedido }}
                </h3>
                <span
                  class="inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-semibold border"
                  [class]="estadoClase()">
                  {{ estadoLabel() }}
                </span>
              </div>
              <p class="text-xs text-[#0F172A] mt-1 font-semibold">{{ p.cliente }}</p>
            </div>
            <p class="text-[11px] text-[#64748B] font-mono shrink-0">#{{ p.id }}</p>
          </div>

          <dl class="grid grid-cols-1 sm:grid-cols-2 gap-x-4 gap-y-3 text-xs">
            <div>
              <dt class="text-[11px] font-semibold text-[#64748B] uppercase tracking-wide">Fecha de emisión</dt>
              <dd class="text-[#0F172A] mt-0.5 font-mono">{{ p.fechaEmision | date: 'dd/MM/yyyy' }}</dd>
            </div>
            <div>
              <dt class="text-[11px] font-semibold text-[#64748B] uppercase tracking-wide">Fecha comprometida</dt>
              <dd class="text-[#0F172A] mt-0.5 font-mono">{{ p.fechaComprometida | date: 'dd/MM/yyyy' }}</dd>
            </div>
          </dl>

          <div class="rounded-xl border border-[#E2E8F0] overflow-hidden">
            <div class="overflow-x-auto">
              <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[560px]">
                <thead>
                  <tr class="border-b border-[#E2E8F0] bg-[#F8FAFC] text-[0.6875rem] font-semibold text-[#64748B] uppercase tracking-wider">
                    <th class="py-2.5 px-3.5 min-w-[260px]">Artículo</th>
                    <th class="py-2.5 px-3.5 w-20 text-center">Unidad</th>
                    <th class="py-2.5 px-3.5 w-32 text-right">Cantidad</th>
                  </tr>
                </thead>
                <tbody class="divide-y divide-slate-100">
                  @for (l of p.lineas; track l.id) {
                    <tr class="hover:bg-slate-50/70 transition-colors">
                      <td class="py-2.5 px-3.5">
                        <span class="font-mono text-xs font-semibold text-[#2563EB]">{{ l.codigoArticulo }}</span>
                        <span class="text-xs text-[#0F172A] ml-2">{{ l.descripcionArticulo }}</span>
                      </td>
                      <td class="py-2.5 px-3.5 text-center text-xs text-[#64748B]">{{ l.unidadMedida || '—' }}</td>
                      <td class="py-2.5 px-3.5 text-right text-xs font-mono text-[#0F172A]">
                        {{ l.cantidad | number: '1.2-4' }}
                      </td>
                    </tr>
                  } @empty {
                    <tr>
                      <td colspan="3" class="py-8 text-center text-xs text-[#64748B]">
                        Este pedido no tiene líneas registradas.
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </div>

          <div class="flex items-center justify-end pt-3 border-t border-[#E2E8F0]">
            <button
              type="button"
              (click)="cerrar()"
              class="px-3.5 py-2 text-xs font-semibold text-[#64748B] hover:text-[#0F172A] hover:bg-slate-100 rounded-lg transition-colors cursor-pointer">
              Cerrar
            </button>
          </div>
        </div>
      }
    </p-dialog>
  `,
})
export class PedidoDetalleDialog {
  readonly visible = input<boolean>(false);
  readonly pedido = input<PedidoResponse | null>(null);

  readonly visibleChange = output<boolean>();

  readonly estadoLabel = computed(() => {
    const p = this.pedido();
    return p ? ESTADO_PEDIDO_LABELS[p.estado].label : '';
  });

  readonly estadoClase = computed(() => {
    const p = this.pedido();
    return p ? ESTADO_PEDIDO_LABELS[p.estado].badgeClass : '';
  });

  onVisibleChange(v: boolean): void {
    this.visibleChange.emit(v);
  }

  cerrar(): void {
    this.visibleChange.emit(false);
  }
}

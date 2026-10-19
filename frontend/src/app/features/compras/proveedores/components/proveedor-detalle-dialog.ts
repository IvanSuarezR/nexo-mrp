import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { DialogModule } from 'primeng/dialog';
import { ProveedorResponse } from '../models/proveedor.models';

@Component({
  selector: 'app-proveedor-detalle-dialog',
  standalone: true,
  imports: [DialogModule],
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
      [style]="{ width: '36rem', maxWidth: '95vw' }"
      header="Detalle del proveedor">

      @if (proveedor(); as p) {
        <div class="space-y-4 pt-1">
          <div class="flex items-start justify-between gap-3">
            <div>
              <h3 class="text-base font-bold text-[#0F172A] leading-tight">{{ p.razonSocial }}</h3>
              <p class="text-[11px] text-[#64748B] font-mono mt-0.5">#{{ p.id }}</p>
            </div>
            @if (p.activo) {
              <span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200 shrink-0">
                <span class="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                <span>Activo</span>
              </span>
            } @else {
              <span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-slate-100 text-slate-600 border border-slate-200 shrink-0">
                <span class="w-1.5 h-1.5 rounded-full bg-slate-400"></span>
                <span>Inactivo</span>
              </span>
            }
          </div>

          <dl class="grid grid-cols-1 sm:grid-cols-2 gap-x-4 gap-y-3 text-xs">
            <div>
              <dt class="text-[11px] font-semibold text-[#64748B] uppercase tracking-wide">Contacto</dt>
              <dd class="text-[#0F172A] mt-0.5">{{ p.contacto || '—' }}</dd>
            </div>
            <div>
              <dt class="text-[11px] font-semibold text-[#64748B] uppercase tracking-wide">Teléfono</dt>
              <dd class="text-[#0F172A] mt-0.5 font-mono">{{ p.telefono || '—' }}</dd>
            </div>
            <div class="sm:col-span-2">
              <dt class="text-[11px] font-semibold text-[#64748B] uppercase tracking-wide">Email</dt>
              <dd class="text-[#0F172A] mt-0.5">{{ p.email || '—' }}</dd>
            </div>
            <div>
              <dt class="text-[11px] font-semibold text-[#64748B] uppercase tracking-wide">Tiempo de entrega</dt>
              <dd class="text-[#0F172A] mt-0.5 font-mono">
                {{ p.leadTimeDias !== null ? p.leadTimeDias + ' días' : '—' }}
              </dd>
            </div>
          </dl>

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
export class ProveedorDetalleDialog {
  readonly visible = input<boolean>(false);
  readonly proveedor = input<ProveedorResponse | null>(null);

  readonly visibleChange = output<boolean>();

  onVisibleChange(v: boolean): void {
    this.visibleChange.emit(v);
  }

  cerrar(): void {
    this.visibleChange.emit(false);
  }
}

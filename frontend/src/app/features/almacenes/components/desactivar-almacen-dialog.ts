import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { Router } from '@angular/router';
import { DialogModule } from 'primeng/dialog';
import { Almacen } from '../../../shared/models/almacen.model';
import { AlmacenesService } from '../services/almacenes.service';

export type ModoConfirmacionAlmacen = 'DESACTIVAR' | 'REACTIVAR';

@Component({
  selector: 'app-desactivar-almacen-dialog',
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
      styleClass="w-full max-w-md mx-4 !rounded-2xl overflow-hidden shadow-2xl"
      [header]="tituloModal()"
    >
      <div class="space-y-4 pt-1">
        
        <!-- ESTADO: ERROR 409 STOCK DISPONIBLE (Bloqueo informativo) -->
        @if (errorStockDisponible()) {
          <div class="p-3.5 bg-red-50 border border-red-200 rounded-xl space-y-2 text-red-900">
            <div class="flex items-center gap-2 font-semibold text-xs text-red-800">
              <i class="pi pi-exclamation-triangle text-red-600 text-sm"></i>
              <span>No se puede desactivar el almacén</span>
            </div>
            <p class="text-xs leading-relaxed text-red-700">
              No se puede desactivar: el almacén tiene stock disponible. Traslada o ajusta el stock antes de desactivarlo.
            </p>
          </div>

          <div class="flex flex-col sm:flex-row items-center justify-end gap-2 pt-2 border-t border-slate-100">
            @if (canConsultarInventario() && almacen()) {
              <button
                type="button"
                (click)="irASaldosAlmacen()"
                class="w-full sm:w-auto px-3.5 py-2 text-xs font-semibold text-[#2563EB] hover:text-[#1D4ED8] hover:bg-blue-50 border border-blue-200 rounded-lg transition-all cursor-pointer inline-flex items-center justify-center gap-1.5"
              >
                <i class="pi pi-box text-xs"></i>
                <span>Ver saldos de este almacén</span>
              </button>
            }
            <button
              type="button"
              (click)="cerrar()"
              class="w-full sm:w-auto px-4 py-2 text-xs font-semibold text-white bg-slate-800 hover:bg-slate-900 rounded-lg shadow-xs transition-all cursor-pointer"
            >
              Entendido
            </button>
          </div>
        } @else {

          <!-- FLUJO NORMAL: CONFIRMACIÓN DE DESACTIVACIÓN O REACTIVACIÓN -->
          @if (modo() === 'DESACTIVAR') {
            <div class="flex items-start gap-3 p-3.5 bg-amber-50 border border-amber-200/80 rounded-xl text-amber-900">
              <div class="w-8 h-8 rounded-full bg-amber-100 flex items-center justify-center shrink-0 text-amber-600 mt-0.5">
                <i class="pi pi-exclamation-triangle text-base"></i>
              </div>
              <div class="text-xs leading-relaxed">
                <p>
                  ¿Desactivar el almacén
                  <strong class="font-bold text-amber-950">{{ almacen()?.nombre }}</strong>?
                </p>
                <p class="mt-1 text-amber-800 text-[11px]">
                  No podrás desactivarlo si tiene stock disponible. Los movimientos históricos se conservan.
                </p>
              </div>
            </div>
          } @else {
            <div class="flex items-start gap-3 p-3.5 bg-blue-50 border border-blue-200/80 rounded-xl text-blue-900">
              <div class="w-8 h-8 rounded-full bg-blue-100 flex items-center justify-center shrink-0 text-blue-600 mt-0.5">
                <i class="pi pi-refresh text-base"></i>
              </div>
              <div class="text-xs leading-relaxed">
                <p>
                  ¿Reactivar el almacén
                  <strong class="font-bold text-blue-950">{{ almacen()?.nombre }}</strong>?
                </p>
                <p class="mt-1 text-blue-800 text-[11px]">
                  Volverá a estar disponible para recibir y registrar movimientos de stock.
                </p>
              </div>
            </div>
          }

          <!-- Botones de Acción -->
          <div class="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
            <button
              type="button"
              (click)="cerrar()"
              [disabled]="procesando()"
              class="px-3.5 py-2 text-xs font-semibold text-[#64748B] hover:text-[#0F172A] hover:bg-slate-100 rounded-lg transition-colors cursor-pointer"
            >
              Cancelar
            </button>

            @if (modo() === 'DESACTIVAR') {
              <button
                type="button"
                (click)="ejecutarAccion()"
                [disabled]="procesando()"
                class="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold text-white bg-red-600 hover:bg-red-700 active:scale-98 rounded-lg shadow-xs transition-all cursor-pointer"
              >
                @if (procesando()) {
                  <i class="pi pi-spinner animate-spin text-xs"></i>
                  <span>Desactivando...</span>
                } @else {
                  <span>Desactivar</span>
                }
              </button>
            } @else {
              <button
                type="button"
                (click)="ejecutarAccion()"
                [disabled]="procesando()"
                class="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold text-white bg-emerald-600 hover:bg-emerald-700 active:scale-98 rounded-lg shadow-xs transition-all cursor-pointer"
              >
                @if (procesando()) {
                  <i class="pi pi-spinner animate-spin text-xs"></i>
                  <span>Reactivando...</span>
                } @else {
                  <span>Reactivar</span>
                }
              </button>
            }
          </div>
        }

      </div>
    </p-dialog>
  `,
})
export class DesactivarAlmacenDialog {
  private readonly almacenesService = inject(AlmacenesService);
  private readonly router = inject(Router);

  readonly visible = input<boolean>(false);
  readonly almacen = input<Almacen | null>(null);
  readonly modo = input<ModoConfirmacionAlmacen>('DESACTIVAR');
  readonly canConsultarInventario = input<boolean>(false);

  readonly visibleChange = output<boolean>();
  readonly accionCompletada = output<{ id: number; modo: ModoConfirmacionAlmacen }>();

  readonly procesando = signal<boolean>(false);
  readonly errorStockDisponible = signal<boolean>(false);

  constructor() {
    effect(() => {
      if (this.visible()) {
        this.procesando.set(false);
        this.errorStockDisponible.set(false);
      }
    });
  }

  tituloModal(): string {
    if (this.errorStockDisponible()) {
      return 'Stock disponible en el almacén';
    }
    return this.modo() === 'DESACTIVAR' ? 'Desactivar almacén' : 'Reactivar almacén';
  }

  ejecutarAccion(): void {
    const alm = this.almacen();
    if (!alm) return;

    this.procesando.set(true);

    if (this.modo() === 'DESACTIVAR') {
      this.almacenesService.desactivarAlmacen(alm.id).subscribe({
        next: () => {
          this.procesando.set(false);
          this.accionCompletada.emit({ id: alm.id, modo: 'DESACTIVAR' });
          this.cerrar();
        },
        error: (err) => {
          this.procesando.set(false);
          console.warn('Error al desactivar almacén:', err);
          if (err.status === 409) {
            // Error 409: Hay stock disponible
            this.errorStockDisponible.set(true);
          } else {
            this.cerrar();
          }
        },
      });
    } else {
      this.almacenesService.reactivarAlmacen(alm.id, alm.nombre).subscribe({
        next: () => {
          this.procesando.set(false);
          this.accionCompletada.emit({ id: alm.id, modo: 'REACTIVAR' });
          this.cerrar();
        },
        error: (err) => {
          this.procesando.set(false);
          console.error('Error al reactivar almacén:', err);
          this.cerrar();
        },
      });
    }
  }

  irASaldosAlmacen(): void {
    const alm = this.almacen();
    this.cerrar();
    if (alm) {
      this.router.navigate(['/inventario/saldos'], {
        queryParams: { almacenId: alm.id },
      });
    }
  }

  cerrar(): void {
    this.visibleChange.emit(false);
    this.errorStockDisponible.set(false);
  }

  onVisibleChange(val: boolean): void {
    if (!val) {
      this.cerrar();
    } else {
      this.visibleChange.emit(true);
    }
  }
}

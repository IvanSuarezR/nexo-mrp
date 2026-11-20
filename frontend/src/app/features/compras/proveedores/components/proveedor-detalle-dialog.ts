import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, effect, inject, input, output, signal } from '@angular/core';
import { DialogModule } from 'primeng/dialog';
import { CALIFICACION_CLASE, EvaluacionProveedor } from '../../ordenes-compra/models/orden-compra.models';
import { OrdenesCompraService } from '../../ordenes-compra/services/ordenes-compra.service';
import { ProveedorResponse } from '../models/proveedor.models';

@Component({
  selector: 'app-proveedor-detalle-dialog',
  standalone: true,
  imports: [DialogModule, DecimalPipe],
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
              <h3 class="text-base font-bold text-ink leading-tight">{{ p.razonSocial }}</h3>
              <p class="text-meta text-muted font-mono mt-0.5">#{{ p.id }}</p>
            </div>
            @if (p.activo) {
              <span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-meta font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200 shrink-0">
                <span class="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                <span>Activo</span>
              </span>
            } @else {
              <span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-meta font-semibold bg-slate-100 text-slate-600 border border-slate-200 shrink-0">
                <span class="w-1.5 h-1.5 rounded-full bg-slate-400"></span>
                <span>Inactivo</span>
              </span>
            }
          </div>

          <dl class="grid grid-cols-1 sm:grid-cols-2 gap-x-4 gap-y-3 text-xs">
            <div>
              <dt class="text-meta font-semibold text-muted uppercase tracking-wide">Contacto</dt>
              <dd class="text-ink mt-0.5">{{ p.contacto || '—' }}</dd>
            </div>
            <div>
              <dt class="text-meta font-semibold text-muted uppercase tracking-wide">Teléfono</dt>
              <dd class="text-ink mt-0.5 font-mono">{{ p.telefono || '—' }}</dd>
            </div>
            <div class="sm:col-span-2">
              <dt class="text-meta font-semibold text-muted uppercase tracking-wide">Email</dt>
              <dd class="text-ink mt-0.5">{{ p.email || '—' }}</dd>
            </div>
            <div>
              <dt class="text-meta font-semibold text-muted uppercase tracking-wide">Tiempo de entrega</dt>
              <dd class="text-ink mt-0.5 font-mono">
                {{ p.leadTimeDias !== null ? p.leadTimeDias + ' días' : '—' }}
              </dd>
            </div>
          </dl>

          <!-- HU-29: cumplimiento del proveedor según sus recepciones -->
          <div class="rounded-xl border border-line p-3">
            <h3 class="text-xs font-bold text-ink">Evaluación del proveedor</h3>
            @if (evaluacion(); as e) {
              <div class="mt-2 flex flex-wrap items-center gap-x-5 gap-y-2 text-xs">
                <span class="inline-flex items-center px-2.5 py-0.5 rounded-full text-meta font-bold border" [class]="claseCalificacion(e)">
                  {{ e.calificacion }} · {{ e.puntaje | number: '1.0-1' }} de 100
                </span>
                <span>A tiempo: <strong class="font-mono">{{ e.cumplimientoFecha | number: '1.1-1' }} %</strong></span>
                <span>Completo: <strong class="font-mono">{{ e.cumplimientoCantidad | number: '1.1-1' }} %</strong></span>
                <span>Atraso medio: <strong class="font-mono">{{ e.diasAtrasoPromedio | number: '1.0-1' }} días</strong></span>
                <span class="text-muted">{{ e.ordenesEvaluadas }} órdenes · {{ e.recepciones }} entregas</span>
              </div>
            } @else {
              <p class="text-xs text-muted mt-1">{{ evaluacionCargada() ? 'Sin entregas registradas todavía: se evalúa con las recepciones de sus órdenes de compra.' : 'Calculando…' }}</p>
            }
          </div>

          <div class="flex items-center justify-end pt-3 border-t border-line">
            <button
              type="button"
              (click)="cerrar()"
              class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg transition-colors cursor-pointer">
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

  private readonly compras = inject(OrdenesCompraService);
  readonly evaluacion = signal<EvaluacionProveedor | null>(null);
  readonly evaluacionCargada = signal(false);

  constructor() {
    effect(() => {
      const p = this.proveedor();
      if (!this.visible() || !p) return;
      this.evaluacion.set(null);
      this.evaluacionCargada.set(false);
      this.compras.evaluacion(p.id).subscribe({
        next: (lista) => {
          this.evaluacion.set(lista.find((e) => e.proveedorId === p.id) ?? null);
          this.evaluacionCargada.set(true);
        },
        error: () => this.evaluacionCargada.set(true),
      });
    });
  }

  claseCalificacion(e: EvaluacionProveedor): string {
    return CALIFICACION_CLASE[e.calificacion];
  }

  onVisibleChange(v: boolean): void {
    this.visibleChange.emit(v);
  }

  cerrar(): void {
    this.visibleChange.emit(false);
  }
}

import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { environment } from '@env/environment';
import { mensajeError } from '@shared/utils/api';
import { DialogModule } from 'primeng/dialog';

interface Resumen {
  id: number;
  codigo: string;
  tipo: string;
  fechaEjecucion: string;
  ordenes: number;
  ordenesCompra: number;
  ordenesProduccion: number;
  cantidadTotal: number;
  alertas: number;
  liberacionesVencidas: number;
  costoCompras: number;
  costoTotal: number;
}

interface Diferencia {
  articuloId: number;
  codigo: string;
  descripcion: string;
  tipoOrden: string;
  cantidadSimulacion: number;
  cantidadOficial: number;
  diferencia: number;
  diferenciaCosto: number;
}

interface Comparacion {
  corrida: Resumen;
  contra: Resumen;
  diferencias: Diferencia[];
}

/** HU-24: una simulación frente a la corrida oficial vigente: órdenes, alertas, costo y qué artículos cambian. */
@Component({
  selector: 'app-comparar-corridas-dialog',
  standalone: true,
  imports: [DatePipe, DecimalPipe, DialogModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog [visible]="visible()" (visibleChange)="visibleChange.emit($event)" [modal]="true" [draggable]="false"
      [dismissableMask]="true" [style]="{ width: '56rem', maxWidth: '95vw' }" header="Simulación frente a la corrida oficial">
      @if (datos(); as d) {
        <div class="space-y-4 pt-1">
          <div class="rounded-xl border border-line overflow-hidden">
            <div class="overflow-x-auto">
              <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[560px]">
                <thead><tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                  <th class="py-2 px-3"></th>
                  <th class="py-2 px-3 text-right">{{ d.corrida.codigo }}<span class="block normal-case font-normal">Simulación</span></th>
                  <th class="py-2 px-3 text-right">{{ d.contra.codigo }}<span class="block normal-case font-normal">Oficial · {{ d.contra.fechaEjecucion | date: 'dd/MM/yyyy' }}</span></th>
                  <th class="py-2 px-3 text-right">Diferencia</th>
                </tr></thead>
                <tbody class="divide-y divide-slate-100">
                  @for (f of filas(); track f.etiqueta) {
                    <tr>
                      <td class="py-2 px-3 text-xs font-semibold text-ink">{{ f.etiqueta }}</td>
                      <td class="py-2 px-3 text-xs text-right font-mono">{{ f.sim | number: f.formato }}</td>
                      <td class="py-2 px-3 text-xs text-right font-mono">{{ f.ofi | number: f.formato }}</td>
                      <td class="py-2 px-3 text-xs text-right font-mono font-semibold" [class.text-red-700]="f.sim - f.ofi > 0 && f.peorSiSube"
                        [class.text-emerald-700]="f.sim - f.ofi < 0 && f.peorSiSube">
                        {{ f.sim - f.ofi > 0 ? '+' : '' }}{{ f.sim - f.ofi | number: f.formato }}
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </div>
          <p class="text-meta text-muted">El costo usa el precio del proveedor predeterminado o el costo de la lista de materiales de cada artículo.</p>
          <div>
            <h3 class="text-xs font-bold text-ink mb-2">Artículos que cambian ({{ d.diferencias.length }})</h3>
            <div class="rounded-xl border border-line overflow-hidden">
              <div class="overflow-auto max-h-[35vh]">
                <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[620px]">
                  <thead class="sticky top-0 bg-subtle"><tr class="border-b border-line text-meta font-semibold text-muted uppercase tracking-wider">
                    <th class="py-2 px-3">Artículo</th><th class="py-2 px-3 text-right">Simulación</th><th class="py-2 px-3 text-right">Oficial</th>
                    <th class="py-2 px-3 text-right">Diferencia</th><th class="py-2 px-3 text-right">Costo</th>
                  </tr></thead>
                  <tbody class="divide-y divide-slate-100">
                    @for (x of d.diferencias; track x.articuloId) {
                      <tr>
                        <td class="py-2 px-3 text-xs"><span class="font-mono font-semibold">{{ x.codigo }}</span><span class="block text-muted line-clamp-1">{{ x.descripcion }}</span></td>
                        <td class="py-2 px-3 text-xs text-right font-mono">{{ x.cantidadSimulacion | number: '1.0-2' }}</td>
                        <td class="py-2 px-3 text-xs text-right font-mono">{{ x.cantidadOficial | number: '1.0-2' }}</td>
                        <td class="py-2 px-3 text-xs text-right font-mono font-semibold">{{ x.diferencia > 0 ? '+' : '' }}{{ x.diferencia | number: '1.0-2' }}</td>
                        <td class="py-2 px-3 text-xs text-right font-mono">{{ x.diferenciaCosto > 0 ? '+' : '' }}{{ x.diferenciaCosto | number: '1.2-2' }}</td>
                      </tr>
                    } @empty {
                      <tr><td colspan="5" class="py-6 text-center text-xs text-muted">Las dos corridas piden lo mismo.</td></tr>
                    }
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        </div>
      } @else {
        <p class="text-xs text-muted py-8 text-center">{{ error() || 'Comparando…' }}</p>
      }
    </p-dialog>
  `,
})
export class CompararCorridasDialog {
  private readonly http = inject(HttpClient);

  readonly visible = input(false);
  readonly corridaId = input<number | null>(null);
  readonly visibleChange = output<boolean>();

  readonly datos = signal<Comparacion | null>(null);
  readonly error = signal<string | null>(null);

  readonly filas = computed(() => {
    const d = this.datos();
    if (!d) return [];
    const f = (etiqueta: string, sim: number, ofi: number, formato = '1.0-0', peorSiSube = true) => ({ etiqueta, sim, ofi, formato, peorSiSube });
    return [
      f('Órdenes planificadas', d.corrida.ordenes, d.contra.ordenes),
      f('De compra', d.corrida.ordenesCompra, d.contra.ordenesCompra),
      f('De producción', d.corrida.ordenesProduccion, d.contra.ordenesProduccion),
      f('Cantidad total', d.corrida.cantidadTotal, d.contra.cantidadTotal, '1.0-2'),
      f('Alertas del MRP', d.corrida.alertas, d.contra.alertas),
      f('Liberaciones vencidas', d.corrida.liberacionesVencidas, d.contra.liberacionesVencidas),
      f('Costo de las compras', d.corrida.costoCompras, d.contra.costoCompras, '1.2-2'),
      f('Costo total de las órdenes', d.corrida.costoTotal, d.contra.costoTotal, '1.2-2'),
    ];
  });

  constructor() {
    effect(() => {
      const id = this.corridaId();
      if (!this.visible() || !id) return;
      this.datos.set(null);
      this.error.set(null);
      this.http.get<Comparacion>(`${environment.apiUrl}/api/mrp/corridas/${id}/comparar`).subscribe({
        next: (d) => this.datos.set(d),
        error: (e) => this.error.set(mensajeError(e, 'No se pudo comparar con la corrida oficial.')),
      });
    });
  }
}

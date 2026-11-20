import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { environment } from '@env/environment';
import { mensajeError } from '@shared/utils/api';

interface Lote {
  id: number;
  idArticulo: number;
  codigoArticulo: string;
  descripcionArticulo: string;
  unidadMedida: string | null;
  nombreAlmacen: string;
  lote: string;
  fechaVencimiento: string | null;
  cantidad: number;
  diasParaVencer: number | null;
}

/** HU-14: existencias por lote, primero las que vencen antes; marca las vencidas y las que vencen en 30 días. */
@Component({
  selector: 'app-lotes-panel',
  standalone: true,
  imports: [DatePipe, DecimalPipe, FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="space-y-3">
      <div class="bg-white rounded-xl border border-line p-3 shadow-xs flex flex-col sm:flex-row sm:items-center gap-3 justify-between">
        <div class="relative w-full sm:max-w-sm">
          <i class="pi pi-search absolute left-3 top-1/2 -translate-y-1/2 text-muted text-xs"></i>
          <input type="text" [ngModel]="busqueda()" (ngModelChange)="busqueda.set($event)" placeholder="Artículo, lote o almacén"
            aria-label="Buscar lotes" class="w-full h-9 pl-8 pr-3 bg-slate-50 border border-line rounded-lg text-xs text-ink" />
        </div>
        <label class="inline-flex items-center gap-2 text-xs text-ink cursor-pointer">
          <input type="checkbox" [ngModel]="soloPorVencer()" (ngModelChange)="soloPorVencer.set($event)" />
          Solo vencidos o por vencer en 30 días
        </label>
      </div>
      @if (error(); as e) {
        <p role="alert" class="text-xs bg-red-50 border border-red-200 text-red-700 rounded-lg px-3 py-2">{{ e }}</p>
      }
      <div class="bg-white rounded-xl border border-line shadow-xs overflow-hidden">
        <div class="overflow-x-auto">
          <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[680px]">
            <thead>
              <tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                <th class="py-2.5 px-3.5">Artículo</th><th class="py-2.5 px-3.5">Lote</th><th class="py-2.5 px-3.5">Almacén</th>
                <th class="py-2.5 px-3.5 text-right">Cantidad</th><th class="py-2.5 px-3.5">Vence</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              @for (l of visibles(); track l.id) {
                <tr>
                  <td class="py-2.5 px-3.5 text-xs"><span class="font-mono font-semibold text-ink">{{ l.codigoArticulo }}</span>
                    <span class="block text-muted line-clamp-1">{{ l.descripcionArticulo }}</span></td>
                  <td class="py-2.5 px-3.5 text-xs font-mono font-semibold">{{ l.lote }}</td>
                  <td class="py-2.5 px-3.5 text-xs">{{ l.nombreAlmacen }}</td>
                  <td class="py-2.5 px-3.5 text-xs text-right font-mono whitespace-nowrap">{{ l.cantidad | number: '1.0-4' }} {{ l.unidadMedida }}</td>
                  <td class="py-2.5 px-3.5 text-xs whitespace-nowrap">
                    @if (l.fechaVencimiento) {
                      <span class="font-mono">{{ l.fechaVencimiento | date: 'dd/MM/yyyy' }}</span>
                      @if (vencido(l)) {
                        <span class="ml-1.5 inline-flex px-2 py-0.5 rounded-full text-meta font-semibold border bg-red-50 text-red-700 border-red-200">Vencido</span>
                      } @else if (porVencer(l)) {
                        <span class="ml-1.5 inline-flex px-2 py-0.5 rounded-full text-meta font-semibold border bg-amber-50 text-amber-800 border-amber-200">{{ cuando(l) }}</span>
                      }
                    } @else {
                      <span class="text-muted">Sin vencimiento</span>
                    }
                  </td>
                </tr>
              } @empty {
                <tr><td colspan="5" class="py-10 text-center text-xs text-muted">{{ mensajeVacio() }}</td></tr>
              }
            </tbody>
          </table>
        </div>
      </div>
    </div>
  `,
})
export class LotesPanel implements OnInit {
  private readonly http = inject(HttpClient);

  readonly lotes = signal<Lote[]>([]);
  readonly cargando = signal(false);
  readonly error = signal<string | null>(null);
  readonly busqueda = signal('');
  readonly soloPorVencer = signal(false);

  readonly visibles = computed(() => {
    const texto = this.busqueda().trim().toLowerCase();
    return this.lotes().filter(
      (l) =>
        (!this.soloPorVencer() || this.vencido(l) || this.porVencer(l)) &&
        (!texto ||
          [l.codigoArticulo, l.descripcionArticulo, l.lote, l.nombreAlmacen].some((v) => v.toLowerCase().includes(texto))),
    );
  });

  readonly mensajeVacio = computed(() => {
    if (this.cargando()) return 'Cargando lotes…';
    if (this.lotes().length) return 'Ningún lote coincide con la búsqueda.';
    return 'No hay existencias por lote. Marca el artículo como «Se controla por lote» en Artículos y registra su entrada con el lote.';
  });

  ngOnInit(): void {
    this.cargando.set(true);
    this.http.get<Lote[]>(`${environment.apiUrl}/api/lotes`).subscribe({
      next: (l) => {
        this.lotes.set(l);
        this.cargando.set(false);
      },
      error: (e) => {
        this.error.set(mensajeError(e, 'No se pudieron cargar los lotes.'));
        this.cargando.set(false);
      },
    });
  }

  vencido(l: Lote): boolean {
    return l.diasParaVencer !== null && l.diasParaVencer < 0;
  }

  porVencer(l: Lote): boolean {
    return l.diasParaVencer !== null && l.diasParaVencer >= 0 && l.diasParaVencer <= 30;
  }

  cuando(l: Lote): string {
    return l.diasParaVencer === 0 ? 'Vence hoy' : `En ${l.diasParaVencer} días`;
  }
}

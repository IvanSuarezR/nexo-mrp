import { CommonModule, DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { ArticuloResponse } from '@shared/models/articulo.models';
import { AtpResponse } from '../models/mps.models';
import { anioPorDefecto, anioOpciones, SEMANA_OPCIONES } from '../mps.utils';
import { MpsService } from '../services/mps.service';

interface OpcionFiltro {
  value: number | null;
  label: string;
}

/**
 * Disponible para prometer (HU-18): bandas ATP de un producto terminado.
 *
 * Vista presentacional + consulta directa a `MpsService.getAtp` (endpoint `GET /api/mps/atp`).
 * El ATP puede ser negativo (sobreventa) y se pinta en rojo con tooltip explicativo.
 */
@Component({
  selector: 'app-atp-vista',
  standalone: true,
  imports: [CommonModule, DecimalPipe, FormsModule, SelectModule, TooltipModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="space-y-4">
      <!-- Tarjeta de consulta -->
      <div class="bg-white rounded-xl border border-[#E2E8F0] p-3 shadow-xs">
        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-12 gap-2.5 items-end">
          <div class="lg:col-span-5">
            <label for="atp-articulo" class="block text-[10px] font-semibold text-[#64748B] uppercase tracking-wide mb-0.5">
              Producto terminado <span class="text-red-500">*</span>
            </label>
            <p-select
              inputId="atp-articulo"
              [options]="articuloOpciones()"
              [ngModel]="idArticulo()"
              (ngModelChange)="idArticulo.set($event)"
              optionLabel="label"
              optionValue="value"
              placeholder="Seleccionar producto terminado"
              [filter]="true"
              filterBy="label"
              styleClass="w-full !h-9 text-xs flex items-center"
              size="small"
            />
          </div>

          <div class="lg:col-span-2">
            <label for="atp-anio" class="block text-[10px] font-semibold text-[#64748B] uppercase tracking-wide mb-0.5">
              Año
            </label>
            <p-select
              inputId="atp-anio"
              [options]="anioFiltros"
              [ngModel]="anio()"
              (ngModelChange)="anio.set($event)"
              optionLabel="label"
              optionValue="value"
              placeholder="Todos"
              ariaLabel="Filtrar por año"
              styleClass="w-full !h-9 text-xs flex items-center"
              size="small"
            />
          </div>

          <div class="lg:col-span-2">
            <label for="atp-desde" class="block text-[10px] font-semibold text-[#64748B] uppercase tracking-wide mb-0.5">
              Semana desde
            </label>
            <p-select
              inputId="atp-desde"
              [options]="semanaFiltros"
              [ngModel]="semanaDesde()"
              (ngModelChange)="semanaDesde.set($event)"
              optionLabel="label"
              optionValue="value"
              placeholder="Todas"
              ariaLabel="Filtrar desde la semana"
              styleClass="w-full !h-9 text-xs flex items-center"
              size="small"
            />
          </div>

          <div class="lg:col-span-2">
            <label for="atp-hasta" class="block text-[10px] font-semibold text-[#64748B] uppercase tracking-wide mb-0.5">
              Semana hasta
            </label>
            <p-select
              inputId="atp-hasta"
              [options]="semanaFiltros"
              [ngModel]="semanaHasta()"
              (ngModelChange)="semanaHasta.set($event)"
              optionLabel="label"
              optionValue="value"
              placeholder="Todas"
              ariaLabel="Filtrar hasta la semana"
              styleClass="w-full !h-9 text-xs flex items-center"
              size="small"
            />
          </div>

          <div class="lg:col-span-1">
            <button
              type="button"
              (click)="consultar()"
              [disabled]="loading()"
              pTooltip="Consultar ATP"
              tooltipPosition="bottom"
              aria-label="Consultar ATP"
              class="w-full h-9 inline-flex items-center justify-center gap-1.5 bg-[#2563EB] hover:bg-[#1D4ED8] disabled:opacity-50 text-white rounded-lg text-xs font-semibold shadow-xs transition-colors cursor-pointer">
              <i class="pi text-xs" [class.pi-search]="!loading()" [class.pi-spinner]="loading()" [class.animate-spin]="loading()"></i>
            </button>
          </div>
        </div>
      </div>

      @if (error(); as err) {
        <div class="flex items-center gap-2 bg-red-50 border border-red-200 text-red-700 rounded-xl px-4 py-2.5 text-xs shadow-2xs">
          <i class="pi pi-exclamation-circle text-red-600 text-sm"></i>
          <span>{{ err }}</span>
        </div>
      }

      @if (resultado(); as atp) {
        <!-- Tarjetas resumen -->
        <div class="grid grid-cols-2 lg:grid-cols-4 gap-3">
          <div class="bg-white rounded-xl border border-[#E2E8F0] p-3 shadow-xs">
            <p class="text-[10px] font-semibold text-[#64748B] uppercase tracking-wide">Stock inicial</p>
            <p class="text-lg font-bold text-[#0F172A] font-mono mt-0.5">
              {{ (atp.stockInicial ?? 0) | number: '1.0-4' }}
            </p>
          </div>
          <div class="bg-white rounded-xl border border-[#E2E8F0] p-3 shadow-xs">
            <p class="text-[10px] font-semibold text-[#64748B] uppercase tracking-wide">Recepción MPS</p>
            <p class="text-lg font-bold text-[#0F172A] font-mono mt-0.5">
              {{ totalMps() | number: '1.0-4' }}
            </p>
          </div>
          <div class="bg-white rounded-xl border border-[#E2E8F0] p-3 shadow-xs">
            <p class="text-[10px] font-semibold text-[#64748B] uppercase tracking-wide">Pedidos firmes</p>
            <p class="text-lg font-bold text-[#0F172A] font-mono mt-0.5">
              {{ totalFirmes() | number: '1.0-4' }}
            </p>
          </div>
          <div class="bg-white rounded-xl border border-[#E2E8F0] p-3 shadow-xs">
            <p class="text-[10px] font-semibold text-[#64748B] uppercase tracking-wide">ATP total</p>
            <p
              class="text-lg font-bold font-mono mt-0.5"
              [ngClass]="{
                'text-[#DC2626]': totalAtp() < 0,
                'text-emerald-700': totalAtp() >= 0,
              }">
              {{ totalAtp() | number: '1.0-4' }}
            </p>
          </div>
        </div>

        <div class="bg-white rounded-xl border border-[#E2E8F0] shadow-xs overflow-hidden">
          <div class="px-4 py-2.5 border-b border-[#E2E8F0] bg-[#F8FAFC] flex items-center justify-between gap-2">
            <div>
              <p class="text-xs font-bold text-[#0F172A]">
                {{ atp.codigoArticulo }} · {{ atp.descripcionArticulo }}
              </p>
              <p class="text-[11px] text-[#64748B]">
                Bandas ATP por período con recepción del MPS (ATP discreto APICS).
              </p>
            </div>
            @if (atp.unidadMedida) {
              <span class="text-[11px] text-[#64748B] font-mono shrink-0">unidad: {{ atp.unidadMedida }}</span>
            }
          </div>

          <div class="overflow-x-auto">
            <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[720px]">
              <thead>
                <tr class="border-b border-[#E2E8F0] bg-[#F8FAFC] text-[0.6875rem] font-semibold text-[#64748B] uppercase tracking-wider">
                  <th class="py-2.5 px-3.5 w-20 text-center">Año</th>
                  <th class="py-2.5 px-3.5 w-24 text-center">Semana</th>
                  <th class="py-2.5 px-3.5 w-36 text-right">Recepción MPS</th>
                  <th class="py-2.5 px-3.5 w-36 text-right">Pedidos firmes</th>
                  <th class="py-2.5 px-3.5 w-36 text-right">ATP</th>
                  <th class="py-2.5 px-3.5 min-w-[160px]">Disponibilidad</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @for (p of atp.periodos; track p.anio + '-' + p.semanaPeriodo) {
                  <tr class="hover:bg-slate-50/70 transition-colors">
                    <td class="py-2.5 px-3.5 text-center font-mono text-slate-600">{{ p.anio }}</td>
                    <td class="py-2.5 px-3.5 text-center font-mono font-semibold text-[#0F172A]">
                      S{{ p.semanaPeriodo }}
                    </td>
                    <td class="py-2.5 px-3.5 text-right font-mono text-slate-600">
                      {{ p.mps ?? 0 | number: '1.0-4' }}
                    </td>
                    <td class="py-2.5 px-3.5 text-right font-mono text-slate-600">
                      {{ p.pedidosFirmes ?? 0 | number: '1.0-4' }}
                    </td>
                    <td class="py-2.5 px-3.5 text-right font-mono">
                      @if ((p.atp ?? 0) < 0) {
                        <span
                          class="font-bold text-[#DC2626]"
                          pTooltip="ATP negativo: los pedidos firmes superan la recepción (sobreventa)"
                          tooltipPosition="top">
                          {{ p.atp | number: '1.0-4' }}
                        </span>
                      } @else {
                        <span class="font-semibold text-emerald-700">{{ (p.atp ?? 0) | number: '1.0-4' }}</span>
                      }
                    </td>
                    <td class="py-2.5 px-3.5">
                      <div class="flex items-center gap-2">
                        <div class="flex-1 h-2 rounded-full bg-slate-100 overflow-hidden">
                          <div
                            class="h-full rounded-full"
                            [ngClass]="{
                              'bg-[#DC2626]': (p.atp ?? 0) < 0,
                              'bg-[#2563EB]': (p.atp ?? 0) >= 0,
                            }"
                            [style.width.%]="barraPct(p.atp)"></div>
                        </div>
                        <span class="text-[10px] text-slate-400 font-mono w-9 text-right">{{ barraPct(p.atp) }}%</span>
                      </div>
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td colspan="6" class="py-12 text-center text-[#64748B]">
                      <div class="flex flex-col items-center justify-center space-y-1.5">
                        <i class="pi pi-chart-bar text-2xl text-slate-300"></i>
                        <p class="font-medium text-slate-700 text-sm">Sin bandas ATP en el rango</p>
                        <p class="text-[11px] text-slate-400">
                          El artículo no tiene recepciones de MPS en el horizonte consultado.
                        </p>
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </div>
      } @else if (!loading() && !error() && !consultado()) {
        <div class="bg-white rounded-xl border border-dashed border-[#E2E8F0] py-14 text-center">
          <div class="flex flex-col items-center justify-center gap-2">
            <div class="w-12 h-12 rounded-full bg-slate-100 flex items-center justify-center text-slate-400">
              <i class="pi pi-chart-line text-xl"></i>
            </div>
            <p class="text-sm font-semibold text-slate-700">Consulta el ATP de un producto terminado</p>
            <p class="text-[11px] text-slate-400 max-w-md">
              Selecciona el artículo y, opcionalmente, el año y el rango de semanas; el ATP se calcula
              por bandas con el stock inicial y la recepción del MPS.
            </p>
          </div>
        </div>
      }
    </div>
  `,
})
export class AtpVista {
  private readonly mpsService = inject(MpsService);

  readonly articulos = input<ArticuloResponse[]>([]);

  readonly idArticulo = signal<number | null>(null);
  readonly anio = signal<number | null>(anioPorDefecto());
  readonly semanaDesde = signal<number | null>(null);
  readonly semanaHasta = signal<number | null>(null);

  readonly resultado = signal<AtpResponse | null>(null);
  readonly loading = signal<boolean>(false);
  readonly error = signal<string | null>(null);
  readonly consultado = signal<boolean>(false);

  readonly anioFiltros: OpcionFiltro[] = [{ value: null, label: 'Todos' }, ...anioOpciones()];

  readonly semanaFiltros: OpcionFiltro[] = [{ value: null, label: 'Todas' }, ...SEMANA_OPCIONES];

  readonly articuloOpciones = computed(() =>
    this.articulos().map((a) => ({ value: a.id, label: `${a.codigo} – ${a.descripcion}` })),
  );

  readonly totalMps = computed(() =>
    (this.resultado()?.periodos ?? []).reduce((suma, p) => suma + (p.mps ?? 0), 0),
  );

  readonly totalFirmes = computed(() =>
    (this.resultado()?.periodos ?? []).reduce((suma, p) => suma + (p.pedidosFirmes ?? 0), 0),
  );

  readonly totalAtp = computed(() =>
    (this.resultado()?.periodos ?? []).reduce((suma, p) => suma + (p.atp ?? 0), 0),
  );

  private readonly maxAbsAtp = computed(() =>
    (this.resultado()?.periodos ?? []).reduce((max, p) => Math.max(max, Math.abs(p.atp ?? 0)), 0),
  );

  /** Porcentaje relativo al mayor |ATP| de la serie, para la barra de disponibilidad. */
  barraPct(atp: number | null): number {
    const max = this.maxAbsAtp();
    if (!max) return 0;
    return Math.round((Math.abs(atp ?? 0) / max) * 100);
  }

  consultar(): void {
    const id = this.idArticulo();
    if (id === null) {
      this.error.set('Selecciona un producto terminado para consultar el ATP.');
      return;
    }

    this.loading.set(true);
    this.error.set(null);

    this.mpsService
      .getAtp(id, {
        anio: this.anio() ?? undefined,
        semanaDesde: this.semanaDesde() ?? undefined,
        semanaHasta: this.semanaHasta() ?? undefined,
      })
      .subscribe({
        next: (data) => {
          this.resultado.set(data);
          this.consultado.set(true);
          this.loading.set(false);
        },
        error: (err) => {
          this.resultado.set(null);
          this.consultado.set(true);
          this.error.set(
            err.error?.message ?? err.error?.detail ?? 'No se pudo calcular el ATP del artículo.',
          );
          this.loading.set(false);
        },
      });
  }
}

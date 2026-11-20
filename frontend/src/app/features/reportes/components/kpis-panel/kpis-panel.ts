import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { environment } from '@env/environment';
import { mensajeError } from '@shared/utils/api';

interface Kpi {
  clave: string;
  nombre: string;
  valor: number | null;
  unidad: string;
  estado: 'BIEN' | 'REGULAR' | 'MAL' | 'SIN_DATOS';
  detalle: string;
  meta: string;
}

interface KpisResponse {
  desde: string;
  hasta: string;
  indicadores: Kpi[];
}

const ESTADO: Record<Kpi['estado'], { etiqueta: string; clase: string; icono: string }> = {
  BIEN: { etiqueta: 'En meta', clase: 'bg-emerald-50 text-emerald-700 border-emerald-200', icono: 'pi-check-circle' },
  REGULAR: { etiqueta: 'Por debajo', clase: 'bg-amber-50 text-amber-800 border-amber-200', icono: 'pi-exclamation-circle' },
  MAL: { etiqueta: 'Lejos de la meta', clase: 'bg-red-50 text-red-700 border-red-200', icono: 'pi-times-circle' },
  SIN_DATOS: { etiqueta: 'Sin datos', clase: 'bg-slate-100 text-slate-600 border-slate-200', icono: 'pi-minus-circle' },
};

/** HU-39: indicadores clave del tablero BI, con su meta y cómo se calcularon. */
@Component({
  selector: 'app-kpis-panel',
  standalone: true,
  imports: [DatePipe, DecimalPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="bg-white p-4 rounded-xl border border-line shadow-2xs space-y-3" aria-labelledby="kpis-titulo">
      <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
        <div>
          <h2 id="kpis-titulo" class="text-sm font-bold text-ink">Indicadores clave</h2>
          @if (datos(); as d) {
            <p class="text-xs text-muted">Del {{ d.desde | date: 'dd/MM/yyyy' }} al {{ d.hasta | date: 'dd/MM/yyyy' }}</p>
          }
        </div>
        <button type="button" (click)="cargar()" [disabled]="cargando()" aria-label="Actualizar indicadores"
          class="inline-flex items-center gap-1.5 h-8 px-3 bg-white hover:bg-slate-50 border border-line text-ink rounded-lg text-xs font-semibold cursor-pointer self-start sm:self-auto">
          <i class="pi pi-refresh text-xs" [class.animate-spin]="cargando()"></i><span>Actualizar</span>
        </button>
      </div>
      @if (error(); as e) {
        <p role="alert" class="text-xs bg-red-50 border border-red-200 text-red-700 rounded-lg px-3 py-2">{{ e }}</p>
      }
      <div class="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-3">
        @for (k of datos()?.indicadores ?? []; track k.clave) {
          <article class="rounded-xl border border-line p-3 flex flex-col gap-1.5">
            <div class="flex items-start justify-between gap-2">
              <h3 class="text-xs font-semibold text-muted">{{ k.nombre }}</h3>
              <span class="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-meta font-semibold border whitespace-nowrap" [class]="estado(k).clase">
                <i class="pi text-meta" [class]="estado(k).icono"></i>{{ estado(k).etiqueta }}
              </span>
            </div>
            <p class="text-2xl font-bold text-ink font-mono">
              {{ k.valor === null ? '—' : (k.valor | number: '1.0-2') }}
              <span class="text-xs font-semibold text-muted font-sans">{{ k.valor === null ? '' : k.unidad }}</span>
            </p>
            <p class="text-meta text-muted leading-snug">{{ k.detalle }}</p>
            <p class="text-meta text-muted mt-auto">Meta: {{ k.meta }}</p>
          </article>
        } @empty {
          @if (cargando()) {
            @for (i of [1, 2, 3, 4]; track i) {
              <div class="rounded-xl border border-line p-3 h-36 animate-pulse bg-slate-50"></div>
            }
          }
        }
      </div>
    </section>
  `,
})
export class KpisPanel implements OnInit {
  private readonly http = inject(HttpClient);

  readonly datos = signal<KpisResponse | null>(null);
  readonly cargando = signal(false);
  readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set(null);
    this.http.get<KpisResponse>(`${environment.apiUrl}/api/reportes/kpis`).subscribe({
      next: (d) => {
        this.datos.set(d);
        this.cargando.set(false);
      },
      error: (e) => {
        this.error.set(mensajeError(e, 'No se pudieron calcular los indicadores.'));
        this.cargando.set(false);
      },
    });
  }

  estado(k: Kpi) {
    return ESTADO[k.estado];
  }
}

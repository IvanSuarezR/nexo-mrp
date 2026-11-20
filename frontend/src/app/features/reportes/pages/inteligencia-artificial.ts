import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { environment } from '@env/environment';
import { mensajeError } from '@shared/utils/api';
import { MessageService } from 'primeng/api';
import { SelectModule } from 'primeng/select';

interface Punto {
  anio: number;
  semana: number;
  lunes: string;
  cantidad: number;
  inferior: number | null;
  superior: number | null;
}

interface PronosticoArticulo {
  articuloId: number;
  codigo: string;
  descripcion: string;
  unidad: string | null;
  historial: Punto[];
  pronostico: Punto[];
  metodo: 'HOLT' | 'PROMEDIO' | 'SIN_HISTORIA';
  errorMedio: number | null;
}

interface Sugerencia {
  id: number;
  articuloId: number;
  codigo: string;
  descripcion: string;
  unidad: string | null;
  claseAbc: string | null;
  stockSeguridadActual: number;
  stockSeguridadSugerido: number;
  puntoReordenActual: number;
  puntoReordenSugerido: number;
  loteMinimoActual: number;
  loteMinimoSugerido: number;
  demandaSemanal: number;
  nivelServicio: number;
  motivo: string;
  motor: string;
}

interface Anomalia {
  id: number;
  tipo: 'CONSUMO' | 'PLAZO_PROVEEDOR';
  periodo: string;
  valor: number;
  esperado: number;
  puntaje: number;
  descripcion: string;
  motor: string;
  revisada: boolean;
}

type Pestana = 'pronostico' | 'parametros' | 'anomalias';

const METODO: Record<PronosticoArticulo['metodo'], string> = {
  HOLT: 'Suavizado exponencial con tendencia (Holt)',
  PROMEDIO: 'Promedio: menos de 6 semanas de pedidos',
  SIN_HISTORIA: 'Sin pedidos en las últimas 26 semanas',
};

/** HU-34 a HU-36: pronóstico de demanda, parámetros recomendados y anomalías. Patrón de analítica con pestañas. */
@Component({
  selector: 'app-inteligencia-artificial-page',
  standalone: true,
  imports: [DatePipe, DecimalPipe, FormsModule, SelectModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-[calc(100vh-64px)] w-full bg-app-bg p-4 sm:p-5 lg:p-6 space-y-4">
      <div>
        <h1 class="text-lg sm:text-xl font-bold text-ink tracking-tight">Inteligencia artificial</h1>
        <p class="text-xs text-muted mt-0.5">Pronostica la demanda, recomienda parámetros de planificación y detecta lo que se sale de lo normal.</p>
      </div>

      <div class="flex gap-1 border-b border-line overflow-x-auto overflow-y-hidden [scrollbar-width:none]" role="tablist">
        @for (p of pestanas(); track p.clave) {
          <button type="button" role="tab" [attr.aria-selected]="pestana() === p.clave" (click)="abrir(p.clave)"
            class="shrink-0 px-3 py-2 text-xs font-semibold border-b-2 -mb-px cursor-pointer whitespace-nowrap"
            [class]="pestana() === p.clave ? 'border-brand text-brand' : 'border-transparent text-muted hover:text-ink'">{{ p.etiqueta }}</button>
        }
      </div>

      @if (pestana() === 'pronostico') {
        <div class="bg-white rounded-xl border border-line p-3 shadow-xs flex flex-col sm:flex-row sm:items-end gap-3">
          <div class="flex-1 min-w-0">
            <label for="ia-producto" class="block text-meta font-semibold text-muted uppercase tracking-wide mb-0.5">Producto</label>
            <p-select inputId="ia-producto" [options]="opcionesProducto()" [ngModel]="productoId()" (ngModelChange)="productoId.set($event)"
              optionLabel="etiqueta" optionValue="id" [filter]="true" filterBy="etiqueta" placeholder="Elige un producto" class="w-full" />
          </div>
          <div class="w-full sm:w-40">
            <label for="ia-semanas" class="block text-meta font-semibold text-muted uppercase tracking-wide mb-0.5">Semanas</label>
            <p-select inputId="ia-semanas" [options]="horizontes" [ngModel]="semanas()" (ngModelChange)="cambiarSemanas($event)"
              optionLabel="label" optionValue="value" class="w-full" />
          </div>
        </div>
        @if (cargandoPronostico()) {
          <div class="bg-white rounded-xl border border-line h-72 animate-pulse"></div>
        } @else if (producto(); as p) {
          <section class="bg-white rounded-xl border border-line p-4 shadow-xs space-y-3">
            <div class="flex flex-col sm:flex-row sm:items-start justify-between gap-2">
              <div>
                <h2 class="text-sm font-bold text-ink"><span class="font-mono">{{ p.codigo }}</span> · {{ p.descripcion }}</h2>
                <!-- Cada parte en su propio nodo: así el idioma inglés traduce el método, el error y el motor. -->
                <p class="text-meta text-muted"><span>{{ metodo(p) }}</span>@if (p.errorMedio !== null) {<span> · error medio ±{{ p.errorMedio | number: '1.0-2' }}</span>} · <span>{{ motor() }}</span></p>
              </div>
              @if (puedeEditarMps()) {
                <button type="button" (click)="aplicar(p)" [disabled]="aplicando() || p.metodo === 'SIN_HISTORIA'"
                  class="inline-flex items-center gap-1.5 h-8 px-3.5 bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg text-xs font-semibold cursor-pointer disabled:opacity-60 self-start">
                  <i class="pi pi-arrow-right text-xs"></i>{{ aplicando() ? 'Llevando…' : 'Llevar al plan maestro' }}
                </button>
              }
            </div>
            <svg [attr.viewBox]="'0 0 ' + grafico().ancho + ' 220'" class="w-full h-56" role="img"
              [attr.aria-label]="'Demanda de ' + p.codigo + ': historia y pronóstico'">
              <polygon [attr.points]="grafico().banda" class="fill-brand/15" />
              <polyline [attr.points]="grafico().historia" fill="none" class="stroke-slate-500" stroke-width="2" />
              <polyline [attr.points]="grafico().futuro" fill="none" class="stroke-brand" stroke-width="2.5" stroke-dasharray="6 4" />
              <line [attr.x1]="grafico().corte" [attr.x2]="grafico().corte" y1="10" y2="200" class="stroke-line" stroke-dasharray="3 3" />
              <text [attr.x]="grafico().corte + 4" y="20" class="fill-muted text-[10px]">Hoy</text>
            </svg>
            <p class="text-meta text-muted">Línea gris: pedidos por semana de las últimas {{ semanasHistoria() }} semanas. Línea punteada: pronóstico, con la banda en la que cae 8 de cada 10 semanas.</p>
            <div class="rounded-xl border border-line overflow-hidden">
              <div class="overflow-x-auto">
                <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[480px]">
                  <thead><tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                    <th class="py-2 px-3">Semana</th><th class="py-2 px-3 text-right">Pronóstico</th><th class="py-2 px-3 text-right">Mínimo</th><th class="py-2 px-3 text-right">Máximo</th>
                  </tr></thead>
                  <tbody class="divide-y divide-slate-100">
                    @for (s of p.pronostico; track s.lunes) {
                      <tr>
                        <td class="py-2 px-3 text-xs whitespace-nowrap">Sem {{ s.semana }} · {{ s.lunes | date: 'dd/MM/yyyy' }}</td>
                        <td class="py-2 px-3 text-xs text-right font-mono font-semibold">{{ s.cantidad | number: '1.0-2' }} {{ p.unidad }}</td>
                        <td class="py-2 px-3 text-xs text-right font-mono text-muted">{{ s.inferior | number: '1.0-2' }}</td>
                        <td class="py-2 px-3 text-xs text-right font-mono text-muted">{{ s.superior | number: '1.0-2' }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            </div>
          </section>
        } @else {
          <p class="text-xs text-muted bg-white rounded-xl border border-line p-6 text-center">
            {{ errorPronostico() || 'No hay productos terminados con pedidos en las últimas 26 semanas para pronosticar.' }}
          </p>
        }
      }

      @if (pestana() === 'parametros') {
        <div class="bg-white rounded-xl border border-line p-3 shadow-xs flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <p class="text-xs text-muted">Con el consumo de las últimas 26 semanas, el plazo y la clase ABC de cada artículo (A 98 %, B 95 %, C 90 % de nivel de servicio).</p>
          @if (puedeEditarArticulos()) {
            <button type="button" (click)="calcular()" [disabled]="calculando()"
              class="inline-flex items-center gap-1.5 h-8 px-3.5 bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg text-xs font-semibold cursor-pointer disabled:opacity-60 shrink-0">
              <i class="pi pi-sparkles text-xs"></i>{{ calculando() ? 'Calculando…' : 'Calcular sugerencias' }}
            </button>
          }
        </div>
        <div class="bg-white rounded-xl border border-line shadow-xs overflow-hidden">
          <div class="overflow-x-auto">
            <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[820px]">
              <thead><tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                <th class="py-2.5 px-3">Artículo</th><th class="py-2.5 px-3 text-right">Stock de seguridad</th>
                <th class="py-2.5 px-3 text-right">Punto de reorden</th><th class="py-2.5 px-3 text-right">Lote mínimo</th>
                <th class="py-2.5 px-3">Por qué</th><th class="py-2.5 px-3 text-right">Decisión</th>
              </tr></thead>
              <tbody class="divide-y divide-slate-100">
                @for (s of sugerencias(); track s.id) {
                  <tr class="align-top">
                    <td class="py-2.5 px-3 text-xs"><span class="font-mono font-semibold">{{ s.codigo }}</span>
                      <span class="block text-muted line-clamp-1">{{ s.descripcion }}</span></td>
                    <td class="py-2.5 px-3 text-xs text-right font-mono whitespace-nowrap">{{ s.stockSeguridadActual | number: '1.0-2' }} → <strong>{{ s.stockSeguridadSugerido | number: '1.0-2' }}</strong></td>
                    <td class="py-2.5 px-3 text-xs text-right font-mono whitespace-nowrap">{{ s.puntoReordenActual | number: '1.0-2' }} → <strong>{{ s.puntoReordenSugerido | number: '1.0-2' }}</strong></td>
                    <td class="py-2.5 px-3 text-xs text-right font-mono whitespace-nowrap">{{ s.loteMinimoActual | number: '1.0-2' }} → <strong>{{ s.loteMinimoSugerido | number: '1.0-2' }}</strong></td>
                    <td class="py-2.5 px-3 text-meta text-muted max-w-xs">{{ s.motivo }}</td>
                    <td class="py-2.5 px-3 text-right whitespace-nowrap">
                      @if (puedeEditarArticulos()) {
                        <button type="button" (click)="resolver(s, 'descartar')" [disabled]="ocupado() === s.id"
                          class="px-2.5 py-1.5 text-meta font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg cursor-pointer">Descartar</button>
                        <button type="button" (click)="resolver(s, 'aceptar')" [disabled]="ocupado() === s.id"
                          class="ml-1 px-2.5 py-1.5 text-meta font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer">Aceptar</button>
                      }
                    </td>
                  </tr>
                } @empty {
                  <tr><td colspan="6" class="py-10 text-center text-xs text-muted">
                    {{ calculando() ? 'Calculando…' : 'No hay sugerencias pendientes. Pulsa «Calcular sugerencias» para revisar los parámetros con el consumo reciente.' }}
                  </td></tr>
                }
              </tbody>
            </table>
          </div>
        </div>
      }

      @if (pestana() === 'anomalias') {
        <div class="bg-white rounded-xl border border-line p-3 shadow-xs flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <p class="text-xs text-muted">Consumos semanales fuera de lo habitual (últimas 4 semanas) y entregas de proveedores que tardaron más del doble de lo pactado. Se revisa sola cada mañana.</p>
          <button type="button" (click)="detectar()" [disabled]="detectando()"
            class="inline-flex items-center gap-1.5 h-8 px-3.5 bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg text-xs font-semibold cursor-pointer disabled:opacity-60 shrink-0">
            <i class="pi pi-search text-xs"></i>{{ detectando() ? 'Revisando…' : 'Revisar ahora' }}
          </button>
        </div>
        <ul class="space-y-2">
          @for (a of anomalias(); track a.id) {
            <li class="bg-white rounded-xl border p-3 shadow-xs flex flex-col sm:flex-row sm:items-center justify-between gap-2"
              [class.border-amber-200]="!a.revisada" [class.border-line]="a.revisada" [class.opacity-70]="a.revisada">
              <div class="min-w-0">
                <p class="text-xs font-semibold text-ink">
                  <i class="pi text-meta mr-1" [class]="a.tipo === 'CONSUMO' ? 'pi-chart-line' : 'pi-truck'"></i>
                  {{ a.tipo === 'CONSUMO' ? 'Consumo fuera de lo normal' : 'Plazo de proveedor fuera de lo normal' }}
                  <span class="text-muted font-normal">· {{ a.periodo | date: 'dd/MM/yyyy' }}</span>
                </p>
                <p class="text-xs text-muted mt-0.5">{{ a.descripcion }}</p>
              </div>
              @if (!a.revisada) {
                <button type="button" (click)="revisada(a)" class="px-2.5 py-1.5 text-meta font-semibold text-ink border border-line hover:bg-slate-50 rounded-lg cursor-pointer self-start sm:self-auto shrink-0">Marcar revisada</button>
              } @else {
                <span class="text-meta text-muted shrink-0">Revisada</span>
              }
            </li>
          } @empty {
            <li class="bg-white rounded-xl border border-line p-8 text-center text-xs text-muted">{{ detectando() ? 'Revisando…' : 'Sin anomalías detectadas. Pulsa «Revisar ahora» para buscar.' }}</li>
          }
        </ul>
      }
    </div>
  `,
})
export class InteligenciaArtificialPage implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly mensajes = inject(MessageService);
  private readonly ruta = inject(ActivatedRoute);
  private readonly url = `${environment.apiUrl}/api/ia`;

  readonly pestana = signal<Pestana>('pronostico');
  readonly productos = signal<PronosticoArticulo[]>([]);
  readonly productoId = signal<number | null>(null);
  readonly semanas = signal(8);
  readonly semanasHistoria = signal(26);
  readonly motor = signal('');
  readonly cargandoPronostico = signal(false);
  readonly errorPronostico = signal<string | null>(null);
  readonly aplicando = signal(false);
  readonly sugerencias = signal<Sugerencia[]>([]);
  readonly calculando = signal(false);
  readonly ocupado = signal<number | null>(null);
  readonly anomalias = signal<Anomalia[]>([]);
  readonly detectando = signal(false);

  readonly puedeVerMps = computed(() => this.auth.hasPermission(Permissions.MPS_CONSULTAR));
  readonly puedeEditarMps = computed(() => this.auth.hasPermission(Permissions.MPS_EDITAR));
  readonly puedeVerArticulos = computed(() => this.auth.hasPermission(Permissions.ARTICULOS_CONSULTAR));
  readonly puedeEditarArticulos = computed(() => this.auth.hasPermission(Permissions.ARTICULOS_EDITAR));
  readonly puedeVerReportes = computed(() => this.auth.hasPermission(Permissions.REPORTES_CONSULTAR));

  readonly pestanas = computed(() => [
    ...(this.puedeVerMps() ? [{ clave: 'pronostico' as Pestana, etiqueta: 'Pronóstico de demanda' }] : []),
    ...(this.puedeVerArticulos() ? [{ clave: 'parametros' as Pestana, etiqueta: 'Parámetros sugeridos' }] : []),
    ...(this.puedeVerReportes() ? [{ clave: 'anomalias' as Pestana, etiqueta: 'Anomalías' }] : []),
  ]);

  readonly horizontes = [4, 8, 12].map((v) => ({ value: v, label: `${v} semanas` }));
  readonly opcionesProducto = computed(() => this.productos().map((p) => ({ id: p.articuloId, etiqueta: `${p.codigo} · ${p.descripcion}` })));
  readonly producto = computed(() => this.productos().find((p) => p.articuloId === this.productoId()) ?? null);

  /** Gráfico en SVG: historia, pronóstico y banda del 80 %. */
  readonly grafico = computed(() => {
    const p = this.producto();
    const vacio = { ancho: 600, historia: '', futuro: '', banda: '', corte: 0 };
    if (!p) return vacio;
    const puntos = [...p.historial, ...p.pronostico];
    const ancho = 600;
    const max = Math.max(1, ...puntos.map((x) => x.superior ?? x.cantidad));
    const paso = (ancho - 20) / Math.max(1, puntos.length - 1);
    const y = (v: number) => 200 - (v / max) * 180;
    const x = (i: number) => 10 + i * paso;
    const n = p.historial.length;
    const historia = p.historial.map((h, i) => `${x(i)},${y(h.cantidad)}`).join(' ');
    const futuro = [`${x(n - 1)},${y(p.historial[n - 1]?.cantidad ?? 0)}`, ...p.pronostico.map((f, i) => `${x(n + i)},${y(f.cantidad)}`)].join(' ');
    const banda = [
      ...p.pronostico.map((f, i) => `${x(n + i)},${y(f.superior ?? f.cantidad)}`),
      ...p.pronostico.map((f, i) => `${x(n + i)},${y(f.inferior ?? f.cantidad)}`).reverse(),
    ].join(' ');
    return { ancho, historia, futuro, banda, corte: x(n) - paso / 2 };
  });

  ngOnInit(): void {
    const pedida = this.ruta.snapshot.queryParamMap.get('pestana') as Pestana | null;
    const disponibles = this.pestanas().map((p) => p.clave);
    this.abrir(pedida && disponibles.includes(pedida) ? pedida : disponibles[0] ?? 'pronostico');
  }

  abrir(p: Pestana): void {
    this.pestana.set(p);
    if (p === 'pronostico' && !this.productos().length) this.cargarPronostico();
    if (p === 'parametros') this.cargarSugerencias();
    if (p === 'anomalias') this.cargarAnomalias();
  }

  metodo(p: PronosticoArticulo): string {
    return METODO[p.metodo];
  }

  cambiarSemanas(s: number): void {
    this.semanas.set(s);
    this.cargarPronostico();
  }

  cargarPronostico(): void {
    this.cargandoPronostico.set(true);
    this.errorPronostico.set(null);
    this.http.get<{ motor: string; semanasHistoria: number; articulos: PronosticoArticulo[] }>(`${this.url}/pronostico`, { params: { semanas: this.semanas() } }).subscribe({
      next: (r) => {
        this.productos.set(r.articulos);
        this.motor.set(r.motor);
        this.semanasHistoria.set(r.semanasHistoria);
        if (!r.articulos.some((a) => a.articuloId === this.productoId())) this.productoId.set(r.articulos[0]?.articuloId ?? null);
        this.cargandoPronostico.set(false);
      },
      error: (e) => {
        this.errorPronostico.set(mensajeError(e, 'No se pudo calcular el pronóstico.'));
        this.cargandoPronostico.set(false);
      },
    });
  }

  aplicar(p: PronosticoArticulo): void {
    this.aplicando.set(true);
    this.http.post<{ semanas: number }>(`${this.url}/pronostico/aplicar`, {
      articuloId: p.articuloId,
      semanas: p.pronostico.map((s) => ({ anio: s.anio, semana: s.semana, cantidad: s.cantidad })),
    }).subscribe({
      next: (r) => {
        this.aplicando.set(false);
        this.mensajes.add({ severity: 'success', summary: 'Llevado al plan maestro', detail: `${p.codigo}: ${r.semanas} semanas con el pronóstico como propuesta. Revísalo en Demanda y MPS.` });
      },
      error: (e) => {
        this.aplicando.set(false);
        this.mensajes.add({ severity: 'error', summary: 'No se llevó', detail: mensajeError(e, 'Inténtalo de nuevo.') });
      },
    });
  }

  cargarSugerencias(): void {
    this.http.get<Sugerencia[]>(`${this.url}/parametros`).subscribe({
      next: (s) => this.sugerencias.set(s),
      error: (e) => this.mensajes.add({ severity: 'error', summary: 'Parámetros', detail: mensajeError(e, 'No se pudieron leer las sugerencias.') }),
    });
  }

  calcular(): void {
    this.calculando.set(true);
    this.http.post<Sugerencia[]>(`${this.url}/parametros/calcular`, {}).subscribe({
      next: (s) => {
        this.calculando.set(false);
        this.sugerencias.set(s);
        this.mensajes.add({ severity: 'success', summary: 'Sugerencias al día', detail: s.length ? `${s.length} artículos con parámetros para revisar.` : 'Los parámetros actuales ya coinciden con el consumo.' });
      },
      error: (e) => {
        this.calculando.set(false);
        this.mensajes.add({ severity: 'error', summary: 'No se calcularon', detail: mensajeError(e, 'Inténtalo de nuevo.') });
      },
    });
  }

  resolver(s: Sugerencia, accion: 'aceptar' | 'descartar'): void {
    this.ocupado.set(s.id);
    this.http.post(`${this.url}/parametros/${s.id}/${accion}`, {}).subscribe({
      next: () => {
        this.ocupado.set(null);
        this.sugerencias.update((l) => l.filter((x) => x.id !== s.id));
        this.mensajes.add({ severity: 'success', summary: accion === 'aceptar' ? 'Parámetros aplicados' : 'Sugerencia descartada', detail: s.codigo });
      },
      error: (e) => {
        this.ocupado.set(null);
        this.mensajes.add({ severity: 'error', summary: 'No se pudo', detail: mensajeError(e, 'Inténtalo de nuevo.') });
      },
    });
  }

  cargarAnomalias(): void {
    this.http.get<Anomalia[]>(`${this.url}/anomalias`).subscribe({
      next: (a) => this.anomalias.set(a),
      error: (e) => this.mensajes.add({ severity: 'error', summary: 'Anomalías', detail: mensajeError(e, 'No se pudieron leer.') }),
    });
  }

  detectar(): void {
    this.detectando.set(true);
    this.http.post<{ nuevas: number; anomalias: Anomalia[] }>(`${this.url}/anomalias/detectar`, {}).subscribe({
      next: (r) => {
        this.detectando.set(false);
        this.anomalias.set(r.anomalias);
        this.mensajes.add({ severity: r.nuevas ? 'warn' : 'success', summary: r.nuevas ? `${r.nuevas} anomalías nuevas` : 'Nada fuera de lo normal', detail: r.nuevas ? 'También se avisaron en Notificaciones.' : 'El consumo y los plazos están dentro de lo habitual.' });
      },
      error: (e) => {
        this.detectando.set(false);
        this.mensajes.add({ severity: 'error', summary: 'No se revisó', detail: mensajeError(e, 'Inténtalo de nuevo.') });
      },
    });
  }

  revisada(a: Anomalia): void {
    this.http.post<Anomalia>(`${this.url}/anomalias/${a.id}/revisada`, {}).subscribe({
      next: (r) => this.anomalias.update((l) => l.map((x) => (x.id === r.id ? r : x))),
      error: (e) => this.mensajes.add({ severity: 'error', summary: 'No se marcó', detail: mensajeError(e, 'Inténtalo de nuevo.') }),
    });
  }
}

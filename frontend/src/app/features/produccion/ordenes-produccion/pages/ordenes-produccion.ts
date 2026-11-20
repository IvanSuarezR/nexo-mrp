import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { MessageService } from 'primeng/api';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { DesdeMrpDialog } from '../components/desde-mrp-dialog';
import { OrdenProduccionDetalleDialog } from '../components/orden-produccion-detalle-dialog';
import { OrdenProduccionFormDialog } from '../components/orden-produccion-form-dialog';
import {
  ESTADO_OP,
  EstadoOrdenProduccion,
  mensajeError,
  OpcionesProduccion,
  OrdenProduccion,
  ReporteMermas,
} from '../models/orden-produccion.models';
import { OrdenesProduccionService } from '../services/ordenes-produccion.service';

type Pestana = 'ordenes' | 'mermas';

/** HU-30 a HU-33: órdenes de producción y merma real contra la teórica. Patrón de listado. */
@Component({
  selector: 'app-ordenes-produccion-page',
  standalone: true,
  imports: [
    DatePipe,
    DecimalPipe,
    FormsModule,
    SelectModule,
    TooltipModule,
    OrdenProduccionFormDialog,
    DesdeMrpDialog,
    OrdenProduccionDetalleDialog,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-[calc(100vh-64px)] w-full bg-app-bg p-4 sm:p-5 lg:p-6 space-y-4">
      <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <div class="flex items-center gap-2">
            <h1 class="text-lg sm:text-xl font-bold text-ink tracking-tight">Órdenes de producción</h1>
            <span class="px-2 py-0.5 text-meta font-semibold rounded-full bg-slate-100 text-muted border border-slate-200 font-mono">
              {{ filtradas().length }}
            </span>
          </div>
          <p class="text-xs text-muted mt-0.5">
            Fabrica con la lista de materiales vigente: libera cuando hay componentes y cierra con lo producido.
          </p>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <button type="button" (click)="cargar()" pTooltip="Recargar órdenes" tooltipPosition="bottom"
            aria-label="Recargar órdenes"
            class="inline-flex items-center justify-center w-8 h-8 bg-white hover:bg-slate-50 border border-line text-muted hover:text-ink rounded-lg shadow-2xs transition-all cursor-pointer shrink-0">
            <i class="pi pi-refresh text-xs" [class.animate-spin]="cargando()"></i>
          </button>
          @if (puedeCrear()) {
            <button type="button" (click)="mostrarMrp.set(true)"
              class="inline-flex items-center gap-1.5 h-8 px-3.5 bg-white hover:bg-slate-50 border border-line text-ink rounded-lg text-xs font-semibold shadow-2xs transition-all cursor-pointer">
              <i class="pi pi-sitemap text-xs"></i><span>Generar desde el MRP</span>
            </button>
            <button type="button" (click)="mostrarNueva.set(true)"
              class="inline-flex items-center gap-1.5 h-8 px-3.5 bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg text-xs font-semibold shadow-xs transition-all cursor-pointer">
              <i class="pi pi-plus text-xs"></i><span>Nueva orden</span>
            </button>
          }
        </div>
      </div>

      @if (error(); as err) {
        <div role="alert" class="flex items-center justify-between gap-3 bg-red-50 border border-red-200 text-red-700 rounded-xl px-4 py-2.5 text-xs">
          <span class="flex items-center gap-2"><i class="pi pi-exclamation-circle"></i>{{ err }}</span>
          <button type="button" (click)="cargar()" class="font-semibold underline cursor-pointer">Reintentar</button>
        </div>
      }

      <div class="grid grid-cols-2 lg:grid-cols-4 gap-3">
        @for (k of indicadores(); track k.etiqueta) {
          <div class="bg-white rounded-xl border border-line p-3 shadow-xs">
            <p class="text-meta font-semibold text-muted uppercase tracking-wide">{{ k.etiqueta }}</p>
            <p class="text-xl font-bold text-ink font-mono mt-0.5">{{ k.valor }}</p>
          </div>
        }
      </div>

      <div class="flex gap-1 border-b border-line" role="tablist">
        <button type="button" role="tab" [attr.aria-selected]="pestana() === 'ordenes'" (click)="pestana.set('ordenes')"
          class="px-3 py-2 text-xs font-semibold border-b-2 -mb-px cursor-pointer"
          [class]="pestana() === 'ordenes' ? 'border-brand text-brand' : 'border-transparent text-muted hover:text-ink'">
          Órdenes
        </button>
        <button type="button" role="tab" [attr.aria-selected]="pestana() === 'mermas'" (click)="abrirMermas()"
          class="px-3 py-2 text-xs font-semibold border-b-2 -mb-px cursor-pointer"
          [class]="pestana() === 'mermas' ? 'border-brand text-brand' : 'border-transparent text-muted hover:text-ink'">
          Merma real vs. teórica
        </button>
      </div>

      @if (pestana() === 'ordenes') {
        <div class="bg-white rounded-xl border border-line p-3 shadow-xs">
          <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-12 gap-2.5 items-end">
            <div class="lg:col-span-6 relative">
              <i class="pi pi-search absolute left-3 top-1/2 -translate-y-1/2 text-muted text-xs"></i>
              <input type="text" [ngModel]="busqueda()" (ngModelChange)="busqueda.set($event)"
                placeholder="Código de orden o artículo" aria-label="Buscar órdenes por código o artículo"
                class="w-full h-9 pl-8 pr-3 bg-slate-50 border border-line rounded-lg text-xs text-ink placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-brand/20 focus:border-brand focus:bg-white" />
            </div>
            <div class="lg:col-span-4">
              <p-select inputId="filtro-op-estado" [options]="estados" [ngModel]="estado()" (ngModelChange)="estado.set($event)"
                optionLabel="label" optionValue="value" placeholder="Todos los estados" ariaLabel="Filtrar por estado"
                class="w-full" size="small" />
            </div>
            <div class="lg:col-span-2">
              <button type="button" (click)="limpiar()" aria-label="Limpiar filtros" pTooltip="Limpiar filtros"
                class="w-full h-9 inline-flex items-center justify-center bg-slate-100 hover:bg-slate-200 text-muted hover:text-ink rounded-lg cursor-pointer">
                <i class="pi pi-filter-slash text-xs"></i>
              </button>
            </div>
          </div>
        </div>

        <div class="bg-white rounded-xl border border-line shadow-xs overflow-hidden">
          <div class="overflow-x-auto">
            <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[820px]">
              <thead>
                <tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                  <th class="py-2.5 px-3.5">Orden</th>
                  <th class="py-2.5 px-3.5">Artículo</th>
                  <th class="py-2.5 px-3.5 text-right">Cantidad</th>
                  <th class="py-2.5 px-3.5 text-right">Producida</th>
                  <th class="py-2.5 px-3.5">Inicio</th>
                  <th class="py-2.5 px-3.5">Entrega</th>
                  <th class="py-2.5 px-3.5 text-center">Estado</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @if (cargando() && !ordenes().length) {
                  <tr><td colspan="7" class="py-10 text-center text-xs text-muted">Cargando órdenes…</td></tr>
                }
                @for (o of filtradas(); track o.id) {
                  <tr tabindex="0" (click)="abrir(o)" (keydown.enter)="abrir(o)"
                    class="hover:bg-slate-50/80 cursor-pointer focus:outline-none focus:bg-brand-soft">
                    <td class="py-2.5 px-3.5 text-xs font-mono font-semibold text-brand whitespace-nowrap">{{ o.codigo }}</td>
                    <td class="py-2.5 px-3.5 text-xs">
                      <span class="font-mono font-semibold text-ink">{{ o.articuloCodigo }}</span>
                      <span class="block text-muted line-clamp-1">{{ o.articuloDescripcion }}</span>
                    </td>
                    <td class="py-2.5 px-3.5 text-xs text-right font-mono text-ink whitespace-nowrap">
                      {{ o.cantidadPlanificada | number: '1.0-4' }} {{ o.unidad }}
                    </td>
                    <td class="py-2.5 px-3.5 text-xs text-right font-mono text-ink whitespace-nowrap">{{ o.cantidadProducida | number: '1.0-4' }}</td>
                    <td class="py-2.5 px-3.5 text-xs font-mono text-muted whitespace-nowrap">{{ o.fechaInicio | date: 'dd/MM/yyyy' }}</td>
                    <td class="py-2.5 px-3.5 text-xs font-mono whitespace-nowrap" [class.text-red-700]="o.atrasada" [class.font-semibold]="o.atrasada">
                      {{ o.fechaEntrega | date: 'dd/MM/yyyy' }}
                      @if (o.atrasada) { <span class="block text-meta">Atrasada</span> }
                    </td>
                    <td class="py-2.5 px-3.5 text-center">
                      <span class="inline-flex px-2.5 py-0.5 rounded-full text-meta font-semibold border whitespace-nowrap" [class]="estadoClase(o.estado)">
                        {{ estadoLabel(o.estado) }}
                      </span>
                    </td>
                  </tr>
                } @empty {
                  @if (!cargando()) {
                    <tr>
                      <td colspan="7" class="py-12 text-center">
                        <i class="pi pi-cog text-2xl text-muted"></i>
                        <p class="text-sm font-semibold text-ink mt-2">
                          {{ ordenes().length ? 'Ninguna orden coincide con los filtros' : 'Todavía no hay órdenes de producción' }}
                        </p>
                        <p class="text-xs text-muted mt-1">
                          {{ ordenes().length ? 'Cambia la búsqueda o el estado.' : 'Créala a mano o conviértela desde las órdenes planificadas del MRP.' }}
                        </p>
                        @if (ordenes().length) {
                          <button type="button" (click)="limpiar()" class="mt-3 text-xs font-semibold text-brand underline cursor-pointer">Limpiar filtros</button>
                        } @else if (puedeCrear()) {
                          <button type="button" (click)="mostrarMrp.set(true)" class="mt-3 text-xs font-semibold text-brand underline cursor-pointer">Generar desde el MRP</button>
                        }
                      </td>
                    </tr>
                  }
                }
              </tbody>
            </table>
          </div>
        </div>
      } @else {
        <div class="bg-white rounded-xl border border-line p-3 shadow-xs">
          <div class="grid grid-cols-1 sm:grid-cols-3 gap-2.5 items-end">
            <div>
              <label for="mermas-desde" class="block text-meta font-semibold text-muted uppercase tracking-wide mb-0.5">Desde</label>
              <input id="mermas-desde" type="date" [ngModel]="mermasDesde()" (ngModelChange)="mermasDesde.set($event)"
                class="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink" />
            </div>
            <div>
              <label for="mermas-hasta" class="block text-meta font-semibold text-muted uppercase tracking-wide mb-0.5">Hasta</label>
              <input id="mermas-hasta" type="date" [ngModel]="mermasHasta()" (ngModelChange)="mermasHasta.set($event)"
                class="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink" />
            </div>
            <button type="button" (click)="cargarMermas()"
              class="h-9 inline-flex items-center justify-center gap-1.5 bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg text-xs font-semibold cursor-pointer">
              <i class="pi pi-chart-bar text-xs"></i>Ver mermas
            </button>
          </div>
          <p class="text-meta text-muted mt-2">
            La merma teórica es la de la lista de materiales; la real sale de lo que se consumió al cerrar cada orden.
            Un desvío positivo es material que se pierde de más.
          </p>
        </div>
        <div class="bg-white rounded-xl border border-line shadow-xs overflow-hidden">
          <div class="overflow-x-auto">
            <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[760px]">
              <thead>
                <tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                  <th class="py-2.5 px-3.5">Componente</th>
                  <th class="py-2.5 px-3.5 text-center">Órdenes</th>
                  <th class="py-2.5 px-3.5 text-right">Teórico</th>
                  <th class="py-2.5 px-3.5 text-right">Real</th>
                  <th class="py-2.5 px-3.5 text-right">Merma teórica</th>
                  <th class="py-2.5 px-3.5 text-right">Merma real</th>
                  <th class="py-2.5 px-3.5 text-right">Desvío</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @for (m of mermas()?.componentes ?? []; track m.articuloId) {
                  <tr>
                    <td class="py-2.5 px-3.5 text-xs"><span class="font-mono font-semibold text-ink">{{ m.codigo }}</span>
                      <span class="block text-muted line-clamp-1">{{ m.descripcion }}</span></td>
                    <td class="py-2.5 px-3.5 text-xs text-center font-mono">{{ m.ordenes }}</td>
                    <td class="py-2.5 px-3.5 text-xs text-right font-mono whitespace-nowrap">{{ m.cantidadTeorica | number: '1.0-4' }} {{ m.unidad }}</td>
                    <td class="py-2.5 px-3.5 text-xs text-right font-mono whitespace-nowrap">{{ m.cantidadReal | number: '1.0-4' }} {{ m.unidad }}</td>
                    <td class="py-2.5 px-3.5 text-xs text-right font-mono">{{ m.mermaTeorica | number: '1.2-2' }} %</td>
                    <td class="py-2.5 px-3.5 text-xs text-right font-mono">{{ m.mermaReal | number: '1.2-2' }} %</td>
                    <td class="py-2.5 px-3.5 text-xs text-right font-mono font-semibold whitespace-nowrap"
                      [class.text-red-700]="m.desvio > 0" [class.text-emerald-700]="m.desvio < 0">
                      {{ m.desvio > 0 ? '+' : '' }}{{ m.desvio | number: '1.2-2' }} pts
                    </td>
                  </tr>
                } @empty {
                  <tr><td colspan="7" class="py-10 text-center text-xs text-muted">
                    {{ cargandoMermas() ? 'Calculando mermas…' : 'No hay cierres de producción en ese período.' }}
                  </td></tr>
                }
              </tbody>
            </table>
          </div>
        </div>
      }

      <app-orden-produccion-form-dialog [visible]="mostrarNueva()" (visibleChange)="mostrarNueva.set($event)"
        [opciones]="opciones()" (creada)="alCrear($event)" />
      <app-desde-mrp-dialog [visible]="mostrarMrp()" (visibleChange)="mostrarMrp.set($event)"
        [opciones]="opciones()" (convertidas)="alConvertir($event)" />
      <app-orden-produccion-detalle-dialog [visible]="detalleId() !== null" (visibleChange)="!$event && detalleId.set(null)"
        [ordenId]="detalleId()" (cambio)="alCambiar($event)" />
    </div>
  `,
})
export class OrdenesProduccionPage implements OnInit {
  private readonly service = inject(OrdenesProduccionService);
  private readonly auth = inject(AuthService);
  private readonly mensajes = inject(MessageService);
  private readonly ruta = inject(ActivatedRoute);

  readonly ordenes = signal<OrdenProduccion[]>([]);
  readonly cargando = signal(false);
  readonly error = signal<string | null>(null);
  readonly busqueda = signal('');
  readonly estado = signal<EstadoOrdenProduccion | null>(null);
  readonly pestana = signal<Pestana>('ordenes');
  readonly opciones = signal<OpcionesProduccion | null>(null);
  readonly mostrarNueva = signal(false);
  readonly mostrarMrp = signal(false);
  readonly detalleId = signal<number | null>(null);
  readonly mermas = signal<ReporteMermas | null>(null);
  readonly cargandoMermas = signal(false);
  readonly mermasDesde = signal<string>('');
  readonly mermasHasta = signal<string>('');

  readonly puedeCrear = computed(() => this.auth.hasPermission(Permissions.PRODUCCION_CREAR));

  readonly estados: { value: EstadoOrdenProduccion | null; label: string }[] = [
    { value: null, label: 'Todos los estados' },
    ...(Object.keys(ESTADO_OP) as EstadoOrdenProduccion[]).map((value) => ({ value, label: ESTADO_OP[value].label })),
  ];

  readonly filtradas = computed(() => {
    const texto = this.busqueda().trim().toLowerCase();
    const estado = this.estado();
    return this.ordenes().filter(
      (o) =>
        (!estado || o.estado === estado) &&
        (!texto ||
          o.codigo.toLowerCase().includes(texto) ||
          o.articuloCodigo.toLowerCase().includes(texto) ||
          o.articuloDescripcion.toLowerCase().includes(texto)),
    );
  });

  readonly indicadores = computed(() => {
    const lista = this.ordenes();
    const abiertas = lista.filter((o) => o.estado === 'PLANIFICADA' || o.estado === 'LIBERADA' || o.estado === 'EN_PROCESO');
    return [
      { etiqueta: 'Por liberar', valor: lista.filter((o) => o.estado === 'PLANIFICADA').length },
      { etiqueta: 'En planta', valor: lista.filter((o) => o.estado === 'LIBERADA' || o.estado === 'EN_PROCESO').length },
      { etiqueta: 'Atrasadas', valor: abiertas.filter((o) => o.atrasada).length },
      { etiqueta: 'Cerradas', valor: lista.filter((o) => o.estado === 'CERRADA').length },
    ];
  });

  ngOnInit(): void {
    this.cargar();
    this.service.opciones().subscribe({ next: (o) => this.opciones.set(o), error: () => this.opciones.set(null) });
    const id = Number(this.ruta.snapshot.queryParamMap.get('orden'));
    if (id) this.detalleId.set(id);
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set(null);
    this.service.listar().subscribe({
      next: (lista) => {
        this.ordenes.set(lista);
        this.cargando.set(false);
      },
      error: (e) => {
        this.error.set(mensajeError(e, 'No se pudieron cargar las órdenes de producción.'));
        this.cargando.set(false);
      },
    });
  }

  limpiar(): void {
    this.busqueda.set('');
    this.estado.set(null);
  }

  abrir(o: OrdenProduccion): void {
    this.detalleId.set(o.id);
  }

  abrirMermas(): void {
    this.pestana.set('mermas');
    if (!this.mermas()) this.cargarMermas();
  }

  cargarMermas(): void {
    this.cargandoMermas.set(true);
    this.service.mermas(this.mermasDesde() || null, this.mermasHasta() || null).subscribe({
      next: (r) => {
        this.mermas.set(r);
        this.mermasDesde.set(r.desde);
        this.mermasHasta.set(r.hasta);
        this.cargandoMermas.set(false);
      },
      error: (e) => {
        this.cargandoMermas.set(false);
        this.mensajes.add({ severity: 'error', summary: 'Mermas', detail: mensajeError(e, 'No se pudieron calcular las mermas.') });
      },
    });
  }

  alCrear(o: OrdenProduccion): void {
    this.ordenes.update((lista) => [o, ...lista]);
    this.detalleId.set(o.id);
  }

  alConvertir(creadas: OrdenProduccion[]): void {
    this.ordenes.update((lista) => [...creadas, ...lista]);
  }

  alCambiar(o: OrdenProduccion): void {
    this.ordenes.update((lista) => lista.map((x) => (x.id === o.id ? o : x)));
    this.mermas.set(null);
  }

  estadoLabel(e: EstadoOrdenProduccion): string {
    return ESTADO_OP[e].label;
  }

  estadoClase(e: EstadoOrdenProduccion): string {
    return ESTADO_OP[e].clase;
  }
}

import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { mensajeError } from '@shared/utils/api';
import { MessageService } from 'primeng/api';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { ComprasDesdeMrpDialog } from '../components/compras-desde-mrp-dialog';
import { OrdenCompraDetalleDialog } from '../components/orden-compra-detalle-dialog';
import { OrdenCompraFormDialog } from '../components/orden-compra-form-dialog';
import {
  CALIFICACION_CLASE,
  ESTADO_OC,
  EstadoOrdenCompra,
  EvaluacionProveedor,
  OpcionesCompra,
  OrdenCompra,
} from '../models/orden-compra.models';
import { OrdenesCompraService } from '../services/ordenes-compra.service';

/** HU-26 a HU-29: órdenes de compra, su aprobación y recepción, y la evaluación de proveedores. Patrón de listado. */
@Component({
  selector: 'app-ordenes-compra-page',
  standalone: true,
  imports: [
    DatePipe,
    DecimalPipe,
    FormsModule,
    SelectModule,
    TooltipModule,
    OrdenCompraFormDialog,
    ComprasDesdeMrpDialog,
    OrdenCompraDetalleDialog,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-[calc(100vh-64px)] w-full bg-app-bg p-4 sm:p-5 lg:p-6 space-y-4">
      <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <div class="flex items-center gap-2">
            <h1 class="text-lg sm:text-xl font-bold text-ink tracking-tight">Órdenes de compra</h1>
            <span class="px-2 py-0.5 text-meta font-semibold rounded-full bg-slate-100 text-muted border border-slate-200 font-mono">{{ filtradas().length }}</span>
          </div>
          <p class="text-xs text-muted mt-0.5">Compra a tus proveedores: se aprueba antes de enviarla y se recibe en el almacén.</p>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <button type="button" (click)="cargar()" pTooltip="Recargar órdenes" tooltipPosition="bottom" aria-label="Recargar órdenes"
            class="inline-flex items-center justify-center w-8 h-8 bg-white hover:bg-slate-50 border border-line text-muted hover:text-ink rounded-lg shadow-2xs cursor-pointer shrink-0">
            <i class="pi pi-refresh text-xs" [class.animate-spin]="cargando()"></i>
          </button>
          @if (puedeCrear()) {
            <button type="button" (click)="mostrarMrp.set(true)"
              class="inline-flex items-center gap-1.5 h-8 px-3.5 bg-white hover:bg-slate-50 border border-line text-ink rounded-lg text-xs font-semibold shadow-2xs cursor-pointer">
              <i class="pi pi-sitemap text-xs"></i><span>Generar desde el MRP</span>
            </button>
            <button type="button" (click)="nueva()"
              class="inline-flex items-center gap-1.5 h-8 px-3.5 bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg text-xs font-semibold shadow-xs cursor-pointer">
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
          <button type="button" (click)="estado.set(estado() === k.estado ? null : k.estado)" [attr.aria-pressed]="estado() === k.estado"
            class="text-left bg-white rounded-xl border p-3 shadow-xs cursor-pointer hover:border-brand transition-colors"
            [class.border-brand]="estado() === k.estado" [class.border-line]="estado() !== k.estado">
            <p class="text-meta font-semibold text-muted uppercase tracking-wide">{{ k.etiqueta }}</p>
            <p class="text-xl font-bold text-ink font-mono mt-0.5">{{ k.valor }}</p>
          </button>
        }
      </div>

      <div class="flex gap-1 border-b border-line" role="tablist">
        <button type="button" role="tab" [attr.aria-selected]="pestana() === 'ordenes'" (click)="pestana.set('ordenes')"
          class="px-3 py-2 text-xs font-semibold border-b-2 -mb-px cursor-pointer"
          [class]="pestana() === 'ordenes' ? 'border-brand text-brand' : 'border-transparent text-muted hover:text-ink'">Órdenes</button>
        <button type="button" role="tab" [attr.aria-selected]="pestana() === 'evaluacion'" (click)="abrirEvaluacion()"
          class="px-3 py-2 text-xs font-semibold border-b-2 -mb-px cursor-pointer"
          [class]="pestana() === 'evaluacion' ? 'border-brand text-brand' : 'border-transparent text-muted hover:text-ink'">Evaluación de proveedores</button>
      </div>

      @if (pestana() === 'ordenes') {
        <div class="bg-white rounded-xl border border-line p-3 shadow-xs">
          <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-12 gap-2.5 items-end">
            <div class="lg:col-span-6 relative">
              <i class="pi pi-search absolute left-3 top-1/2 -translate-y-1/2 text-muted text-xs"></i>
              <input type="text" [ngModel]="busqueda()" (ngModelChange)="busqueda.set($event)" placeholder="Código, proveedor o artículo"
                aria-label="Buscar órdenes de compra"
                class="w-full h-9 pl-8 pr-3 bg-slate-50 border border-line rounded-lg text-xs text-ink placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-brand/20 focus:border-brand focus:bg-white" />
            </div>
            <div class="lg:col-span-4">
              <p-select inputId="filtro-oc-estado" [options]="estados" [ngModel]="estado()" (ngModelChange)="estado.set($event)"
                optionLabel="label" optionValue="value" placeholder="Todos los estados" ariaLabel="Filtrar por estado" class="w-full" size="small" />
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
            <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[780px]">
              <thead>
                <tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                  <th class="py-2.5 px-3.5">Orden</th>
                  <th class="py-2.5 px-3.5">Proveedor</th>
                  <th class="py-2.5 px-3.5 text-center">Artículos</th>
                  <th class="py-2.5 px-3.5 text-right">Total</th>
                  <th class="py-2.5 px-3.5">Emisión</th>
                  <th class="py-2.5 px-3.5">Entrega</th>
                  <th class="py-2.5 px-3.5 text-center">Estado</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @if (cargando() && !ordenes().length) {
                  <tr><td colspan="7" class="py-10 text-center text-xs text-muted">Cargando órdenes…</td></tr>
                }
                @for (o of filtradas(); track o.id) {
                  <tr tabindex="0" (click)="detalleId.set(o.id)" (keydown.enter)="detalleId.set(o.id)"
                    class="hover:bg-slate-50/80 cursor-pointer focus:outline-none focus:bg-brand-soft">
                    <td class="py-2.5 px-3.5 text-xs font-mono font-semibold text-brand whitespace-nowrap">{{ o.codigo }}</td>
                    <td class="py-2.5 px-3.5 text-xs text-ink font-semibold">{{ o.proveedor }}
                      @if (o.desdeMrp) { <span class="block text-meta text-muted font-normal">Desde el MRP</span> }
                    </td>
                    <td class="py-2.5 px-3.5 text-xs text-center font-mono">{{ o.lineas.length }}</td>
                    <td class="py-2.5 px-3.5 text-xs text-right font-mono text-ink whitespace-nowrap">{{ o.total | number: '1.2-2' }} {{ o.moneda }}</td>
                    <td class="py-2.5 px-3.5 text-xs font-mono text-muted whitespace-nowrap">{{ o.fechaEmision | date: 'dd/MM/yyyy' }}</td>
                    <td class="py-2.5 px-3.5 text-xs font-mono whitespace-nowrap" [class.text-red-700]="o.atrasada" [class.font-semibold]="o.atrasada">
                      {{ o.fechaEntrega | date: 'dd/MM/yyyy' }}
                      @if (o.atrasada) { <span class="block text-meta">Atrasada</span> }
                    </td>
                    <td class="py-2.5 px-3.5 text-center">
                      <span class="inline-flex px-2.5 py-0.5 rounded-full text-meta font-semibold border whitespace-nowrap" [class]="clase(o.estado)">{{ etiqueta(o.estado) }}</span>
                    </td>
                  </tr>
                } @empty {
                  @if (!cargando()) {
                    <tr><td colspan="7" class="py-12 text-center">
                      <i class="pi pi-shopping-cart text-2xl text-muted"></i>
                      <p class="text-sm font-semibold text-ink mt-2">{{ ordenes().length ? 'Ninguna orden coincide con los filtros' : 'Todavía no hay órdenes de compra' }}</p>
                      <p class="text-xs text-muted mt-1">{{ ordenes().length ? 'Cambia la búsqueda o el estado.' : 'Créala a mano o genérala desde las órdenes planificadas del MRP.' }}</p>
                      @if (ordenes().length) {
                        <button type="button" (click)="limpiar()" class="mt-3 text-xs font-semibold text-brand underline cursor-pointer">Limpiar filtros</button>
                      } @else if (puedeCrear()) {
                        <button type="button" (click)="mostrarMrp.set(true)" class="mt-3 text-xs font-semibold text-brand underline cursor-pointer">Generar desde el MRP</button>
                      }
                    </td></tr>
                  }
                }
              </tbody>
            </table>
          </div>
        </div>
      } @else {
        <p class="text-xs text-muted">
          Puntaje de 0 a 100: la mitad por entregar a tiempo y la mitad por entregar lo pedido. Cuenta las órdenes con
          recepciones y las aprobadas cuya fecha de entrega ya pasó. A desde 90, B desde 75.
        </p>
        <div class="bg-white rounded-xl border border-line shadow-xs overflow-hidden">
          <div class="overflow-x-auto">
            <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[720px]">
              <thead>
                <tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                  <th class="py-2.5 px-3.5">Proveedor</th>
                  <th class="py-2.5 px-3.5 text-center">Órdenes</th>
                  <th class="py-2.5 px-3.5 text-center">Entregas</th>
                  <th class="py-2.5 px-3.5 text-right">A tiempo</th>
                  <th class="py-2.5 px-3.5 text-right">Completo</th>
                  <th class="py-2.5 px-3.5 text-right">Atraso medio</th>
                  <th class="py-2.5 px-3.5 text-center">Puntaje</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @for (e of evaluacion(); track e.proveedorId) {
                  <tr>
                    <td class="py-2.5 px-3.5 text-xs font-semibold text-ink">{{ e.proveedor }}</td>
                    <td class="py-2.5 px-3.5 text-xs text-center font-mono">{{ e.ordenesEvaluadas }}</td>
                    <td class="py-2.5 px-3.5 text-xs text-center font-mono">{{ e.recepciones }}</td>
                    <td class="py-2.5 px-3.5 text-xs text-right font-mono">{{ e.cumplimientoFecha | number: '1.1-1' }} %</td>
                    <td class="py-2.5 px-3.5 text-xs text-right font-mono">{{ e.cumplimientoCantidad | number: '1.1-1' }} %</td>
                    <td class="py-2.5 px-3.5 text-xs text-right font-mono whitespace-nowrap">{{ e.diasAtrasoPromedio | number: '1.0-1' }} días</td>
                    <td class="py-2.5 px-3.5 text-center whitespace-nowrap">
                      <span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-meta font-bold border" [class]="calificacion(e)">
                        {{ e.calificacion }} · {{ e.puntaje | number: '1.0-1' }}
                      </span>
                    </td>
                  </tr>
                } @empty {
                  <tr><td colspan="7" class="py-10 text-center text-xs text-muted">
                    {{ cargandoEvaluacion() ? 'Calculando…' : 'Todavía no hay recepciones para evaluar a los proveedores.' }}
                  </td></tr>
                }
              </tbody>
            </table>
          </div>
        </div>
      }

      <app-orden-compra-form-dialog [visible]="formVisible()" (visibleChange)="formVisible.set($event)"
        [opciones]="opciones()" [orden]="editando()" (guardada)="alGuardar($event)" />
      <app-compras-desde-mrp-dialog [visible]="mostrarMrp()" (visibleChange)="mostrarMrp.set($event)" (convertidas)="alConvertir($event)" />
      <app-orden-compra-detalle-dialog [visible]="detalleId() !== null" (visibleChange)="!$event && detalleId.set(null)"
        [ordenId]="detalleId()" [opciones]="opciones()" (cambio)="alCambiar($event)" (editar)="editar($event)" />
    </div>
  `,
})
export class OrdenesCompraPage implements OnInit {
  private readonly service = inject(OrdenesCompraService);
  private readonly auth = inject(AuthService);
  private readonly mensajes = inject(MessageService);
  private readonly ruta = inject(ActivatedRoute);

  readonly ordenes = signal<OrdenCompra[]>([]);
  readonly cargando = signal(false);
  readonly error = signal<string | null>(null);
  readonly busqueda = signal('');
  readonly estado = signal<EstadoOrdenCompra | 'POR_RECIBIR' | null>(null);
  readonly pestana = signal<'ordenes' | 'evaluacion'>('ordenes');
  readonly opciones = signal<OpcionesCompra | null>(null);
  readonly formVisible = signal(false);
  readonly editando = signal<OrdenCompra | null>(null);
  readonly mostrarMrp = signal(false);
  readonly detalleId = signal<number | null>(null);
  readonly evaluacion = signal<EvaluacionProveedor[]>([]);
  readonly cargandoEvaluacion = signal(false);

  readonly puedeCrear = computed(() => this.auth.hasPermission(Permissions.COMPRAS_CREAR));

  readonly estados: { value: EstadoOrdenCompra | 'POR_RECIBIR' | null; label: string }[] = [
    { value: null, label: 'Todos los estados' },
    { value: 'POR_RECIBIR', label: 'Por recibir (aprobadas y en parte)' },
    ...(Object.keys(ESTADO_OC) as EstadoOrdenCompra[]).map((value) => ({ value, label: ESTADO_OC[value].label })),
  ];

  readonly filtradas = computed(() => {
    const texto = this.busqueda().trim().toLowerCase();
    const estado = this.estado();
    return this.ordenes().filter(
      (o) =>
        (!estado || o.estado === estado || (estado === 'POR_RECIBIR' && (o.estado === 'APROBADA' || o.estado === 'PARCIAL'))) &&
        (!texto ||
          o.codigo.toLowerCase().includes(texto) ||
          o.proveedor.toLowerCase().includes(texto) ||
          o.lineas.some((l) => l.articuloCodigo.toLowerCase().includes(texto) || l.articuloDescripcion.toLowerCase().includes(texto))),
    );
  });

  readonly indicadores = computed(() => {
    const lista = this.ordenes();
    const contar = (e: EstadoOrdenCompra) => lista.filter((o) => o.estado === e).length;
    return [
      { etiqueta: 'Borradores', valor: contar('BORRADOR'), estado: 'BORRADOR' as const },
      { etiqueta: 'Por aprobar', valor: contar('POR_APROBAR'), estado: 'POR_APROBAR' as const },
      { etiqueta: 'Por recibir', valor: contar('APROBADA') + contar('PARCIAL'), estado: 'POR_RECIBIR' as const },
      { etiqueta: 'Recibidas', valor: contar('RECIBIDA'), estado: 'RECIBIDA' as const },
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
        this.error.set(mensajeError(e, 'No se pudieron cargar las órdenes de compra.'));
        this.cargando.set(false);
      },
    });
  }

  limpiar(): void {
    this.busqueda.set('');
    this.estado.set(null);
  }

  nueva(): void {
    this.editando.set(null);
    this.formVisible.set(true);
  }

  editar(o: OrdenCompra): void {
    this.editando.set(o);
    this.detalleId.set(null);
    this.formVisible.set(true);
  }

  abrirEvaluacion(): void {
    this.pestana.set('evaluacion');
    this.cargandoEvaluacion.set(true);
    this.service.evaluacion().subscribe({
      next: (e) => {
        this.evaluacion.set(e);
        this.cargandoEvaluacion.set(false);
      },
      error: (e) => {
        this.cargandoEvaluacion.set(false);
        this.mensajes.add({ severity: 'error', summary: 'Evaluación', detail: mensajeError(e, 'No se pudo calcular la evaluación.') });
      },
    });
  }

  alGuardar(o: OrdenCompra): void {
    this.ordenes.update((lista) => (lista.some((x) => x.id === o.id) ? lista.map((x) => (x.id === o.id ? o : x)) : [o, ...lista]));
    this.detalleId.set(o.id);
  }

  alConvertir(creadas: OrdenCompra[]): void {
    this.ordenes.update((lista) => [...creadas, ...lista]);
  }

  alCambiar(o: OrdenCompra): void {
    this.ordenes.update((lista) => lista.map((x) => (x.id === o.id ? o : x)));
  }

  etiqueta(e: EstadoOrdenCompra): string {
    return ESTADO_OC[e].label;
  }

  clase(e: EstadoOrdenCompra): string {
    return ESTADO_OC[e].clase;
  }

  calificacion(e: EvaluacionProveedor): string {
    return CALIFICACION_CLASE[e.calificacion];
  }
}

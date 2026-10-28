import { CommonModule, DatePipe, DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DialogModule } from 'primeng/dialog';
import { SelectModule } from 'primeng/select';
import { TableModule } from 'primeng/table';
import { TooltipModule } from 'primeng/tooltip';
import { MrpService } from '../../services/mrp.service';
import {
  MensajeExcepcionResponse,
  MrpCorridaResponse,
  MrpMatrizFilaResponse,
  OrdenPlanificadaResponse,
} from '../../models/mrp.models';

type TabDetalle = 'resumen' | 'ordenes' | 'matriz' | 'excepciones';

@Component({
  selector: 'app-corrida-detalle-dialog',
  standalone: true,
  imports: [
    CommonModule,
    DatePipe,
    DecimalPipe,
    FormsModule,
    DialogModule,
    SelectModule,
    TableModule,
    TooltipModule,
  ],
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
      styleClass="w-full max-w-4xl mx-4 !rounded-2xl overflow-hidden shadow-2xl"
    >
      <ng-template #header>
        @if (corrida(); as c) {
          <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3 w-full pr-6">
            <div class="flex items-center gap-3">
              <div class="w-10 h-10 rounded-xl bg-blue-50 border border-blue-100 flex items-center justify-center text-[#1F5FE8] shrink-0">
                <i class="pi pi-file text-base"></i>
              </div>
              <div>
                <div class="flex items-center gap-2">
                  <h2 class="text-base font-bold text-[#0F172A] font-mono tracking-tight">{{ c.codigo }}</h2>
                  <span
                    class="px-2 py-0.5 rounded-full text-[11px] font-semibold tracking-wide"
                    [class.bg-blue-50]="c.tipo === 'OFICIAL'"
                    [class.text-blue-700]="c.tipo === 'OFICIAL'"
                    [class.border]="true"
                    [class.border-blue-200]="c.tipo === 'OFICIAL'"
                    [class.bg-purple-50]="c.tipo === 'SIMULACION'"
                    [class.text-purple-700]="c.tipo === 'SIMULACION'"
                    [class.border-purple-200]="c.tipo === 'SIMULACION'"
                  >
                    {{ c.tipo }}
                  </span>
                  <span
                    class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-medium border"
                    [class.bg-[#DCFCE7]]="c.estado === 'COMPLETADA'"
                    [class.text-emerald-800]="c.estado === 'COMPLETADA'"
                    [class.border-emerald-200]="c.estado === 'COMPLETADA'"
                    [class.bg-[#FEE2E2]]="c.estado === 'FALLIDA'"
                    [class.text-rose-800]="c.estado === 'FALLIDA'"
                    [class.border-rose-200]="c.estado === 'FALLIDA'"
                    [class.bg-[#FEF9C3]]="c.estado === 'EN_PROCESO'"
                    [class.text-amber-800]="c.estado === 'EN_PROCESO'"
                    [class.border-amber-200]="c.estado === 'EN_PROCESO'"
                  >
                    <span
                      class="w-1.5 h-1.5 rounded-full"
                      [class.bg-emerald-500]="c.estado === 'COMPLETADA'"
                      [class.bg-rose-500]="c.estado === 'FALLIDA'"
                      [class.bg-amber-500]="c.estado === 'EN_PROCESO'"
                    ></span>
                    <span>{{ c.estado }}</span>
                  </span>
                </div>
                <p class="text-xs text-[#64748B] mt-0.5">
                  Ejecutado el {{ c.fechaEjecucion | date:'dd/MM/yyyy HH:mm:ss' }}
                </p>
              </div>
            </div>
          </div>
        }
      </ng-template>

      @if (corrida(); as c) {
        <div class="space-y-4">
          <!-- Métricas Resumen -->
          <div class="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div class="p-3 bg-slate-50 border border-[#E2E8F0] rounded-xl flex items-center justify-between">
              <div>
                <p class="text-[11px] text-slate-500 font-medium">Artículos Procesados</p>
                <p class="text-lg font-bold text-[#0F172A] mt-0.5">{{ c.totalArticulosProcesados }}</p>
              </div>
              <div class="w-8 h-8 rounded-lg bg-blue-100/50 text-[#1F5FE8] flex items-center justify-center">
                <i class="pi pi-box text-sm"></i>
              </div>
            </div>

            <div class="p-3 bg-slate-50 border border-[#E2E8F0] rounded-xl flex items-center justify-between">
              <div>
                <p class="text-[11px] text-slate-500 font-medium">Órdenes Planificadas</p>
                <p class="text-lg font-bold text-[#0F172A] mt-0.5">{{ c.totalOrdenesGeneradas }}</p>
              </div>
              <div class="w-8 h-8 rounded-lg bg-emerald-100/50 text-emerald-600 flex items-center justify-center">
                <i class="pi pi-calendar text-sm"></i>
              </div>
            </div>

            <div class="p-3 bg-slate-50 border border-[#E2E8F0] rounded-xl flex items-center justify-between">
              <div>
                <p class="text-[11px] text-slate-500 font-medium">Excepciones / Alertas</p>
                <p class="text-lg font-bold text-[#0F172A] mt-0.5">{{ excepciones().length }}</p>
              </div>
              <div class="w-8 h-8 rounded-lg bg-amber-100/50 text-amber-600 flex items-center justify-center">
                <i class="pi pi-exclamation-triangle text-sm"></i>
              </div>
            </div>
          </div>

          @if (c.observaciones) {
            <div class="p-3 bg-blue-50/50 border border-blue-100 rounded-xl text-xs text-slate-700">
              <span class="font-semibold text-blue-900">Observaciones: </span>
              {{ c.observaciones }}
            </div>
          }

          <!-- Pestañas de Navegación -->
          <div class="flex items-center gap-2 border-b border-[#E2E8F0] pb-2">
            <button
              type="button"
              (click)="tabActiva.set('ordenes')"
              class="px-3.5 py-1.5 rounded-lg text-xs font-semibold transition-all cursor-pointer"
              [class.bg-[#1F5FE8]]="tabActiva() === 'ordenes'"
              [class.text-white]="tabActiva() === 'ordenes'"
              [class.shadow-2xs]="tabActiva() === 'ordenes'"
              [class.text-slate-600]="tabActiva() !== 'ordenes'"
              [class.hover:bg-slate-100]="tabActiva() !== 'ordenes'"
            >
              <i class="pi pi-calendar mr-1.5 text-xs"></i>
              Órdenes Planificadas ({{ ordenes().length }})
            </button>

            <button
              type="button"
              (click)="tabActiva.set('matriz')"
              class="px-3.5 py-1.5 rounded-lg text-xs font-semibold transition-all cursor-pointer"
              [class.bg-[#1F5FE8]]="tabActiva() === 'matriz'"
              [class.text-white]="tabActiva() === 'matriz'"
              [class.shadow-2xs]="tabActiva() === 'matriz'"
              [class.text-slate-600]="tabActiva() !== 'matriz'"
              [class.hover:bg-slate-100]="tabActiva() !== 'matriz'"
            >
              <i class="pi pi-table mr-1.5 text-xs"></i>
              Matriz APICS ({{ matriz().length }})
            </button>

            <button
              type="button"
              (click)="tabActiva.set('excepciones')"
              class="px-3.5 py-1.5 rounded-lg text-xs font-semibold transition-all cursor-pointer"
              [class.bg-[#1F5FE8]]="tabActiva() === 'excepciones'"
              [class.text-white]="tabActiva() === 'excepciones'"
              [class.shadow-2xs]="tabActiva() === 'excepciones'"
              [class.text-slate-600]="tabActiva() !== 'excepciones'"
              [class.hover:bg-slate-100]="tabActiva() !== 'excepciones'"
            >
              <i class="pi pi-exclamation-triangle mr-1.5 text-xs"></i>
              Excepciones ({{ excepciones().length }})
            </button>
          </div>

          <!-- Contenido de Tabs -->
          @if (cargandoTab()) {
            <div class="py-12 flex flex-col items-center justify-center text-slate-400 gap-2">
              <i class="pi pi-spin pi-spinner text-2xl text-[#1F5FE8]"></i>
              <span class="text-xs">Cargando datos...</span>
            </div>
          } @else {
            <!-- Tab Órdenes -->
            @if (tabActiva() === 'ordenes') {
              <div class="space-y-2.5">
                <div class="flex flex-wrap items-center gap-2">
                  <p-select
                    [options]="opcionesTipoOrden"
                    [ngModel]="filtroTipoOrden()"
                    (ngModelChange)="filtroTipoOrden.set($event)"
                    optionLabel="label"
                    optionValue="value"
                    placeholder="Tipo de orden"
                    styleClass="!h-8 text-xs flex items-center min-w-[130px]"
                    size="small"
                  />
                  <p-select
                    [options]="opcionesEstadoOrden"
                    [ngModel]="filtroEstadoOrden()"
                    (ngModelChange)="filtroEstadoOrden.set($event)"
                    optionLabel="label"
                    optionValue="value"
                    placeholder="Estado"
                    styleClass="!h-8 text-xs flex items-center min-w-[130px]"
                    size="small"
                  />
                  <span class="text-[11px] text-slate-500 ml-auto">
                    {{ ordenesFiltradas().length }} de {{ ordenes().length }} órdenes
                  </span>
                </div>

                <div class="border border-[#E2E8F0] rounded-xl overflow-hidden max-h-[340px] overflow-y-auto">
                  <table class="w-full text-xs text-left">
                    <thead class="bg-slate-50 text-[11px] font-semibold text-slate-500 uppercase tracking-wider sticky top-0 border-b border-[#E2E8F0]">
                      <tr>
                        <th class="py-2 px-3">Código</th>
                        <th class="py-2 px-3">Artículo</th>
                        <th class="py-2 px-3">Tipo</th>
                        <th class="py-2 px-3 text-right">Cantidad</th>
                        <th class="py-2 px-3">Liberación</th>
                        <th class="py-2 px-3">Requerida</th>
                        <th class="py-2 px-3">Semana</th>
                        <th class="py-2 px-3">Estado</th>
                      </tr>
                    </thead>
                    <tbody class="divide-y divide-slate-100">
                      @for (o of ordenesFiltradas(); track o.id) {
                        <tr class="hover:bg-slate-50/70">
                          <td class="py-2 px-3 font-mono font-medium text-slate-800">{{ o.articuloCodigo }}</td>
                          <td class="py-2 px-3 text-slate-700">{{ o.articuloDescripcion }}</td>
                          <td class="py-2 px-3">
                            <span
                              class="px-2 py-0.5 rounded-full text-[10px] font-semibold"
                              [class.bg-emerald-50]="o.tipoOrden === 'PRODUCCION'"
                              [class.text-emerald-700]="o.tipoOrden === 'PRODUCCION'"
                              [class.bg-blue-50]="o.tipoOrden === 'COMPRA'"
                              [class.text-blue-700]="o.tipoOrden === 'COMPRA'"
                            >
                              {{ o.tipoOrden }}
                            </span>
                          </td>
                          <td class="py-2 px-3 text-right font-mono font-semibold">{{ o.cantidad | number:'1.0-2' }}</td>
                          <td class="py-2 px-3 text-slate-600">{{ o.fechaLiberacion }}</td>
                          <td class="py-2 px-3 text-slate-600">{{ o.fechaRequerida }}</td>
                          <td class="py-2 px-3 font-mono">W{{ o.semanaPeriodo }}</td>
                          <td class="py-2 px-3">
                            <span class="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-slate-100 text-slate-700">
                              {{ o.estado }}
                            </span>
                          </td>
                        </tr>
                      } @empty {
                        <tr>
                          <td colspan="8" class="text-center py-8 text-slate-400">
                            No se encontraron órdenes planificadas con los filtros seleccionados.
                          </td>
                        </tr>
                      }
                    </tbody>
                  </table>
                </div>
              </div>
            }

            <!-- Tab Matriz APICS (6 métricas estándar) -->
            @if (tabActiva() === 'matriz') {
              <div class="space-y-2.5">
                <div class="flex flex-wrap items-center gap-2">
                  <p-select
                    [options]="articulosOpcionesMatriz()"
                    [ngModel]="filtroArticuloMatriz()"
                    (ngModelChange)="filtroArticuloMatriz.set($event)"
                    optionLabel="label"
                    optionValue="value"
                    placeholder="Filtrar por artículo"
                    styleClass="!h-8 text-xs flex items-center min-w-[220px]"
                    size="small"
                  />
                  <span class="text-[11px] text-slate-500 ml-auto">
                    {{ matrizFiltrada().length }} períodos APICS
                  </span>
                </div>

                <div class="border border-[#E2E8F0] rounded-xl overflow-hidden max-h-[340px] overflow-y-auto">
                  <table class="w-full text-xs text-left">
                    <thead class="bg-slate-50 text-[11px] font-semibold text-slate-500 uppercase tracking-wider sticky top-0 border-b border-[#E2E8F0]">
                      <tr>
                        <th class="py-2 px-3">Artículo</th>
                        <th class="py-2 px-3">Período</th>
                        <th class="py-2 px-3 text-right">Nec. Brutas</th>
                        <th class="py-2 px-3 text-right">Recep. Prog.</th>
                        <th class="py-2 px-3 text-right">Inv. Proy.</th>
                        <th class="py-2 px-3 text-right">Nec. Netas</th>
                        <th class="py-2 px-3 text-right">Recep. Plan.</th>
                        <th class="py-2 px-3 text-right">Liberación</th>
                      </tr>
                    </thead>
                    <tbody class="divide-y divide-slate-100 font-mono">
                      @if (errorMatriz()) {
                        <tr>
                          <td colspan="8" class="text-center py-8 text-rose-600 font-sans" role="alert">
                            No se pudo cargar la matriz MRP. Intenta nuevamente.
                          </td>
                        </tr>
                      } @else {
                        @for (m of matrizFiltrada(); track m.id) {
                          <tr class="hover:bg-slate-50/70">
                            <td class="py-2 px-3 font-sans font-medium text-slate-800" [title]="m.articuloDescripcion">
                              {{ m.articuloCodigo }}
                            </td>
                            <td class="py-2 px-3">Sem {{ m.periodoSemana }} / {{ m.anio }}</td>
                            <td class="py-2 px-3 text-right">{{ m.necesidadesBrutas | number:'1.0-2' }}</td>
                            <td class="py-2 px-3 text-right">{{ m.recepcionesProgramadas | number:'1.0-2' }}</td>
                            <td class="py-2 px-3 text-right font-semibold" [class.text-red-600]="m.inventarioProyectado < 0">
                              {{ m.inventarioProyectado | number:'1.0-2' }}
                            </td>
                            <td class="py-2 px-3 text-right text-blue-700 font-semibold">{{ m.necesidadesNetas | number:'1.0-2' }}</td>
                            <td class="py-2 px-3 text-right text-indigo-700 font-semibold">{{ m.recepcionOrdenesPlanificadas | number:'1.0-2' }}</td>
                            <td class="py-2 px-3 text-right text-emerald-700 font-semibold">{{ m.liberacionOrdenes | number:'1.0-2' }}</td>
                          </tr>
                        } @empty {
                          <tr>
                            <td colspan="8" class="text-center py-8 text-slate-400 font-sans">
                              No hay registros de matriz APICS para el artículo seleccionado.
                            </td>
                          </tr>
                        }
                      }
                    </tbody>
                  </table>
                </div>
              </div>
            }

            <!-- Tab Excepciones -->
            @if (tabActiva() === 'excepciones') {
              <div class="space-y-2.5">
                <div class="flex flex-wrap items-center gap-2">
                  <select
                    aria-label="Filtrar excepciones por tipo"
                    class="h-8 rounded-md border border-slate-200 bg-white px-2 text-xs"
                    [ngModel]="filtroTipoExcepcion()"
                    (ngModelChange)="filtroTipoExcepcion.set($event)"
                  >
                    @for (tipo of opcionesTipoExcepcion; track tipo.value) {
                      <option [value]="tipo.value">{{ tipo.label }}</option>
                    }
                  </select>
                  <select
                    aria-label="Filtrar excepciones por severidad"
                    class="h-8 rounded-md border border-slate-200 bg-white px-2 text-xs"
                    [ngModel]="filtroSeveridadExcepcion()"
                    (ngModelChange)="filtroSeveridadExcepcion.set($event)"
                  >
                    @for (severidad of opcionesSeveridadExcepcion; track severidad.value) {
                      <option [value]="severidad.value">{{ severidad.label }}</option>
                    }
                  </select>
                  <span class="ml-auto text-[11px] text-slate-500">
                    {{ excepcionesFiltradas().length }} mensajes
                  </span>
                </div>
                <div class="border border-[#E2E8F0] rounded-xl overflow-hidden max-h-[360px] overflow-y-auto">
                <table class="w-full text-xs text-left">
                  <thead class="bg-slate-50 text-[11px] font-semibold text-slate-500 uppercase tracking-wider sticky top-0 border-b border-[#E2E8F0]">
                    <tr>
                      <th class="py-2.5 px-3">Artículo</th>
                      <th class="py-2.5 px-3">Tipo de Excepción</th>
                      <th class="py-2.5 px-3">Severidad</th>
                      <th class="py-2.5 px-3">Descripción</th>
                      <th class="py-2.5 px-3">Fecha</th>
                    </tr>
                  </thead>
                  <tbody class="divide-y divide-slate-100">
                    @for (e of excepcionesFiltradas(); track e.id) {
                      <tr class="hover:bg-slate-50/70">
                        <td class="py-2.5 px-3 font-mono font-semibold text-slate-800">{{ e.articuloCodigo }}</td>
                        <td class="py-2.5 px-3">
                          <span class="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-amber-50 text-amber-700 border border-amber-200">
                            {{ e.tipoExcepcion }}
                          </span>
                        </td>
                        <td class="py-2.5 px-3">
                          <span
                            class="px-2 py-0.5 rounded-full text-[10px] font-semibold border"
                            [class.bg-blue-50]="e.severidad === 'INFORMATIVA'"
                            [class.text-blue-700]="e.severidad === 'INFORMATIVA'"
                            [class.border-blue-200]="e.severidad === 'INFORMATIVA'"
                            [class.bg-amber-50]="e.severidad === 'ADVERTENCIA'"
                            [class.text-amber-700]="e.severidad === 'ADVERTENCIA'"
                            [class.border-amber-200]="e.severidad === 'ADVERTENCIA'"
                            [class.bg-rose-50]="e.severidad === 'CRITICA'"
                            [class.text-rose-700]="e.severidad === 'CRITICA'"
                            [class.border-rose-200]="e.severidad === 'CRITICA'"
                          >
                            {{ e.severidad }}
                          </span>
                        </td>
                        <td class="py-2.5 px-3 text-slate-700">{{ e.descripcion }}</td>
                        <td class="py-2.5 px-3 text-slate-500">{{ e.fechaGeneracion | date:'dd/MM/yyyy HH:mm' }}</td>
                      </tr>
                    } @empty {
                      <tr>
                        <td colspan="5" class="text-center py-8 text-slate-400">
                          @if (excepciones().length === 0) {
                            <i class="pi pi-check-circle text-emerald-500 text-lg mb-1 block"></i>
                            No se encontraron excepciones ni alertas en esta corrida.
                          } @else {
                            No hay excepciones que coincidan con los filtros seleccionados.
                          }
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
                </div>
              </div>
            }
          }
        </div>
      }

      <div class="flex justify-end pt-4 mt-2 border-t border-[#E2E8F0]">
        <button
          type="button"
          (click)="cerrar()"
          class="px-4 py-2 border border-[#E2E8F0] hover:bg-slate-100 text-[#0F172A] rounded-lg text-xs font-semibold transition-all cursor-pointer"
        >
          Cerrar
        </button>
      </div>
    </p-dialog>
  `,
})
export class CorridaDetalleDialog {
  private readonly mrpService = inject(MrpService);

  readonly visible = input.required<boolean>();
  readonly visibleChange = output<boolean>();
  readonly corrida = input<MrpCorridaResponse | null>(null);

  readonly tabActiva = signal<TabDetalle>('ordenes');
  readonly cargandoTab = signal(false);
  readonly errorMatriz = signal(false);

  readonly ordenes = signal<OrdenPlanificadaResponse[]>([]);
  readonly matriz = signal<MrpMatrizFilaResponse[]>([]);
  readonly excepciones = signal<MensajeExcepcionResponse[]>([]);

  // Filtros internos de órdenes
  readonly filtroTipoOrden = signal<string>('');
  readonly filtroEstadoOrden = signal<string>('');
  readonly filtroTipoExcepcion = signal('');
  readonly filtroSeveridadExcepcion = signal('');

  readonly opcionesTipoOrden = [
    { label: 'Todos los tipos', value: '' },
    { label: 'Producción', value: 'PRODUCCION' },
    { label: 'Compra', value: 'COMPRA' },
  ];

  readonly opcionesEstadoOrden = [
    { label: 'Todos los estados', value: '' },
    { label: 'Planificada', value: 'PLANIFICADA' },
    { label: 'Liberada', value: 'LIBERADA' },
    { label: 'Cancelada', value: 'CANCELADA' },
  ];

  readonly opcionesTipoExcepcion = [
    { label: 'Todos los tipos', value: '' },
    { label: 'Adelanto', value: 'ORDEN_ADELANTADA' },
    { label: 'Retraso', value: 'ORDEN_RETRASADA' },
    { label: 'Aumento de cantidad', value: 'AUMENTO_CANTIDAD' },
    { label: 'Disminución de cantidad', value: 'DISMINUCION_CANTIDAD' },
    { label: 'Cancelación', value: 'ORDEN_CANCELADA' },
    { label: 'Lead time vencido', value: 'LEAD_TIME_VENCIDO' },
  ];

  readonly opcionesSeveridadExcepcion = [
    { label: 'Todas las severidades', value: '' },
    { label: 'Informativa', value: 'INFORMATIVA' },
    { label: 'Advertencia', value: 'ADVERTENCIA' },
    { label: 'Crítica', value: 'CRITICA' },
  ];

  readonly excepcionesFiltradas = computed(() => {
    let result = this.excepciones();
    const tipo = this.filtroTipoExcepcion();
    const severidad = this.filtroSeveridadExcepcion();
    if (tipo) {
      result = result.filter((e) => e.tipoExcepcion === tipo);
    }
    if (severidad) {
      result = result.filter((e) => e.severidad === severidad);
    }
    return result;
  });

  readonly ordenesFiltradas = computed(() => {
    let result = this.ordenes();
    const tipo = this.filtroTipoOrden();
    const estado = this.filtroEstadoOrden();

    if (tipo) {
      result = result.filter((o) => o.tipoOrden === tipo);
    }
    if (estado) {
      result = result.filter((o) => o.estado === estado);
    }
    return result;
  });

  // Filtros internos de Matriz APICS
  readonly filtroArticuloMatriz = signal<number | null>(null);

  readonly articulosOpcionesMatriz = computed(() => {
    const list = this.matriz();
    const map = new Map<number, string>();
    for (const m of list) {
      if (!map.has(m.articuloId)) {
        map.set(m.articuloId, `${m.articuloCodigo} - ${m.articuloDescripcion}`);
      }
    }
    const options: { label: string; value: number | null }[] = [
      { label: 'Todos los artículos', value: null },
    ];
    for (const [id, label] of map.entries()) {
      options.push({ label, value: id });
    }
    return options;
  });

  readonly matrizFiltrada = computed(() => {
    const artId = this.filtroArticuloMatriz();
    if (artId == null) {
      return this.matriz();
    }
    return this.matriz().filter((m) => m.articuloId === artId);
  });

  constructor() {
    effect(() => {
      const c = this.corrida();
      const isVisible = this.visible();
      if (c && isVisible) {
        this.cargarDatos(c.id);
      }
    });
  }

  onVisibleChange(val: boolean): void {
    this.visibleChange.emit(val);
  }

  cerrar(): void {
    this.visibleChange.emit(false);
  }

  private cargarDatos(corridaId: number): void {
    this.cargandoTab.set(true);
    this.tabActiva.set('ordenes');
    this.filtroArticuloMatriz.set(null);
    this.filtroTipoOrden.set('');
    this.filtroEstadoOrden.set('');
    this.filtroTipoExcepcion.set('');
    this.filtroSeveridadExcepcion.set('');
    this.matriz.set([]);
    this.errorMatriz.set(false);

    this.mrpService.getOrdenes(corridaId).subscribe({
      next: (data) => this.ordenes.set(data),
      error: () => this.ordenes.set([]),
    });

    this.mrpService.getMatriz(corridaId).subscribe({
      next: (data) => {
        this.matriz.set(data);
        this.errorMatriz.set(false);
      },
      error: () => this.errorMatriz.set(true),
    });

    this.mrpService.getExcepciones(corridaId).subscribe({
      next: (data) => {
        this.excepciones.set(data);
        this.cargandoTab.set(false);
      },
      error: () => {
        this.excepciones.set([]);
        this.cargandoTab.set(false);
      },
    });
  }
}

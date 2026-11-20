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
import {
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { MessageService, TreeNode } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { SelectModule } from 'primeng/select';
import { SkeletonModule } from 'primeng/skeleton';
import { TooltipModule } from 'primeng/tooltip';
import { TreeTableModule } from 'primeng/treetable';
import {
  ArticuloResponse,
  ClasificacionAbc,
  TipoArticulo,
} from '@shared/models/articulo.models';
import {
  PoliticaLote,
  POLITICAS_LOTE,
  UpdateParametroPlanificacionRequest,
} from '@shared/models/planificacion.model';
import { ExplosionNodoResponse, ImplosionItemResponse } from '@shared/models/explosion.model';
import { ArticulosService } from '../services/articulos.service';
import {
  CLASE_ABC_COLORS,
  ORIGEN_ARTICULO_LABELS,
  TIPO_ARTICULO_LABELS,
} from '../utils/articulo-labels';

type TabTipo = 'general' | 'planificacion' | 'donde-se-usa';

@Component({
  selector: 'app-articulo-detalle-dialog',
  standalone: true,
  imports: [
    CommonModule,
    DatePipe,
    DecimalPipe,
    ReactiveFormsModule,
    DialogModule,
    SelectModule,
    InputNumberModule,
    SkeletonModule,
    TooltipModule,
    TreeTableModule,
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
      [style]="{ width: '48rem', maxWidth: '96vw' }"
      [header]="'Detalle del artículo ' + (articulo()?.codigo ?? '')">

      @if (articulo(); as art) {
        <div class="space-y-4 pt-1">
          
          <!-- Navegación de Pestañas Estilizadas -->
          <div class="flex items-center gap-1.5 border-b border-line pb-2 text-xs">
            <button
              type="button"
              (click)="seleccionarTab('general')"
              [class.bg-blue-50]="tabActiva() === 'general'"
              [class.text-brand]="tabActiva() === 'general'"
              [class.border-brand]="tabActiva() === 'general'"
              [class.text-muted]="tabActiva() !== 'general'"
              [class.border-transparent]="tabActiva() !== 'general'"
              class="px-3.5 py-1.5 rounded-lg border font-semibold transition-all cursor-pointer flex items-center gap-2">
              <i class="pi pi-id-card text-xs"></i>
              <span>General</span>
            </button>

            <button
              type="button"
              (click)="seleccionarTab('planificacion')"
              [class.bg-blue-50]="tabActiva() === 'planificacion'"
              [class.text-brand]="tabActiva() === 'planificacion'"
              [class.border-brand]="tabActiva() === 'planificacion'"
              [class.text-muted]="tabActiva() !== 'planificacion'"
              [class.border-transparent]="tabActiva() !== 'planificacion'"
              class="px-3.5 py-1.5 rounded-lg border font-semibold transition-all cursor-pointer flex items-center gap-2">
              <i class="pi pi-sliders-h text-xs"></i>
              <span>Parámetros de planificación</span>
            </button>

            @if (canBomConsultar()) {
              <button
                type="button"
                (click)="seleccionarTab('donde-se-usa')"
                [class.bg-blue-50]="tabActiva() === 'donde-se-usa'"
                [class.text-brand]="tabActiva() === 'donde-se-usa'"
                [class.border-brand]="tabActiva() === 'donde-se-usa'"
                [class.text-muted]="tabActiva() !== 'donde-se-usa'"
                [class.border-transparent]="tabActiva() !== 'donde-se-usa'"
                class="px-3.5 py-1.5 rounded-lg border font-semibold transition-all cursor-pointer flex items-center gap-2">
                <i class="pi pi-sitemap text-xs"></i>
                <span>Dónde se usa</span>
              </button>
            }
          </div>

          <!-- ========================================================= -->
          <!-- PESTAÑA 1: GENERAL -->
          <!-- ========================================================= -->
          @if (tabActiva() === 'general') {
            <div class="space-y-4">
              
              <!-- Cabecera de la ficha -->
              <div class="p-3.5 rounded-xl bg-slate-50 border border-line flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div class="space-y-1">
                  <div class="flex items-center gap-2">
                    <span class="text-xs font-mono font-bold text-ink text-sm">
                      {{ art.codigo }}
                    </span>
                    <span
                      class="px-2 py-0.5 rounded-md text-[11px] font-semibold border"
                      [ngClass]="getTipoClass(art.tipo)">
                      {{ getTipoLabel(art.tipo) }}
                    </span>
                  </div>
                  <h3 class="text-sm font-semibold text-ink">
                    {{ art.descripcion }}
                  </h3>
                </div>

                <div class="flex items-center gap-2">
                  <!-- ABC -->
                  @if (art.clasificacionAbc) {
                    <div class="flex items-center gap-1">
                      <span
                        class="w-6 h-6 rounded flex items-center justify-center font-bold text-xs border font-mono shadow-2xs"
                        [ngClass]="getAbcColor(art.clasificacionAbc)">
                        {{ art.clasificacionAbc }}
                      </span>
                      @if (art.abcManual) {
                        <span class="text-[10px] font-semibold px-1.5 py-0.5 rounded bg-slate-100 text-slate-600 border border-slate-200 flex items-center gap-0.5">
                          <i class="pi pi-lock text-[9px]"></i>
                          Manual
                        </span>
                      }
                    </div>
                  }

                  <!-- Estado -->
                  @if (art.activo) {
                    <span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
                      <span class="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                      <span>Activo</span>
                    </span>
                  } @else {
                    <span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-slate-100 text-slate-600 border border-slate-200">
                      <span class="w-1.5 h-1.5 rounded-full bg-slate-400"></span>
                      <span>Inactivo</span>
                    </span>
                  }
                </div>
              </div>

              <!-- Ficha de propiedades -->
              <div class="grid grid-cols-2 sm:grid-cols-3 gap-3">
                <div class="p-3 bg-white rounded-xl border border-line">
                  <span class="block text-[11px] text-muted font-medium">Origen</span>
                  <span class="block text-xs font-semibold text-ink mt-0.5">
                    {{ getOrigenLabel(art.origen) }}
                  </span>
                </div>

                <div class="p-3 bg-white rounded-xl border border-line">
                  <span class="block text-[11px] text-muted font-medium">Unidad de medida</span>
                  <span class="block text-xs font-semibold text-ink mt-0.5">
                    {{ art.nombreUnidad }} ({{ art.simboloUnidad }})
                  </span>
                </div>

                <div class="p-3 bg-white rounded-xl border border-line">
                  <span class="block text-[11px] text-muted font-medium">Lead time</span>
                  <span class="block text-xs font-mono font-semibold text-ink mt-0.5">
                    {{ art.leadTime === 1 ? '1 día' : (art.leadTime + ' días') }}
                  </span>
                </div>

                <div class="p-3 bg-white rounded-xl border border-line">
                  <span class="block text-[11px] text-muted font-medium">Consumo anual</span>
                  <span class="block text-xs font-mono font-semibold text-ink mt-0.5">
                    {{ art.consumoAnual | number:'1.2-2' }} {{ art.simboloUnidad }}
                  </span>
                </div>

                <div class="p-3 bg-white rounded-xl border border-line">
                  <span class="block text-[11px] text-muted font-medium">Low Level Code</span>
                  <span class="block text-xs font-mono font-semibold text-ink mt-0.5">
                    {{ art.lowLevelCode ?? 0 }}
                  </span>
                </div>

                <div class="p-3 bg-white rounded-xl border border-line">
                  <span class="block text-[11px] text-muted font-medium">Fecha de creación</span>
                  <span class="block text-xs font-mono font-semibold text-ink mt-0.5">
                    {{ (art.creadoEn | date:'dd/MM/yyyy') ?? '—' }}
                  </span>
                </div>

                <div class="p-3 bg-white rounded-xl border border-line">
                  <span class="block text-[11px] text-muted font-medium">Trazabilidad (HU-14)</span>
                  @if (art.manejaLotes) {
                    <span class="inline-flex items-center gap-1 text-xs font-semibold text-indigo-700 mt-0.5">
                      <i class="pi pi-tags text-[11px]"></i>
                      Lotes y vencimientos
                    </span>
                  } @else {
                    <span class="block text-xs font-semibold text-slate-500 mt-0.5">
                      Sin seguimiento por lotes
                    </span>
                  }
                </div>
              </div>

              <!-- Pie de Pestaña General -->
              <div class="flex items-center justify-end gap-2 pt-3 border-t border-line">
                @if (!art.manejaLotes && canEditar()) {
                  <button
                    type="button"
                    (click)="activarSeguimientoLotes()"
                    [disabled]="activandoLotes()"
                    class="inline-flex items-center gap-1.5 px-3.5 py-2 bg-indigo-50 text-indigo-700 hover:bg-indigo-100 rounded-lg text-xs font-semibold transition cursor-pointer">
                    <i class="pi pi-tags text-xs" [class.animate-spin]="activandoLotes()"></i>
                    <span>Activar seguimiento por lotes</span>
                  </button>
                }
                @if (canEditar()) {
                  <button
                    type="button"
                    (click)="onEditar()"
                    class="inline-flex items-center gap-1.5 px-3.5 py-2 bg-blue-50 text-brand hover:bg-blue-100 rounded-lg text-xs font-semibold transition cursor-pointer">
                    <i class="pi pi-pencil text-xs"></i>
                    <span>Editar artículo</span>
                  </button>
                }
                <button
                  type="button"
                  (click)="cerrar()"
                  class="px-3.5 py-2 bg-slate-100 text-ink hover:bg-slate-200 rounded-lg text-xs font-semibold transition cursor-pointer">
                  Cerrar
                </button>
              </div>

            </div>
          }

          <!-- ========================================================= -->
          <!-- PESTAÑA 2: PARÁMETROS DE PLANIFICACIÓN -->
          <!-- ========================================================= -->
          @if (tabActiva() === 'planificacion') {
            <div class="space-y-4">
              
              @if (loadingPlanificacion()) {
                <div class="space-y-3 py-4">
                  <p-skeleton width="100%" height="2rem" />
                  <div class="grid grid-cols-2 gap-3">
                    <p-skeleton width="100%" height="3rem" />
                    <p-skeleton width="100%" height="3rem" />
                    <p-skeleton width="100%" height="3rem" />
                    <p-skeleton width="100%" height="3rem" />
                  </div>
                </div>
              } @else {
                @if (sinParametros()) {
                  <div class="p-3 bg-blue-50/70 border border-blue-200 rounded-xl text-blue-900 text-xs flex items-center gap-2">
                    <i class="pi pi-info-circle text-blue-600"></i>
                    <span>Este artículo aún no tiene parámetros de planificación registrados. Puedes configurarlos a continuación.</span>
                  </div>
                }

                <form [formGroup]="planificacionForm" (ngSubmit)="guardarParametros()" class="space-y-4">
                  
                  <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    
                    <!-- Stock de seguridad -->
                    <div>
                      <label class="block text-xs font-semibold text-ink mb-1">
                        Stock de seguridad <span class="text-red-500">*</span>
                      </label>
                      <p-inputnumber
                        formControlName="stockSeguridad"
                        [min]="0"
                        [minFractionDigits]="2"
                        [maxFractionDigits]="2"
                        mode="decimal"
                        styleClass="w-full !h-9 text-xs"
                        inputStyleClass="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-brand focus:bg-white"
                      />
                    </div>

                    <!-- Punto de reorden -->
                    <div>
                      <label class="block text-xs font-semibold text-ink mb-1">
                        Punto de reorden <span class="text-red-500">*</span>
                      </label>
                      <p-inputnumber
                        formControlName="puntoReorden"
                        [min]="0"
                        [minFractionDigits]="2"
                        [maxFractionDigits]="2"
                        mode="decimal"
                        styleClass="w-full !h-9 text-xs"
                        inputStyleClass="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-brand focus:bg-white"
                      />
                    </div>

                    <!-- Lote mínimo -->
                    <div>
                      <label class="block text-xs font-semibold text-ink mb-1">
                        Lote mínimo <span class="text-red-500">*</span>
                      </label>
                      <p-inputnumber
                        formControlName="loteMinimo"
                        [min]="0"
                        [minFractionDigits]="2"
                        [maxFractionDigits]="2"
                        mode="decimal"
                        styleClass="w-full !h-9 text-xs"
                        inputStyleClass="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-brand focus:bg-white"
                      />
                    </div>

                    <!-- Lote múltiplo -->
                    <div>
                      <label class="block text-xs font-semibold text-ink mb-1">
                        Lote múltiplo <span class="text-red-500">*</span>
                      </label>
                      <p-inputnumber
                        formControlName="loteMultiplo"
                        [min]="0"
                        [minFractionDigits]="2"
                        [maxFractionDigits]="2"
                        mode="decimal"
                        styleClass="w-full !h-9 text-xs"
                        inputStyleClass="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-brand focus:bg-white"
                      />
                    </div>

                    <!-- Política de lote -->
                    <div class="sm:col-span-2">
                      <label class="block text-xs font-semibold text-ink mb-1">
                        Política de lote <span class="text-red-500">*</span>
                      </label>
                      <p-select
                        [options]="politicasLoteOpciones"
                        formControlName="politicaLote"
                        [appendTo]="'body'"
                        optionLabel="label"
                        optionValue="value"
                        placeholder="Seleccionar política"
                        styleClass="w-full !h-9 text-xs flex items-center"
                        size="small"
                      />
                    </div>

                  </div>

                  <!-- Advertencias recomendadas (no bloquean) -->
                  @if (advertenciaReorden()) {
                    <div class="p-2.5 bg-amber-50 border border-amber-200 text-amber-800 rounded-lg text-xs flex items-center gap-2">
                      <i class="pi pi-exclamation-triangle text-amber-600"></i>
                      <span>Sugerencia: El punto de reorden debería ser mayor o igual al stock de seguridad para evitar quiebres.</span>
                    </div>
                  }
                  @if (advertenciaMultiplo()) {
                    <div class="p-2.5 bg-amber-50 border border-amber-200 text-amber-800 rounded-lg text-xs flex items-center gap-2">
                      <i class="pi pi-exclamation-triangle text-amber-600"></i>
                      <span>Sugerencia: Se recomienda que el lote múltiplo sea mayor a 0 para el cálculo de órdenes.</span>
                    </div>
                  }

                  <!-- Botones de Acción de Planificación -->
                  <div class="flex items-center justify-end gap-2 pt-3 border-t border-line">
                    <button
                      type="button"
                      (click)="cerrar()"
                      class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg transition-colors cursor-pointer">
                      Cerrar
                    </button>
                    @if (canEditar()) {
                      <button
                        type="submit"
                        [disabled]="planificacionForm.invalid || savingPlanificacion()"
                        class="inline-flex items-center gap-1.5 px-4 py-2 bg-brand hover:bg-brand-strong disabled:opacity-50 text-white rounded-lg text-xs font-semibold shadow-xs transition-all cursor-pointer">
                        @if (savingPlanificacion()) {
                          <i class="pi pi-spinner animate-spin text-xs"></i>
                          <span>Guardando...</span>
                        } @else {
                          <i class="pi pi-check text-xs"></i>
                          <span>Guardar parámetros</span>
                        }
                      </button>
                    }
                  </div>

                </form>
              }

            </div>
          }

          <!-- ========================================================= -->
          <!-- PESTAÑA 3: DÓNDE SE USA (BOM) -->
          <!-- ========================================================= -->
          @if (tabActiva() === 'donde-se-usa' && canBomConsultar()) {
            <div class="space-y-4">
              
              <!-- Selector de Vista: Implosión vs Explosión (si aplica) -->
              <div class="flex items-center justify-between">
                <span class="text-xs font-semibold text-ink">
                  {{ vistaBom() === 'implosion' ? 'Estructuras donde se utiliza este componente (Implosión)' : 'Estructura multinivel del producto (Explosión)' }}
                </span>

                @if (art.tipo === 'PRODUCTO_TERMINADO' || art.tipo === 'SUBENSAMBLE') {
                  <button
                    type="button"
                    (click)="toggleVistaBom()"
                    class="inline-flex items-center gap-1.5 text-xs text-brand hover:text-brand-strong font-semibold cursor-pointer">
                    <i [class]="vistaBom() === 'implosion' ? 'pi pi-folder-open' : 'pi pi-arrow-left'"></i>
                    <span>{{ vistaBom() === 'implosion' ? 'Ver explosión multinivel' : 'Volver a Dónde se usa' }}</span>
                  </button>
                }
              </div>

              <!-- VISTA 1: IMPLOSIÓN -->
              @if (vistaBom() === 'implosion') {
                @if (loadingBom()) {
                  <div class="space-y-2 py-4">
                    <p-skeleton width="100%" height="2.5rem" />
                    <p-skeleton width="100%" height="2.5rem" />
                  </div>
                } @else {
                  <div class="border border-line rounded-xl overflow-hidden">
                    <table class="w-full text-left border-collapse text-xs">
                      <thead>
                        <tr class="bg-subtle text-[11px] font-semibold text-muted uppercase tracking-wider border-b border-line">
                          <th class="py-2.5 px-3">Artículo Padre</th>
                          <th class="py-2.5 px-3">Descripción</th>
                          <th class="py-2.5 px-3 text-right">Cant. Requerida</th>
                          <th class="py-2.5 px-3 text-right">Merma (%)</th>
                        </tr>
                      </thead>
                      <tbody class="divide-y divide-slate-100">
                        @for (item of implosionItems(); track item.idBom) {
                          <tr class="hover:bg-slate-50 transition-colors">
                            <td class="py-2 px-3 font-mono font-semibold text-ink">
                              {{ item.codigoPadre }}
                            </td>
                            <td class="py-2 px-3 text-ink">
                              {{ item.descripcionPadre }}
                            </td>
                            <td class="py-2 px-3 text-right font-mono font-semibold text-ink">
                              {{ item.cantidadRequerida | number:'1.2-2' }}
                            </td>
                            <td class="py-2 px-3 text-right font-mono text-muted">
                              {{ item.merma | number:'1.2-2' }}%
                            </td>
                          </tr>
                        } @empty {
                          <tr>
                            <td colspan="4" class="p-8 text-center text-muted">
                              <i class="pi pi-info-circle text-xl text-slate-300 block mb-1"></i>
                              <span class="font-medium">Este artículo no se usa en ninguna estructura activa.</span>
                            </td>
                          </tr>
                        }
                      </tbody>
                    </table>
                  </div>
                }
              }

              <!-- VISTA 2: EXPLOSIÓN (p-treetable) -->
              @if (vistaBom() === 'explosion') {
                @if (loadingBom()) {
                  <div class="space-y-2 py-4">
                    <p-skeleton width="100%" height="2.5rem" />
                    <p-skeleton width="100%" height="6rem" />
                  </div>
                } @else {
                  <div class="border border-line rounded-xl overflow-hidden">
                    <p-treetable
                      [value]="explosionTreeNodes()"
                      styleClass="p-treetable-sm w-full">
                      <ng-template #header>
                        <tr class="bg-subtle text-[11px] font-semibold text-muted uppercase tracking-wider border-b border-line">
                          <th style="width: 38%;" class="text-left py-2 px-3">Componente</th>
                          <th style="width: 32%;" class="text-left py-2 px-3">Descripción</th>
                          <th style="width: 15%;" class="text-right py-2 px-3">Cantidad</th>
                          <th style="width: 15%;" class="text-right py-2 px-3">Merma</th>
                        </tr>
                      </ng-template>

                      <ng-template #body let-rowNode let-rowData="rowData">
                        <tr [ttRow]="rowNode" class="hover:bg-slate-50 border-b border-slate-100 text-xs">
                          <!-- Componente jerárquico -->
                          <td style="width: 38%;" class="text-left py-1.5 px-3">
                            <div class="inline-flex items-center gap-1.5" [style.padding-left.rem]="((rowNode.level || 0) * 1.25)">
                              <p-treetable-toggler [rowNode]="rowNode" styleClass="!m-0 shrink-0" />
                              <span class="font-mono text-ink" [class.font-bold]="rowNode.level === 0" [class.font-semibold]="rowNode.level > 0">
                                {{ rowData.codigo }}
                              </span>
                            </div>
                          </td>

                          <!-- Descripción -->
                          <td style="width: 32%;" class="text-left py-1.5 px-3 text-slate-700">
                            {{ rowData.descripcion }}
                          </td>

                          <!-- Cantidad -->
                          <td style="width: 15%;" class="text-right py-1.5 px-3 font-mono font-semibold text-ink">
                            {{ rowData.cantidadPorUnidad | number:'1.2-2' }}
                            @if (rowData.unidadMedida) {
                              <span class="text-[10px] text-muted ml-0.5">{{ rowData.unidadMedida }}</span>
                            }
                          </td>

                          <!-- Merma -->
                          <td style="width: 15%;" class="text-right py-1.5 px-3 font-mono text-muted">
                            {{ (rowData.merma ?? 0) | number:'1.2-2' }}%
                          </td>
                        </tr>
                      </ng-template>

                      <ng-template #emptymessage>
                        <tr>
                          <td colspan="4" class="p-6 text-center text-muted">
                            Sin estructura de explosión registrada.
                          </td>
                        </tr>
                      </ng-template>
                    </p-treetable>
                  </div>
                }
              }

              <!-- Pie de Pestaña Dónde se usa -->
              <div class="flex items-center justify-end gap-2 pt-3 border-t border-line">
                <button
                  type="button"
                  (click)="cerrar()"
                  class="px-3.5 py-2 bg-slate-100 text-ink hover:bg-slate-200 rounded-lg text-xs font-semibold transition cursor-pointer">
                  Cerrar
                </button>
              </div>

            </div>
          }

        </div>
      }

    </p-dialog>
  `,
})
export class ArticuloDetalleDialog {
  private readonly articulosService = inject(ArticulosService);
  private readonly messageService = inject(MessageService);

  readonly visible = input<boolean>(false);
  readonly articulo = input<ArticuloResponse | null>(null);
  readonly activeTab = input<TabTipo>('general');
  readonly canEditar = input<boolean>(false);
  readonly canBomConsultar = input<boolean>(false);

  readonly visibleChange = output<boolean>();
  readonly editar = output<ArticuloResponse>();
  readonly articuloActualizado = output<ArticuloResponse>();

  readonly tabActiva = signal<TabTipo>('general');
  readonly vistaBom = signal<'implosion' | 'explosion'>('implosion');
  readonly activandoLotes = signal<boolean>(false);

  // Planificación
  readonly loadingPlanificacion = signal<boolean>(false);
  readonly savingPlanificacion = signal<boolean>(false);
  readonly sinParametros = signal<boolean>(false);
  readonly parametroId = signal<number | null>(null);

  // BOM
  readonly loadingBom = signal<boolean>(false);
  readonly implosionItems = signal<ImplosionItemResponse[]>([]);
  readonly explosionTreeNodes = signal<TreeNode[]>([]);

  readonly politicasLoteOpciones = POLITICAS_LOTE;

  readonly planificacionForm = new FormGroup({
    stockSeguridad: new FormControl<number>(0, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(0)],
    }),
    puntoReorden: new FormControl<number>(0, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(0)],
    }),
    loteMinimo: new FormControl<number>(1, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(0)],
    }),
    loteMultiplo: new FormControl<number>(1, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(0)],
    }),
    politicaLote: new FormControl<PoliticaLote>('LOTE_A_LOTE', {
      nonNullable: true,
      validators: [Validators.required],
    }),
  });

  readonly advertenciaReorden = computed(() => {
    const p = this.planificacionForm.controls.puntoReorden.value;
    const s = this.planificacionForm.controls.stockSeguridad.value;
    return p < s;
  });

  readonly advertenciaMultiplo = computed(() => {
    const m = this.planificacionForm.controls.loteMultiplo.value;
    return m <= 0;
  });

  constructor() {
    effect(() => {
      if (this.visible()) {
        const initTab = this.activeTab() || 'general';
        this.tabActiva.set(initTab);
        this.vistaBom.set('implosion');

        if (initTab === 'planificacion') {
          this.cargarPlanificacion();
        } else if (initTab === 'donde-se-usa' && this.canBomConsultar()) {
          this.cargarImplosion();
        }
      }
    });

    effect(() => {
      const art = this.articulo();
      if (!this.canEditar()) {
        this.planificacionForm.disable();
      } else {
        this.planificacionForm.enable();
      }
    });
  }

  seleccionarTab(tab: TabTipo): void {
    this.tabActiva.set(tab);
    if (tab === 'planificacion') {
      this.cargarPlanificacion();
    } else if (tab === 'donde-se-usa' && this.canBomConsultar()) {
      if (this.vistaBom() === 'implosion' && this.implosionItems().length === 0) {
        this.cargarImplosion();
      } else if (this.vistaBom() === 'explosion' && this.explosionTreeNodes().length === 0) {
        this.cargarExplosion();
      }
    }
  }

  toggleVistaBom(): void {
    if (this.vistaBom() === 'implosion') {
      this.vistaBom.set('explosion');
      if (this.explosionTreeNodes().length === 0) {
        this.cargarExplosion();
      }
    } else {
      this.vistaBom.set('implosion');
      if (this.implosionItems().length === 0) {
        this.cargarImplosion();
      }
    }
  }

  private cargarPlanificacion(): void {
    const art = this.articulo();
    if (!art) return;

    this.loadingPlanificacion.set(true);
    this.sinParametros.set(false);

    this.articulosService.getParametrosPlanificacion(art.id).subscribe({
      next: (params) => {
        this.loadingPlanificacion.set(false);
        if (params) {
          this.parametroId.set(params.id);
          this.planificacionForm.patchValue({
            stockSeguridad: params.stockSeguridad ?? 0,
            puntoReorden: params.puntoReorden ?? 0,
            loteMinimo: params.loteMinimo ?? 1,
            loteMultiplo: params.loteMultiplo ?? 1,
            politicaLote: params.politicaLote ?? 'LOTE_A_LOTE',
          });
        } else {
          this.sinParametros.set(true);
        }
      },
      error: () => {
        // 404 o no existe
        this.loadingPlanificacion.set(false);
        this.sinParametros.set(true);
        this.planificacionForm.patchValue({
          stockSeguridad: 0,
          puntoReorden: 0,
          loteMinimo: 1,
          loteMultiplo: 1,
          politicaLote: 'LOTE_A_LOTE',
        });
      },
    });
  }

  guardarParametros(): void {
    const art = this.articulo();
    if (!art || this.planificacionForm.invalid) return;

    this.savingPlanificacion.set(true);
    const raw = this.planificacionForm.getRawValue();

    const req: UpdateParametroPlanificacionRequest = {
      stockSeguridad: Number(raw.stockSeguridad),
      puntoReorden: Number(raw.puntoReorden),
      loteMinimo: Number(raw.loteMinimo),
      loteMultiplo: Number(raw.loteMultiplo),
      politicaLote: raw.politicaLote,
    };

    this.articulosService.updateParametrosPlanificacion(art.id, req).subscribe({
      next: (resp) => {
        this.savingPlanificacion.set(false);
        this.sinParametros.set(false);
        this.messageService.add({
          severity: 'success',
          summary: 'Éxito',
          detail: 'Parámetros guardados',
        });
      },
      error: () => {
        this.savingPlanificacion.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'Error',
          detail: 'No se pudieron guardar los parámetros de planificación.',
        });
      },
    });
  }

  private cargarImplosion(): void {
    const art = this.articulo();
    if (!art) return;

    this.loadingBom.set(true);
    this.articulosService.getImplosion(art.id).subscribe({
      next: (items) => {
        this.implosionItems.set(items ?? []);
        this.loadingBom.set(false);
      },
      error: () => {
        this.implosionItems.set([]);
        this.loadingBom.set(false);
      },
    });
  }

  private cargarExplosion(): void {
    const art = this.articulo();
    if (!art) return;

    this.loadingBom.set(true);
    this.articulosService.getExplosion(art.id).subscribe({
      next: (resp: ExplosionNodoResponse) => {
        if (resp) {
          this.explosionTreeNodes.set([this.mapNodoToTreeNode(resp)]);
        } else {
          this.explosionTreeNodes.set([]);
        }
        this.loadingBom.set(false);
      },
      error: () => {
        this.explosionTreeNodes.set([]);
        this.loadingBom.set(false);
      },
    });
  }

  private mapNodoToTreeNode(nodo: ExplosionNodoResponse): TreeNode {
    return {
      data: {
        nivel: nodo.nivel,
        idArticulo: nodo.idArticulo,
        codigo: nodo.codigo,
        descripcion: nodo.descripcion,
        unidadMedida: nodo.unidadMedida,
        cantidadPorUnidad: nodo.cantidadPorUnidad,
        merma: nodo.merma ?? 0,
        cantidadRequeridaAcumulada: nodo.cantidadRequeridaAcumulada,
      },
      expanded: true,
      children: (nodo.componentes ?? []).map((c) => this.mapNodoToTreeNode(c)),
    };
  }

  getTipoClass(tipo: TipoArticulo): string {
    return TIPO_ARTICULO_LABELS[tipo]?.badgeClass ?? 'bg-slate-100 text-slate-700 border-slate-200';
  }

  getTipoLabel(tipo: TipoArticulo): string {
    return TIPO_ARTICULO_LABELS[tipo]?.label ?? tipo;
  }

  getOrigenLabel(origen: any): string {
    return ORIGEN_ARTICULO_LABELS[origen as keyof typeof ORIGEN_ARTICULO_LABELS] ?? origen;
  }

  getAbcColor(clase: ClasificacionAbc): string {
    return CLASE_ABC_COLORS[clase] ?? 'bg-slate-100 text-slate-700 border-slate-200';
  }

  onEditar(): void {
    const art = this.articulo();
    if (art) {
      this.editar.emit(art);
      this.cerrar();
    }
  }

  activarSeguimientoLotes(): void {
    const art = this.articulo();
    if (!art || art.manejaLotes) return;
    this.activandoLotes.set(true);
    this.articulosService.activarSeguimientoLotes(art.id).subscribe({
      next: (actualizado) => {
        this.activandoLotes.set(false);
        this.messageService.add({
          severity: 'success',
          summary: 'Seguimiento por lotes activado',
          detail: `Se habilitó el control por lotes para ${art.codigo}. Si existía stock previo, se asignó al lote de transición UNBATCHED.`,
          life: 4000,
        });
        this.articuloActualizado.emit(actualizado);
      },
      error: (err) => {
        this.activandoLotes.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'Error',
          detail: err.error?.message || 'No se pudo activar el seguimiento por lotes.',
        });
      },
    });
  }

  onVisibleChange(v: boolean): void {
    this.visibleChange.emit(v);
  }

  cerrar(): void {
    this.visibleChange.emit(false);
  }
}

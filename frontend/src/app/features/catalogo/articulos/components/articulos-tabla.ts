import { CommonModule, DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  input,
  output,
} from '@angular/core';
import { PaginatorModule, PaginatorState } from 'primeng/paginator';
import { SkeletonModule } from 'primeng/skeleton';
import { TooltipModule } from 'primeng/tooltip';
import {
  ArticuloResponse,
  ClasificacionAbc,
  TipoArticulo,
} from '@shared/models/articulo.models';
import { CampoOrdenacion } from '../services/articulos.store';
import {
  CLASE_ABC_COLORS,
  ORIGEN_ARTICULO_LABELS,
  TIPO_ARTICULO_LABELS,
} from '../utils/articulo-labels';

@Component({
  selector: 'app-articulos-tabla',
  standalone: true,
  imports: [CommonModule, DecimalPipe, PaginatorModule, SkeletonModule, TooltipModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="bg-white rounded-xl border border-line shadow-xs overflow-hidden">
      <div class="overflow-x-auto">
        <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[860px]">
          <thead>
            <tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
              <th class="hidden 2xl:table-cell py-2.5 px-3.5 w-14 text-center">ID</th>
              
              <!-- CÓDIGO (Ordenable) -->
              <th
                class="py-2.5 px-3.5 min-w-[100px] cursor-pointer select-none hover:text-ink transition-colors"
                (click)="onSort('codigo')"
                title="Ordenar por código">
                <div class="flex items-center gap-1.5">
                  <span>Código</span>
                  <i [class]="getSortIcon('codigo')" class="text-meta"></i>
                </div>
              </th>

              <!-- DESCRIPCIÓN (Ordenable) -->
              <th
                class="py-2.5 px-3.5 min-w-[170px] w-[26%] cursor-pointer select-none hover:text-ink transition-colors"
                (click)="onSort('descripcion')"
                title="Ordenar por descripción">
                <div class="flex items-center gap-1.5">
                  <span>Descripción</span>
                  <i [class]="getSortIcon('descripcion')" class="text-meta"></i>
                </div>
              </th>

              <th class="py-2.5 px-3.5">Tipo</th>
              <th class="hidden 2xl:table-cell py-2.5 px-3.5 min-w-[100px]">Origen</th>

              <!-- LEAD TIME (Ordenable) -->
              <th
                class="py-2.5 px-3.5 min-w-[90px] cursor-pointer select-none hover:text-ink transition-colors"
                (click)="onSort('leadTime')"
                title="Ordenar por lead time">
                <div class="flex items-center gap-1.5">
                  <span>Lead Time</span>
                  <i [class]="getSortIcon('leadTime')" class="text-meta"></i>
                </div>
              </th>

              <!-- CONSUMO ANUAL (Ordenable, derecha) -->
              <th
                class="py-2.5 px-3.5 min-w-[100px] text-right cursor-pointer select-none hover:text-ink transition-colors"
                (click)="onSort('consumoAnual')"
                title="Ordenar por consumo anual">
                <div class="flex items-center justify-end gap-1.5">
                  <span>Consumo Anual</span>
                  <i [class]="getSortIcon('consumoAnual')" class="text-meta"></i>
                </div>
              </th>

              <th class="py-2.5 px-3.5 w-24 text-center">ABC</th>
              <th class="py-2.5 px-3.5 w-28 text-center">Estado</th>
              <th class="py-2.5 px-3.5 w-28 text-center">Acciones</th>
            </tr>
          </thead>

          <tbody class="divide-y divide-slate-100">
            @if (loading()) {
              @for (i of [1, 2, 3, 4, 5, 6]; track i) {
                <tr class="h-12">
                  <td class="hidden 2xl:table-cell py-2.5 px-3.5 text-center"><p-skeleton width="1.5rem" height="1rem" styleClass="mx-auto" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="6rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="10rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="7rem" height="1.25rem" /></td>
                  <td class="hidden 2xl:table-cell py-2.5 px-3.5"><p-skeleton width="5rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="4rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5 text-right"><p-skeleton width="5rem" height="1rem" styleClass="ml-auto" /></td>
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="2rem" height="1.5rem" styleClass="mx-auto" /></td>
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="4rem" height="1.25rem" styleClass="mx-auto" /></td>
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="5rem" height="1.5rem" styleClass="mx-auto" /></td>
                </tr>
              }
            } @else {
              @for (a of articulos(); track a.id) {
                <tr
                  (click)="verDetalle.emit(a)"
                  tabindex="0"
                  (keydown.enter)="verDetalle.emit(a)"
                  class="hover:bg-slate-50/80 transition-colors cursor-pointer group focus:outline-none focus:bg-brand-soft"
                  [class.bg-emerald-50]="isHighlighted(a.id)"
                  [class.animate-pulse]="isHighlighted(a.id)">

                  <!-- ID -->
                  <td class="hidden 2xl:table-cell py-2.5 px-3.5 text-center font-mono text-meta text-muted">
                    #{{ a.id }}
                  </td>

                  <!-- CÓDIGO -->
                  <td class="py-2.5 px-3.5 font-mono text-xs font-semibold text-ink group-hover:text-brand transition-colors">
                    <span class="block max-w-[120px] truncate 2xl:max-w-[260px]" [title]="a.codigo">{{ a.codigo }}</span>
                  </td>

                  <!-- DESCRIPCIÓN (por debajo de 2xl lleva debajo el origen, que pierde su columna) -->
                  <td class="py-2.5 px-3.5 text-meta text-ink font-medium leading-snug">
                    <span class="line-clamp-2 [overflow-wrap:anywhere]" [title]="a.descripcion">{{ a.descripcion }}</span>
                    <span class="2xl:hidden block mt-0.5 font-normal text-muted capitalize">{{ getOrigenLabel(a.origen) }}</span>
                  </td>

                  <!-- TIPO (Pill suave legible) -->
                  <td class="py-2.5 px-3.5">
                    <span
                      class="inline-flex items-center px-2 py-0.5 rounded-md text-meta font-semibold border whitespace-nowrap"
                      [ngClass]="getTipoClass(a.tipo)">
                      {{ getTipoLabel(a.tipo) }}
                    </span>
                  </td>

                  <!-- ORIGEN (Capitalizado) -->
                  <td class="hidden 2xl:table-cell py-2.5 px-3.5 text-xs text-muted capitalize">
                    {{ getOrigenLabel(a.origen) }}
                  </td>

                  <!-- LEAD TIME (Singular/Plural) -->
                  <td class="py-2.5 px-3.5 text-xs text-ink font-mono whitespace-nowrap">
                    {{ formatLeadTime(a.leadTime) }}
                  </td>

                  <!-- CONSUMO ANUAL (Alineado a la derecha con formato) -->
                  <td class="py-2.5 px-3.5 text-right text-xs font-mono font-medium text-ink">
                    {{ a.consumoAnual | number:'1.2-2' }}
                  </td>

                  <!-- ABC (Badge cuadrado + Chip manual con candado) -->
                  <td class="py-2.5 px-3.5 text-center" (click)="$event.stopPropagation()">
                    @if (a.clasificacionAbc) {
                      <div class="inline-flex items-center justify-center gap-1">
                        <button
                          type="button"
                          [disabled]="!canEditar()"
                          (click)="onCambiarClase(a)"
                          [attr.aria-label]="canEditar() ? 'Cambiar clase ABC' : 'Clasificación ABC ' + a.clasificacionAbc" [pTooltip]="canEditar() ? 'Cambiar clase ABC' : 'Clasificación ABC ' + a.clasificacionAbc"
                          tooltipPosition="top"
                          [class.cursor-pointer]="canEditar()"
                          [class.hover:scale-105]="canEditar()"
                          class="w-6 h-6 rounded flex items-center justify-center font-bold text-xs border transition-transform shadow-2xs font-mono"
                          [ngClass]="getAbcColor(a.clasificacionAbc)">
                          {{ a.clasificacionAbc }}
                        </button>
                        @if (a.abcManual) {
                          <span
                            pTooltip="Clase ABC fijada manualmente"
                            tooltipPosition="top"
                            class="inline-flex items-center gap-0.5 px-1.5 py-0.5 rounded text-meta font-semibold bg-slate-100 text-slate-600 border border-slate-200">
                            <i class="pi pi-lock text-meta"></i>
                            <span class="sr-only 2xl:not-sr-only">Manual</span>
                          </span>
                        }
                      </div>
                    } @else {
                      <span class="text-xs text-muted font-mono">—</span>
                    }
                  </td>

                  <!-- ESTADO (Pill idéntico a /users) -->
                  <td class="py-2.5 px-3.5 text-center">
                    @if (a.activo) {
                      <span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-meta font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
                        <span class="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                        <span>Activo</span>
                      </span>
                    } @else {
                      <span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-meta font-semibold bg-slate-100 text-slate-600 border border-slate-200">
                        <span class="w-1.5 h-1.5 rounded-full bg-slate-400"></span>
                        <span>Inactivo</span>
                      </span>
                    }
                  </td>

                  <!-- ACCIONES -->
                  <td class="py-2.5 px-3.5 text-center" (click)="$event.stopPropagation()">
                    <div class="flex items-center justify-center gap-1">
                      
                      <!-- Ver detalle (Ojo) -->
                      <button
                        type="button"
                        (click)="verDetalle.emit(a)"
                        pTooltip="Ver detalle del artículo"
                        tooltipPosition="top"
                        aria-label="Ver detalle del artículo"
                        class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-muted hover:text-brand hover:bg-brand-soft transition cursor-pointer">
                        <i class="pi pi-eye text-xs"></i>
                      </button>

                      <!-- Editar (Lápiz) - Solo con ARTICULOS_EDITAR -->
                      @if (canEditar()) {
                        <button
                          type="button"
                          (click)="editar.emit(a)"
                          pTooltip="Editar artículo"
                          tooltipPosition="top"
                          aria-label="Editar artículo"
                          class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-muted hover:text-brand hover:bg-brand-soft transition cursor-pointer">
                          <i class="pi pi-pencil text-xs"></i>
                        </button>
                      }

                      <!-- Desactivar / Reactivar - Solo con ARTICULOS_DESACTIVAR -->
                      @if (canDesactivar()) {
                        @if (a.activo) {
                          <button
                            type="button"
                            (click)="desactivar.emit(a)"
                            pTooltip="Desactivar artículo"
                            tooltipPosition="top"
                            aria-label="Desactivar artículo"
                            class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-muted hover:text-red-600 hover:bg-red-50 transition cursor-pointer">
                            <i class="pi pi-ban text-xs"></i>
                          </button>
                        } @else {
                          <button
                            type="button"
                            (click)="reactivar.emit(a)"
                            pTooltip="Reactivar artículo"
                            tooltipPosition="top"
                            aria-label="Reactivar artículo"
                            class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-muted hover:text-emerald-600 hover:bg-emerald-50 transition cursor-pointer">
                            <i class="pi pi-check-circle text-xs"></i>
                          </button>
                        }
                      }

                    </div>
                  </td>

                </tr>
              } @empty {
                <tr>
                  <td colspan="10" class="py-12 text-center text-muted">
                    <div class="flex flex-col items-center justify-center space-y-2">
                      <div class="w-12 h-12 rounded-full bg-slate-100 flex items-center justify-center text-muted mb-1">
                        <i class="pi pi-box text-2xl"></i>
                      </div>
                      <p class="font-medium text-slate-700">No se encontraron artículos</p>
                      <p class="text-meta text-muted">Intenta modificando los filtros de búsqueda o registra un nuevo artículo.</p>
                      <div class="flex items-center gap-2 pt-2">
                        <button
                          type="button"
                          (click)="limpiarFiltros.emit()"
                          class="px-3 py-1.5 bg-slate-100 hover:bg-slate-200 text-slate-700 rounded-lg text-xs font-semibold transition cursor-pointer">
                          Limpiar filtros
                        </button>
                        @if (canCrear()) {
                          <button
                            type="button"
                            (click)="crearNuevo.emit()"
                            class="px-3 py-1.5 bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg text-xs font-semibold transition cursor-pointer">
                            + Nuevo artículo
                          </button>
                        }
                      </div>
                    </div>
                  </td>
                </tr>
              }
            }
          </tbody>
        </table>
      </div>

      <!-- Paginador con PrimeNG -->
      <div class="border-t border-line bg-white flex justify-end">
        <p-paginator
          [first]="(page() - 1) * pageSize()"
          [rows]="pageSize()"
          [totalRecords]="totalRecords()"
          [rowsPerPageOptions]="[10, 25, 50]"
          [showCurrentPageReport]="true"
          currentPageReportTemplate="Mostrando {first} a {last} de {totalRecords}"
          styleClass="compact-paginator"
          (onPageChange)="handlePageChange($event)"
        />
      </div>
    </div>
  `,
})
export class ArticulosTabla {
  readonly articulos = input.required<ArticuloResponse[]>();
  readonly loading = input<boolean>(false);
  readonly highlightedIds = input<Set<number>>(new Set());
  readonly sortField = input<CampoOrdenacion | null>(null);
  readonly sortOrder = input<1 | -1>(1);
  readonly page = input<number>(1);
  readonly pageSize = input<number>(10);
  readonly totalRecords = input<number>(0);
  readonly canEditar = input<boolean>(false);
  readonly canDesactivar = input<boolean>(false);
  readonly canCrear = input<boolean>(false);

  readonly verDetalle = output<ArticuloResponse>();
  readonly editar = output<ArticuloResponse>();
  readonly desactivar = output<ArticuloResponse>();
  readonly reactivar = output<ArticuloResponse>();
  readonly cambiarClaseAbc = output<ArticuloResponse>();
  readonly sortChange = output<CampoOrdenacion>();
  readonly pageChange = output<{ page: number; pageSize: number }>();
  readonly limpiarFiltros = output<void>();
  readonly crearNuevo = output<void>();

  onSort(field: CampoOrdenacion): void {
    this.sortChange.emit(field);
  }

  getSortIcon(field: CampoOrdenacion): string {
    if (this.sortField() !== field) {
      return 'pi pi-sort text-muted';
    }
    return this.sortOrder() === 1
      ? 'pi pi-sort-amount-up-alt text-brand'
      : 'pi pi-sort-amount-down text-brand';
  }

  isHighlighted(id: number): boolean {
    return this.highlightedIds().has(id);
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

  formatLeadTime(leadTime: number): string {
    if (leadTime === 1) return '1 día';
    return `${leadTime} días`;
  }

  onCambiarClase(a: ArticuloResponse): void {
    if (this.canEditar()) {
      this.cambiarClaseAbc.emit(a);
    }
  }

  handlePageChange(event: PaginatorState): void {
    const rows = event.rows ?? this.pageSize();
    const pageIndex = Math.floor((event.first ?? 0) / rows) + 1;
    this.pageChange.emit({ page: pageIndex, pageSize: rows });
  }
}

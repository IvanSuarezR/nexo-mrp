import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  input,
  output,
} from '@angular/core';
import { PaginatorModule, PaginatorState } from 'primeng/paginator';
import { SkeletonModule } from 'primeng/skeleton';
import { TooltipModule } from 'primeng/tooltip';
import { Almacen } from '../../../shared/models/almacen.model';
import { CampoOrdenacionAlmacenes } from '../services/almacenes.store';

@Component({
  selector: 'app-almacenes-tabla',
  standalone: true,
  imports: [CommonModule, PaginatorModule, SkeletonModule, TooltipModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="bg-white rounded-xl border border-[#E2E8F0] shadow-xs overflow-hidden">
      <div class="overflow-x-auto">
        <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[650px]">
          <thead>
            <tr class="border-b border-[#E2E8F0] bg-[#F8FAFC] text-[0.6875rem] font-semibold text-[#64748B] uppercase tracking-wider">
              <!-- ID (Ordenable) -->
              <th
                class="py-2.5 px-3.5 w-20 text-center cursor-pointer select-none hover:text-[#0F172A] transition-colors"
                (click)="onSort('id')"
                title="Ordenar por ID">
                <div class="flex items-center justify-center gap-1.5">
                  <span>ID</span>
                  <i [class]="getSortIcon('id')" class="text-[10px]"></i>
                </div>
              </th>

              <!-- ALMACÉN (Ordenable) -->
              <th
                class="py-2.5 px-3.5 min-w-[240px] cursor-pointer select-none hover:text-[#0F172A] transition-colors"
                (click)="onSort('nombre')"
                title="Ordenar por nombre">
                <div class="flex items-center gap-1.5">
                  <span>Almacén</span>
                  <i [class]="getSortIcon('nombre')" class="text-[10px]"></i>
                </div>
              </th>

              <!-- ESTADO (Ordenable) -->
              <th
                class="py-2.5 px-3.5 w-36 text-center cursor-pointer select-none hover:text-[#0F172A] transition-colors"
                (click)="onSort('activo')"
                title="Ordenar por estado">
                <div class="flex items-center justify-center gap-1.5">
                  <span>Estado</span>
                  <i [class]="getSortIcon('activo')" class="text-[10px]"></i>
                </div>
              </th>

              <!-- ACCIONES -->
              <th class="py-2.5 px-3.5 w-32 text-center">Acciones</th>
            </tr>
          </thead>

          <tbody class="divide-y divide-slate-100">
            @if (loading()) {
              @for (i of [1, 2, 3, 4, 5]; track i) {
                <tr class="h-12">
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="2rem" height="1rem" styleClass="mx-auto" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="14rem" height="1.25rem" /></td>
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="4.5rem" height="1.25rem" styleClass="mx-auto" /></td>
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="5.5rem" height="1.5rem" styleClass="mx-auto" /></td>
                </tr>
              }
            } @else {
              @for (a of almacenes(); track a.id) {
                <tr
                  (click)="onFilaClick(a)"
                  tabindex="0"
                  (keydown.enter)="onFilaClick(a)"
                  class="hover:bg-slate-50/80 transition-colors cursor-pointer group focus:outline-none focus:bg-blue-50/40"
                  [class.opacity-65]="!a.activo"
                  [class.bg-emerald-50]="isHighlighted(a.id)"
                  [class.animate-pulse]="isHighlighted(a.id)">

                  <!-- ID -->
                  <td class="py-2.5 px-3.5 text-center font-mono text-[11px] text-[#64748B]">
                    #{{ a.id }}
                  </td>

                  <!-- ALMACÉN (Nombre) -->
                  <td class="py-2.5 px-3.5">
                    <span
                      class="text-xs font-semibold text-[#0F172A] group-hover:text-[#2563EB] transition-colors"
                      [class.text-slate-400]="!a.activo">
                      {{ a.nombre }}
                    </span>
                  </td>

                  <!-- ESTADO (Pill idéntico a /users) -->
                  <td class="py-2.5 px-3.5 text-center">
                    @if (a.activo) {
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
                  </td>

                  <!-- ACCIONES -->
                  <td class="py-2.5 px-3.5 text-center" (click)="$event.stopPropagation()">
                    <div class="flex items-center justify-center gap-1">
                      
                      <!-- Ubicaciones (Icono ubicación) -->
                      @if (canConsultar()) {
                        <button
                          type="button"
                          (click)="verUbicaciones.emit(a)"
                          pTooltip="Ubicaciones"
                          tooltipPosition="top"
                          aria-label="Ubicaciones"
                          class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-[#64748B] hover:text-[#2563EB] hover:bg-blue-50 transition cursor-pointer">
                          <i class="pi pi-map-marker text-xs"></i>
                        </button>
                      }

                      <!-- Editar (Lápiz) -->
                      @if (canEditar()) {
                        <button
                          type="button"
                          (click)="editar.emit(a)"
                          pTooltip="Editar"
                          tooltipPosition="top"
                          aria-label="Editar"
                          class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-[#64748B] hover:text-amber-600 hover:bg-amber-50 transition cursor-pointer">
                          <i class="pi pi-pencil text-xs"></i>
                        </button>
                      }

                      <!-- Desactivar / Reactivar (Desactivación lógica con pi-ban) -->
                      @if (canDesactivar()) {
                        @if (a.activo) {
                          <button
                            type="button"
                            (click)="desactivar.emit(a)"
                            pTooltip="Desactivar"
                            tooltipPosition="top"
                            aria-label="Desactivar"
                            class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-[#64748B] hover:text-red-600 hover:bg-red-50 transition cursor-pointer">
                            <i class="pi pi-ban text-xs"></i>
                          </button>
                        } @else {
                          <button
                            type="button"
                            (click)="reactivar.emit(a)"
                            pTooltip="Reactivar"
                            tooltipPosition="top"
                            aria-label="Reactivar"
                            class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-[#64748B] hover:text-emerald-600 hover:bg-emerald-50 transition cursor-pointer">
                            <i class="pi pi-refresh text-xs"></i>
                          </button>
                        }
                      }

                    </div>
                  </td>
                </tr>
              }

              <!-- Estado Vacío -->
              @if (almacenes().length === 0) {
                <tr>
                  <td colspan="4" class="py-12 px-4 text-center">
                    <div class="max-w-sm mx-auto flex flex-col items-center gap-2">
                      <div class="w-10 h-10 rounded-full bg-slate-100 flex items-center justify-center text-slate-400 mb-1">
                        <i class="pi pi-building text-lg"></i>
                      </div>
                      <p class="text-xs font-semibold text-[#0F172A]">
                        No se encontraron almacenes
                      </p>
                      <p class="text-[11px] text-[#64748B]">
                        Prueba ajustando los filtros de búsqueda o registra un nuevo almacén.
                      </p>
                      <div class="flex items-center gap-2 mt-2">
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
                            class="px-3 py-1.5 bg-[#2563EB] hover:bg-[#1D4ED8] text-white rounded-lg text-xs font-semibold transition cursor-pointer">
                            + Nuevo almacén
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
      <div class="border-t border-[#E2E8F0] bg-white flex justify-end">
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
export class AlmacenesTabla {
  readonly almacenes = input.required<Almacen[]>();
  readonly loading = input<boolean>(false);
  readonly highlightedIds = input<Set<number>>(new Set());
  readonly sortField = input<CampoOrdenacionAlmacenes>('id');
  readonly sortOrder = input<1 | -1>(1);
  readonly page = input<number>(1);
  readonly pageSize = input<number>(10);
  readonly totalRecords = input<number>(0);
  readonly canConsultar = input<boolean>(false);
  readonly canEditar = input<boolean>(false);
  readonly canDesactivar = input<boolean>(false);
  readonly canCrear = input<boolean>(false);

  readonly verUbicaciones = output<Almacen>();
  readonly editar = output<Almacen>();
  readonly desactivar = output<Almacen>();
  readonly reactivar = output<Almacen>();
  readonly sortChange = output<CampoOrdenacionAlmacenes>();
  readonly pageChange = output<{ page: number; pageSize: number }>();
  readonly limpiarFiltros = output<void>();
  readonly crearNuevo = output<void>();

  onSort(field: CampoOrdenacionAlmacenes): void {
    this.sortChange.emit(field);
  }

  getSortIcon(field: CampoOrdenacionAlmacenes): string {
    if (this.sortField() !== field) {
      return 'pi pi-sort text-slate-300';
    }
    return this.sortOrder() === 1
      ? 'pi pi-sort-amount-up-alt text-[#2563EB]'
      : 'pi pi-sort-amount-down text-[#2563EB]';
  }

  isHighlighted(id: number): boolean {
    return this.highlightedIds().has(id);
  }

  onFilaClick(a: Almacen): void {
    if (this.canConsultar()) {
      this.verUbicaciones.emit(a);
    }
  }

  handlePageChange(event: PaginatorState): void {
    const rows = event.rows ?? this.pageSize();
    const pageIndex = Math.floor((event.first ?? 0) / rows) + 1;
    this.pageChange.emit({ page: pageIndex, pageSize: rows });
  }
}

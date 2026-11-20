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
  CampoOrdenacionSaldos,
  SaldoInventario,
} from '@shared/models/saldos-inventario.model';

@Component({
  selector: 'app-saldos-inventario-tabla',
  standalone: true,
  imports: [CommonModule, DecimalPipe, PaginatorModule, SkeletonModule, TooltipModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="bg-white rounded-xl border border-line shadow-xs overflow-hidden">
      <div class="overflow-x-auto">
        <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[850px]">
          <thead>
            <tr class="border-b border-line bg-subtle text-[0.6875rem] font-semibold text-muted uppercase tracking-wider">
              <th class="py-2.5 px-3.5 w-14 text-center">ID</th>

              <!-- ARTÍCULO (Ordenable) -->
              <th
                class="py-2.5 px-3.5 min-w-[220px] cursor-pointer select-none hover:text-ink transition-colors"
                (click)="onSort('codigoArticulo')"
                title="Ordenar por artículo">
                <div class="flex items-center gap-1.5">
                  <span>Artículo</span>
                  <i [class]="getSortIcon('codigoArticulo')" class="text-[10px]"></i>
                </div>
              </th>

              <!-- ALMACÉN (Ordenable) -->
              <th
                class="py-2.5 px-3.5 min-w-[160px] cursor-pointer select-none hover:text-ink transition-colors"
                (click)="onSort('nombreAlmacen')"
                title="Ordenar por almacén">
                <div class="flex items-center gap-1.5">
                  <span>Almacén</span>
                  <i [class]="getSortIcon('nombreAlmacen')" class="text-[10px]"></i>
                </div>
              </th>

              <!-- UBICACIÓN (Condicional) -->
              @if (mostrarColumnaUbicacion()) {
                <th class="py-2.5 px-3.5 min-w-[130px]">
                  <span>Ubicación</span>
                </th>
              }

              <!-- CANT. DISPONIBLE (Ordenable, derecha) -->
              <th
                class="py-2.5 px-3.5 min-w-[140px] text-right cursor-pointer select-none hover:text-ink transition-colors"
                (click)="onSort('cantidadDisponible')"
                title="Ordenar por cantidad disponible">
                <div class="flex items-center justify-end gap-1.5">
                  <span>Cant. Disponible</span>
                  <i [class]="getSortIcon('cantidadDisponible')" class="text-[10px]"></i>
                </div>
              </th>

              <!-- CANT. RESERVADA (Ordenable, derecha) -->
              <th
                class="py-2.5 px-3.5 min-w-[140px] text-right cursor-pointer select-none hover:text-ink transition-colors"
                (click)="onSort('cantidadReservada')"
                title="Ordenar por cantidad reservada">
                <div class="flex items-center justify-end gap-1.5">
                  <span>Cant. Reservada</span>
                  <i [class]="getSortIcon('cantidadReservada')" class="text-[10px]"></i>
                </div>
              </th>

              <!-- ACCIONES -->
              <th class="py-2.5 px-3.5 w-24 text-center">Acciones</th>
            </tr>
          </thead>

          <tbody class="divide-y divide-slate-100">
            @if (loading()) {
              @for (i of [1, 2, 3, 4, 5, 6]; track i) {
                <tr class="h-12">
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="1.5rem" height="1rem" styleClass="mx-auto" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="12rem" height="1.25rem" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="8rem" height="1rem" /></td>
                  @if (mostrarColumnaUbicacion()) {
                    <td class="py-2.5 px-3.5"><p-skeleton width="6rem" height="1rem" /></td>
                  }
                  <td class="py-2.5 px-3.5 text-right"><p-skeleton width="5rem" height="1rem" styleClass="ml-auto" /></td>
                  <td class="py-2.5 px-3.5 text-right"><p-skeleton width="5rem" height="1rem" styleClass="ml-auto" /></td>
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="4rem" height="1.5rem" styleClass="mx-auto" /></td>
                </tr>
              }
            } @else {
              @for (s of saldos(); track trackBySaldo(s)) {
                <tr
                  (click)="onFilaClick(s)"
                  tabindex="0"
                  (keydown.enter)="onFilaClick(s)"
                  class="hover:bg-slate-50/80 transition-colors cursor-pointer group focus:outline-none focus:bg-blue-50/40"
                  [class.bg-emerald-50]="isHighlighted(s.id)"
                  [class.animate-pulse]="isHighlighted(s.id)">

                  <!-- ID -->
                  <td class="py-2.5 px-3.5 text-center font-mono text-[11px] text-muted">
                    #{{ s.id || s.idArticulo }}
                  </td>

                  <!-- ARTÍCULO -->
                  <td class="py-2.5 px-3.5">
                    <div class="flex flex-col">
                      <div class="flex items-center gap-1.5">
                        <span class="font-mono text-xs font-semibold text-ink group-hover:text-brand transition-colors">
                          {{ s.codigoArticulo }}
                        </span>
                        @if (s.manejaLotes) {
                          <span class="inline-flex items-center gap-0.5 px-1.5 py-0.2 rounded text-[9px] font-semibold bg-indigo-50 text-indigo-700 border border-indigo-200">
                            <i class="pi pi-tags text-[9px]"></i>
                            <span>Lotes</span>
                          </span>
                        }
                      </div>
                      <span class="text-xs text-muted leading-tight truncate max-w-xs sm:max-w-md">
                        {{ s.descripcionArticulo }}
                      </span>
                    </div>
                  </td>

                  <!-- ALMACÉN -->
                  <td class="py-2.5 px-3.5 text-xs text-ink font-medium">
                    {{ s.nombreAlmacen }}
                  </td>

                  <!-- UBICACIÓN (Condicional) -->
                  @if (mostrarColumnaUbicacion()) {
                    <td class="py-2.5 px-3.5 text-xs text-muted">
                      {{ s.nombreUbicacion || '—' }}
                    </td>
                  }

                  <!-- CANT. DISPONIBLE -->
                  <td class="py-2.5 px-3.5 text-right font-mono text-xs font-medium">
                    @if (tieneStockDisponible(s)) {
                      <span class="text-ink">
                        {{ s.cantidadDisponible | number:'1.2-2' }}
                      </span>
                      <span class="text-slate-400 font-normal ml-1 text-[11px]">
                        {{ s.unidadMedida || 'un' }}
                      </span>
                    } @else {
                      <div class="inline-flex items-center gap-1.5 justify-end">
                        <span class="inline-flex items-center px-2 py-0.5 rounded text-[11px] font-semibold bg-red-50 text-red-600 border border-red-200">
                          Sin stock
                        </span>
                        <span class="text-slate-400 font-normal">
                          0.00 <span class="text-[10px]">{{ s.unidadMedida || 'un' }}</span>
                        </span>
                      </div>
                    }
                  </td>

                  <!-- CANT. RESERVADA -->
                  <td class="py-2.5 px-3.5 text-right font-mono text-xs">
                    @if (tieneStockReservado(s)) {
                      <span class="text-amber-600 font-semibold">
                        {{ s.cantidadReservada | number:'1.2-2' }}
                      </span>
                    } @else {
                      <span class="text-slate-400 font-normal">
                        0.00
                      </span>
                    }
                    <span class="text-slate-400 font-normal ml-1 text-[11px]">
                      {{ s.unidadMedida || 'un' }}
                    </span>
                  </td>

                  <!-- ACCIONES -->
                  <td class="py-2.5 px-3.5 text-center" (click)="$event.stopPropagation()">
                    <div class="flex items-center justify-center gap-1">
                      
                      <!-- Registrar movimiento (icono con tooltip) -->
                      @if (canCrear()) {
                        <button
                          type="button"
                          (click)="registrarMovimiento.emit(s)"
                          pTooltip="Registrar movimiento"
                          tooltipPosition="top"
                          aria-label="Registrar movimiento"
                          class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-muted hover:text-brand hover:bg-blue-50 transition cursor-pointer">
                          <i class="pi pi-plus-circle text-xs"></i>
                        </button>
                      }

                      <!-- Ver Lotes (icono pi pi-tags) -->
                      @if (canConsultar()) {
                        <button
                          type="button"
                          (click)="verLotes.emit(s)"
                          pTooltip="Trazabilidad por Lotes (HU-14)"
                          tooltipPosition="top"
                          aria-label="Trazabilidad por Lotes"
                          class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-muted hover:text-indigo-600 hover:bg-indigo-50 transition cursor-pointer">
                          <i class="pi pi-tags text-xs"></i>
                        </button>
                      }

                      <!-- Ver Kardex (icono de historial) -->
                      @if (canConsultar()) {
                        <button
                          type="button"
                          (click)="verKardex.emit(s)"
                          pTooltip="Ver Kardex"
                          tooltipPosition="top"
                          aria-label="Ver Kardex"
                          class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-muted hover:text-brand hover:bg-blue-50 transition cursor-pointer">
                          <i class="pi pi-history text-xs"></i>
                        </button>
                      }

                    </div>
                  </td>
                </tr>
              } @empty {
                <!-- Estado Vacío -->
                <tr>
                  <td
                    [colSpan]="mostrarColumnaUbicacion() ? 7 : 6"
                    class="py-12 px-4 text-center">
                    <div class="max-w-sm mx-auto flex flex-col items-center gap-2">
                      <div class="w-10 h-10 rounded-full bg-slate-100 flex items-center justify-center text-slate-400 mb-1">
                        <i class="pi pi-inbox text-lg"></i>
                      </div>
                      <p class="text-xs font-semibold text-ink">
                        No se encontraron saldos de inventario
                      </p>
                      <p class="text-[11px] text-muted">
                        No hay existencias registradas con los filtros actuales.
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
                            class="px-3 py-1.5 bg-brand hover:bg-brand-strong text-white rounded-lg text-xs font-semibold transition cursor-pointer">
                            + Registrar movimiento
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
export class SaldosInventarioTabla {
  readonly saldos = input.required<SaldoInventario[]>();
  readonly loading = input<boolean>(false);
  readonly highlightedIds = input<Set<number>>(new Set());
  readonly sortField = input<CampoOrdenacionSaldos | null>(null);
  readonly sortOrder = input<1 | -1>(1);
  readonly page = input<number>(1);
  readonly pageSize = input<number>(10);
  readonly totalRecords = input<number>(0);
  readonly canCrear = input<boolean>(false);
  readonly canConsultar = input<boolean>(false);
  readonly mostrarColumnaUbicacion = input<boolean>(false);

  readonly registrarMovimiento = output<SaldoInventario>();
  readonly verKardex = output<SaldoInventario>();
  readonly verLotes = output<SaldoInventario>();
  readonly sortChange = output<CampoOrdenacionSaldos>();
  readonly pageChange = output<{ page: number; pageSize: number }>();
  readonly limpiarFiltros = output<void>();
  readonly crearNuevo = output<void>();

  trackBySaldo(s: SaldoInventario): string | number {
    return s.id ?? `${s.idArticulo}_${s.idAlmacen}`;
  }

  tieneStockDisponible(s: SaldoInventario): boolean {
    return (s.cantidadDisponible ?? 0) > 0;
  }

  tieneStockReservado(s: SaldoInventario): boolean {
    return (s.cantidadReservada ?? 0) > 0;
  }

  onSort(field: CampoOrdenacionSaldos): void {
    this.sortChange.emit(field);
  }

  getSortIcon(field: CampoOrdenacionSaldos): string {
    if (this.sortField() !== field) {
      return 'pi pi-sort text-slate-300';
    }
    return this.sortOrder() === 1
      ? 'pi pi-sort-amount-up-alt text-brand'
      : 'pi pi-sort-amount-down text-brand';
  }

  isHighlighted(id?: number): boolean {
    return id != null && this.highlightedIds().has(id);
  }

  onFilaClick(s: SaldoInventario): void {
    if (this.canConsultar()) {
      this.verKardex.emit(s);
    }
  }

  handlePageChange(event: PaginatorState): void {
    const rows = event.rows ?? this.pageSize();
    const pageIndex = Math.floor((event.first ?? 0) / rows) + 1;
    this.pageChange.emit({ page: pageIndex, pageSize: rows });
  }
}

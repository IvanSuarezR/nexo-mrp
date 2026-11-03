import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { PaginatorModule, PaginatorState } from 'primeng/paginator';
import { SkeletonModule } from 'primeng/skeleton';
import { TooltipModule } from 'primeng/tooltip';
import { CampoOrdenacionProveedor, ProveedorResponse } from '../models/proveedor.models';

@Component({
  selector: 'app-proveedores-tabla',
  standalone: true,
  imports: [CommonModule, PaginatorModule, SkeletonModule, TooltipModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="bg-white rounded-xl border border-line shadow-xs overflow-hidden">
      <div class="overflow-x-auto">
        <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[860px]">
          <thead>
            <tr class="border-b border-line bg-subtle text-[0.6875rem] font-semibold text-muted uppercase tracking-wider">
              <th class="hidden 2xl:table-cell py-2.5 px-3.5 w-14 text-center">ID</th>

              <!-- RAZÓN SOCIAL (Ordenable) -->
              <th
                class="py-2.5 px-3.5 min-w-[170px] w-[24%] cursor-pointer select-none hover:text-ink transition-colors"
                (click)="onSort('razonSocial')"
                title="Ordenar por razón social">
                <div class="flex items-center gap-1.5">
                  <span>Razón social</span>
                  <i [class]="getSortIcon('razonSocial')" class="text-[10px]"></i>
                </div>
              </th>

              <th class="py-2.5 px-3.5 min-w-[120px]">Contacto</th>
              <th class="py-2.5 px-3.5">Teléfono</th>
              <th class="py-2.5 px-3.5 min-w-[150px] w-[22%]">Email</th>

              <!-- LEAD TIME (Ordenable) -->
              <th
                class="py-2.5 px-3.5 min-w-[90px] cursor-pointer select-none hover:text-ink transition-colors"
                (click)="onSort('leadTimeDias')"
                title="Ordenar por tiempo de entrega">
                <div class="flex items-center gap-1.5">
                  <span>Entrega</span>
                  <i [class]="getSortIcon('leadTimeDias')" class="text-[10px]"></i>
                </div>
              </th>

              <th class="py-2.5 px-3.5 w-28 text-center">Estado</th>
              <th class="py-2.5 px-3.5 w-40 text-center">Acciones</th>
            </tr>
          </thead>

          <tbody class="divide-y divide-slate-100">
            @if (loading()) {
              @for (i of [1, 2, 3, 4, 5, 6]; track i) {
                <tr class="h-12">
                  <td class="hidden 2xl:table-cell py-2.5 px-3.5 text-center"><p-skeleton width="1.5rem" height="1rem" styleClass="mx-auto" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="10rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="6rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="6rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="8rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="4rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="4rem" height="1.25rem" styleClass="mx-auto" /></td>
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="6rem" height="1.5rem" styleClass="mx-auto" /></td>
                </tr>
              }
            } @else {
              @for (p of proveedores(); track p.id) {
                <tr
                  (click)="verDetalle.emit(p)"
                  tabindex="0"
                  (keydown.enter)="verDetalle.emit(p)"
                  class="hover:bg-slate-50/80 transition-colors cursor-pointer group focus:outline-none focus:bg-blue-50/40">

                  <td class="hidden 2xl:table-cell py-2.5 px-3.5 text-center font-mono text-[11px] text-muted">
                    #{{ p.id }}
                  </td>

                  <td class="py-2.5 px-3.5 text-xs text-ink font-semibold leading-snug group-hover:text-brand transition-colors">
                    <span class="line-clamp-2 [overflow-wrap:anywhere]" [title]="p.razonSocial">{{ p.razonSocial }}</span>
                  </td>

                  <td class="py-2.5 px-3.5 text-xs text-ink">
                    <span class="line-clamp-2 [overflow-wrap:anywhere]" [title]="p.contacto || ''">{{ p.contacto || '—' }}</span>
                  </td>

                  <td class="py-2.5 px-3.5 text-xs text-muted font-mono whitespace-nowrap">
                    {{ p.telefono || '—' }}
                  </td>

                  <td class="py-2.5 px-3.5 text-xs text-muted max-w-0 truncate" [title]="p.email || ''">
                    {{ p.email || '—' }}
                  </td>

                  <td class="py-2.5 px-3.5 text-xs text-ink font-mono whitespace-nowrap">
                    {{ formatLeadTime(p.leadTimeDias) }}
                  </td>

                  <td class="py-2.5 px-3.5 text-center">
                    @if (p.activo) {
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

                  <td class="py-2.5 px-3.5 text-center" (click)="$event.stopPropagation()">
                    <div class="flex items-center justify-center gap-1">
                      <button
                        type="button"
                        (click)="verDetalle.emit(p)"
                        pTooltip="Ver detalle"
                        tooltipPosition="top"
                        aria-label="Ver detalle del proveedor"
                        class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-muted hover:text-brand hover:bg-blue-50 transition cursor-pointer">
                        <i class="pi pi-eye text-xs"></i>
                      </button>

                      <button
                        type="button"
                        (click)="verArticulos.emit(p)"
                        pTooltip="Artículos suministrados"
                        tooltipPosition="top"
                        aria-label="Artículos suministrados"
                        class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-muted hover:text-brand hover:bg-blue-50 transition cursor-pointer">
                        <i class="pi pi-box text-xs"></i>
                      </button>

                      @if (canEditar()) {
                        <button
                          type="button"
                          (click)="editar.emit(p)"
                          pTooltip="Editar proveedor"
                          tooltipPosition="top"
                          aria-label="Editar proveedor"
                          class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-muted hover:text-brand hover:bg-blue-50 transition cursor-pointer">
                          <i class="pi pi-pencil text-xs"></i>
                        </button>
                      }

                      @if (canDesactivar()) {
                        @if (p.activo) {
                          <button
                            type="button"
                            (click)="desactivar.emit(p)"
                            pTooltip="Desactivar proveedor"
                            tooltipPosition="top"
                            aria-label="Desactivar proveedor"
                            class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-muted hover:text-red-600 hover:bg-red-50 transition cursor-pointer">
                            <i class="pi pi-ban text-xs"></i>
                          </button>
                        } @else {
                          <button
                            type="button"
                            (click)="reactivar.emit(p)"
                            pTooltip="Reactivar proveedor"
                            tooltipPosition="top"
                            aria-label="Reactivar proveedor"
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
                  <td colspan="8" class="py-12 text-center text-muted">
                    <div class="flex flex-col items-center justify-center space-y-2">
                      <div class="w-12 h-12 rounded-full bg-slate-100 flex items-center justify-center text-muted mb-1">
                        <i class="pi pi-users text-2xl"></i>
                      </div>
                      <p class="font-medium text-slate-700">No se encontraron proveedores</p>
                      <p class="text-[11px] text-muted">Intenta modificando los filtros de búsqueda o registra un nuevo proveedor.</p>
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
                            class="px-3 py-1.5 bg-brand hover:bg-brand-strong text-white rounded-lg text-xs font-semibold transition cursor-pointer">
                            + Nuevo proveedor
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
export class ProveedoresTabla {
  readonly proveedores = input.required<ProveedorResponse[]>();
  readonly loading = input<boolean>(false);
  readonly sortField = input<CampoOrdenacionProveedor | null>(null);
  readonly sortOrder = input<1 | -1>(1);
  readonly page = input<number>(1);
  readonly pageSize = input<number>(10);
  readonly totalRecords = input<number>(0);
  readonly canEditar = input<boolean>(false);
  readonly canDesactivar = input<boolean>(false);
  readonly canCrear = input<boolean>(false);

  readonly verDetalle = output<ProveedorResponse>();
  readonly verArticulos = output<ProveedorResponse>();
  readonly editar = output<ProveedorResponse>();
  readonly desactivar = output<ProveedorResponse>();
  readonly reactivar = output<ProveedorResponse>();
  readonly sortChange = output<CampoOrdenacionProveedor>();
  readonly pageChange = output<{ page: number; pageSize: number }>();
  readonly limpiarFiltros = output<void>();
  readonly crearNuevo = output<void>();

  onSort(field: CampoOrdenacionProveedor): void {
    this.sortChange.emit(field);
  }

  getSortIcon(field: CampoOrdenacionProveedor): string {
    if (this.sortField() !== field) {
      return 'pi pi-sort text-muted';
    }
    return this.sortOrder() === 1
      ? 'pi pi-sort-amount-up-alt text-brand'
      : 'pi pi-sort-amount-down text-brand';
  }

  formatLeadTime(leadTime: number | null): string {
    if (leadTime == null) return '—';
    if (leadTime === 1) return '1 día';
    return `${leadTime} días`;
  }

  handlePageChange(event: PaginatorState): void {
    const rows = event.rows ?? this.pageSize();
    const pageIndex = Math.floor((event.first ?? 0) / rows) + 1;
    this.pageChange.emit({ page: pageIndex, pageSize: rows });
  }
}

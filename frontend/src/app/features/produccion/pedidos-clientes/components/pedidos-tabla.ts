import { CommonModule, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { PaginatorModule, PaginatorState } from 'primeng/paginator';
import { SkeletonModule } from 'primeng/skeleton';
import { TooltipModule } from 'primeng/tooltip';
import { ESTADO_PEDIDO_LABELS, PedidoResponse } from '../models/pedido.models';
import { CampoOrdenacionPedido } from '../services/pedidos.store';

@Component({
  selector: 'app-pedidos-tabla',
  standalone: true,
  imports: [CommonModule, DatePipe, PaginatorModule, SkeletonModule, TooltipModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="bg-white rounded-xl border border-[#E2E8F0] shadow-xs overflow-hidden">
      <div class="overflow-x-auto">
        <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[1040px]">
          <thead>
            <tr class="border-b border-[#E2E8F0] bg-[#F8FAFC] text-[0.6875rem] font-semibold text-[#64748B] uppercase tracking-wider">
              <th
                class="py-2.5 px-3.5 min-w-[150px] cursor-pointer select-none hover:text-[#0F172A] transition-colors"
                (click)="onSort('codigoPedido')"
                title="Ordenar por código">
                <div class="flex items-center gap-1.5">
                  <span>Código</span>
                  <i [class]="getSortIcon('codigoPedido')" class="text-[10px]"></i>
                </div>
              </th>

              <th
                class="py-2.5 px-3.5 min-w-[180px] cursor-pointer select-none hover:text-[#0F172A] transition-colors"
                (click)="onSort('cliente')"
                title="Ordenar por cliente">
                <div class="flex items-center gap-1.5">
                  <span>Cliente</span>
                  <i [class]="getSortIcon('cliente')" class="text-[10px]"></i>
                </div>
              </th>

              <th class="py-2.5 px-3.5 w-28">Emisión</th>

              <th
                class="py-2.5 px-3.5 w-32 cursor-pointer select-none hover:text-[#0F172A] transition-colors"
                (click)="onSort('fechaComprometida')"
                title="Ordenar por fecha comprometida">
                <div class="flex items-center gap-1.5">
                  <span>Comprometida</span>
                  <i [class]="getSortIcon('fechaComprometida')" class="text-[10px]"></i>
                </div>
              </th>

              <th class="py-2.5 px-3.5 w-24 text-center">Líneas</th>
              <th class="py-2.5 px-3.5 w-32 text-center">Estado</th>
              <th class="py-2.5 px-3.5 w-32 text-center">Acciones</th>
            </tr>
          </thead>

          <tbody class="divide-y divide-slate-100">
            @if (loading()) {
              @for (i of [1, 2, 3, 4, 5, 6]; track i) {
                <tr class="h-12">
                  <td class="py-2.5 px-3.5"><p-skeleton width="8rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="10rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="5rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="5rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="2rem" height="1rem" styleClass="mx-auto" /></td>
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="5rem" height="1.25rem" styleClass="mx-auto" /></td>
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="4.5rem" height="1.5rem" styleClass="mx-auto" /></td>
                </tr>
              }
            } @else {
              @for (p of pedidos(); track p.id) {
                <tr
                  (click)="verDetalle.emit(p)"
                  tabindex="0"
                  (keydown.enter)="verDetalle.emit(p)"
                  class="hover:bg-slate-50/80 transition-colors cursor-pointer group focus:outline-none focus:bg-blue-50/40">

                  <td class="py-2.5 px-3.5 text-xs font-mono font-semibold text-[#2563EB] group-hover:underline">
                    {{ p.codigoPedido }}
                  </td>

                  <td class="py-2.5 px-3.5 text-xs text-[#0F172A] font-semibold leading-snug">
                    {{ p.cliente }}
                  </td>

                  <td class="py-2.5 px-3.5 text-xs text-[#64748B] font-mono">
                    {{ p.fechaEmision | date: 'dd/MM/yyyy' }}
                  </td>

                  <td class="py-2.5 px-3.5 text-xs text-[#0F172A] font-mono">
                    {{ p.fechaComprometida | date: 'dd/MM/yyyy' }}
                  </td>

                  <td class="py-2.5 px-3.5 text-center text-xs text-[#0F172A] font-mono">
                    {{ p.lineas.length }}
                  </td>

                  <td class="py-2.5 px-3.5 text-center">
                    <span
                      class="inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-semibold border"
                      [class]="estadoClase(p)">
                      {{ estadoLabel(p) }}
                    </span>
                  </td>

                  <td class="py-2.5 px-3.5 text-center" (click)="$event.stopPropagation()">
                    <div class="flex items-center justify-center gap-1">
                      <button
                        type="button"
                        (click)="verDetalle.emit(p)"
                        pTooltip="Ver detalle"
                        tooltipPosition="top"
                        aria-label="Ver detalle del pedido"
                        class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-[#64748B] hover:text-[#2563EB] hover:bg-blue-50 transition cursor-pointer">
                        <i class="pi pi-eye text-xs"></i>
                      </button>

                      @if (canEditar() && p.estado !== 'CANCELADO') {
                        <button
                          type="button"
                          (click)="editar.emit(p)"
                          pTooltip="Editar pedido"
                          tooltipPosition="top"
                          aria-label="Editar pedido"
                          class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-[#64748B] hover:text-[#2563EB] hover:bg-blue-50 transition cursor-pointer">
                          <i class="pi pi-pencil text-xs"></i>
                        </button>
                      }

                      @if (canCancelar() && p.estado !== 'CANCELADO') {
                        <button
                          type="button"
                          (click)="cancelar.emit(p)"
                          pTooltip="Cancelar pedido"
                          tooltipPosition="top"
                          aria-label="Cancelar pedido"
                          class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-slate-400 hover:text-red-600 hover:bg-red-50 transition cursor-pointer">
                          <i class="pi pi-ban text-xs"></i>
                        </button>
                      }
                    </div>
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="7" class="py-12 text-center text-[#64748B]">
                    <div class="flex flex-col items-center justify-center space-y-2">
                      <div class="w-12 h-12 rounded-full bg-slate-100 flex items-center justify-center text-slate-400 mb-1">
                        <i class="pi pi-shopping-cart text-2xl"></i>
                      </div>
                      <p class="font-medium text-slate-700">No se encontraron pedidos</p>
                      <p class="text-[11px] text-slate-400">Intenta modificando los filtros o registra un nuevo pedido de cliente.</p>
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
                            class="px-3 py-1.5 bg-[#2563EB] hover:bg-[#1D4ED8] text-white rounded-lg text-xs font-semibold transition cursor-pointer">
                            + Nuevo pedido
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
export class PedidosTabla {
  readonly pedidos = input.required<PedidoResponse[]>();
  readonly loading = input<boolean>(false);
  readonly sortField = input<CampoOrdenacionPedido | null>(null);
  readonly sortOrder = input<1 | -1>(1);
  readonly page = input<number>(1);
  readonly pageSize = input<number>(10);
  readonly totalRecords = input<number>(0);
  readonly canCrear = input<boolean>(false);
  readonly canEditar = input<boolean>(false);
  readonly canCancelar = input<boolean>(false);

  readonly verDetalle = output<PedidoResponse>();
  readonly editar = output<PedidoResponse>();
  readonly cancelar = output<PedidoResponse>();
  readonly sortChange = output<CampoOrdenacionPedido>();
  readonly pageChange = output<{ page: number; pageSize: number }>();
  readonly limpiarFiltros = output<void>();
  readonly crearNuevo = output<void>();

  onSort(field: CampoOrdenacionPedido): void {
    this.sortChange.emit(field);
  }

  getSortIcon(field: CampoOrdenacionPedido): string {
    if (this.sortField() !== field) {
      return 'pi pi-sort text-slate-300';
    }
    return this.sortOrder() === 1
      ? 'pi pi-sort-amount-up-alt text-[#2563EB]'
      : 'pi pi-sort-amount-down text-[#2563EB]';
  }

  estadoLabel(p: PedidoResponse): string {
    return ESTADO_PEDIDO_LABELS[p.estado].label;
  }

  estadoClase(p: PedidoResponse): string {
    return ESTADO_PEDIDO_LABELS[p.estado].badgeClass;
  }

  handlePageChange(event: PaginatorState): void {
    const rows = event.rows ?? this.pageSize();
    const pageIndex = Math.floor((event.first ?? 0) / rows) + 1;
    this.pageChange.emit({ page: pageIndex, pageSize: rows });
  }
}

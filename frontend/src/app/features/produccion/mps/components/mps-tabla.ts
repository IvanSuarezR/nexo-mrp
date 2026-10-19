import { CommonModule, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { TableModule } from 'primeng/table';
import { TooltipModule } from 'primeng/tooltip';
import { MpsResponse } from '../models/mps.models';

@Component({
  selector: 'app-mps-tabla',
  standalone: true,
  imports: [CommonModule, DecimalPipe, TableModule, TooltipModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="bg-white rounded-xl border border-[#E2E8F0] shadow-xs overflow-hidden">
      <div class="overflow-x-auto w-full">
        <p-table
          [value]="filas()"
          [loading]="loading()"
          [paginator]="true"
          [rows]="10"
          [rowsPerPageOptions]="[10, 25, 50]"
          [showCurrentPageReport]="true"
          currentPageReportTemplate="Mostrando {first} a {last} de {totalRecords} períodos"
          styleClass="p-datatable-sm w-full"
          [tableStyle]="{ 'min-width': '64rem' }"
        >
          <ng-template #header>
            <tr class="border-b border-[#E2E8F0] bg-slate-50/80 text-[11px] font-semibold text-[#64748B] uppercase tracking-wider">
              <th class="py-3 px-4 text-center w-14">ID</th>
              <th pSortableColumn="codigoArticulo" class="py-3 px-4 text-left min-w-[220px]">
                <div class="flex items-center gap-1">
                  <span>Artículo</span>
                  <p-sort-icon field="codigoArticulo" />
                </div>
              </th>
              <th pSortableColumn="anio" class="py-3 px-4 text-center w-20">
                <div class="flex items-center justify-center gap-1">
                  <span>Año</span>
                  <p-sort-icon field="anio" />
                </div>
              </th>
              <th pSortableColumn="semanaPeriodo" class="py-3 px-4 text-center w-24">
                <div class="flex items-center justify-center gap-1">
                  <span>Semana</span>
                  <p-sort-icon field="semanaPeriodo" />
                </div>
              </th>
              <th pSortableColumn="cantidadPronosticada" class="py-3 px-4 text-right w-32">
                <div class="flex items-center justify-end gap-1">
                  <span>Pronóstico</span>
                  <p-sort-icon field="cantidadPronosticada" />
                </div>
              </th>
              <th pSortableColumn="cantidadPedidosFirmes" class="py-3 px-4 text-right w-32">
                <div class="flex items-center justify-end gap-1">
                  <span>Pedidos firmes</span>
                  <p-sort-icon field="cantidadPedidosFirmes" />
                </div>
              </th>
              <th pSortableColumn="cantidadMpsFinal" class="py-3 px-4 text-right w-32">
                <div class="flex items-center justify-end gap-1">
                  <span>MPS final</span>
                  <p-sort-icon field="cantidadMpsFinal" />
                </div>
              </th>
              <th pSortableColumn="disponibleParaPrometer" class="py-3 px-4 text-right w-32">
                <div class="flex items-center justify-end gap-1">
                  <span>ATP</span>
                  <p-sort-icon field="disponibleParaPrometer" />
                </div>
              </th>
              <th class="py-3 px-4 text-center w-24">Acciones</th>
            </tr>
          </ng-template>

          <ng-template #body let-fila>
            <tr class="h-[52px] border-b border-slate-100 hover:bg-slate-50/70 transition-colors text-xs text-[#0F172A]">
              <td class="py-3 px-4 text-center font-mono text-slate-400">#{{ fila.id }}</td>

              <td class="py-3 px-4">
                <span class="font-mono font-bold text-[#2563EB]">{{ fila.codigoArticulo }}</span>
                <span class="text-[#0F172A] ml-2">{{ fila.descripcionArticulo }}</span>
                @if (fila.unidadMedida) {
                  <span class="text-[10px] text-slate-400 font-mono ml-1">({{ fila.unidadMedida }})</span>
                }
              </td>

              <td class="py-3 px-4 text-center font-mono text-slate-600">{{ fila.anio }}</td>
              <td class="py-3 px-4 text-center font-mono font-semibold text-[#0F172A]">
                S{{ fila.semanaPeriodo }}
              </td>

              <td class="py-3 px-4 text-right font-mono text-slate-600">
                {{ (fila.cantidadPronosticada ?? 0) | number: '1.0-4' }}
              </td>
              <td class="py-3 px-4 text-right font-mono text-slate-600">
                {{ (fila.cantidadPedidosFirmes ?? 0) | number: '1.0-4' }}
              </td>
              <td class="py-3 px-4 text-right font-mono font-bold text-[#0F172A]">
                {{ (fila.cantidadMpsFinal ?? 0) | number: '1.0-4' }}
              </td>
              <td class="py-3 px-4 text-right font-mono">
                @if ((fila.disponibleParaPrometer ?? 0) < 0) {
                  <span class="font-bold text-[#DC2626]" title="ATP negativo: sobreventa">
                    {{ fila.disponibleParaPrometer | number: '1.0-4' }}
                  </span>
                } @else {
                  <span class="font-semibold text-emerald-700">
                    {{ (fila.disponibleParaPrometer ?? 0) | number: '1.0-4' }}
                  </span>
                }
              </td>

              <td class="py-3 px-4 text-center">
                <div class="flex items-center justify-center gap-1">
                  @if (canEditar()) {
                    <button
                      type="button"
                      (click)="editar.emit(fila)"
                      pTooltip="Editar período"
                      tooltipPosition="top"
                      aria-label="Editar período del MPS"
                      class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-[#64748B] hover:text-[#2563EB] hover:bg-blue-50 transition cursor-pointer">
                      <i class="pi pi-pencil text-xs"></i>
                    </button>
                  }
                  @if (canEliminar()) {
                    <button
                      type="button"
                      (click)="eliminar.emit(fila)"
                      pTooltip="Eliminar período"
                      tooltipPosition="top"
                      aria-label="Eliminar período del MPS"
                      class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-slate-400 hover:text-red-600 hover:bg-red-50 transition cursor-pointer">
                      <i class="pi pi-trash text-xs"></i>
                    </button>
                  }
                </div>
              </td>
            </tr>
          </ng-template>

          <ng-template #emptymessage>
            <tr>
              <td colspan="9" class="text-center py-12 text-slate-400">
                <div class="flex flex-col items-center justify-center gap-2">
                  <i class="pi pi-calendar text-3xl text-slate-300"></i>
                  <p class="text-xs font-semibold text-slate-600">No hay períodos en el MPS</p>
                  <p class="text-[11px] text-slate-400">
                    Ajusta los filtros, registra un período manualmente o consolida los pedidos firmes.
                  </p>
                </div>
              </td>
            </tr>
          </ng-template>
        </p-table>
      </div>
    </div>
  `,
})
export class MpsTabla {
  readonly filas = input.required<MpsResponse[]>();
  readonly loading = input<boolean>(false);
  readonly canEditar = input<boolean>(false);
  readonly canEliminar = input<boolean>(false);

  readonly editar = output<MpsResponse>();
  readonly eliminar = output<MpsResponse>();
}

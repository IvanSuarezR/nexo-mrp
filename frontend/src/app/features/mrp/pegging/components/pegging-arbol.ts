import { CommonModule, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input, signal } from '@angular/core';
import { SkeletonModule } from 'primeng/skeleton';
import { TooltipModule } from 'primeng/tooltip';
import { PeggingFilaResponse } from '../../models/mrp.models';

/** Grupo de pegging por pedido de origen (el pegging no desagrega por orden padre). */
export interface PeggingGrupo {
  clave: string;
  pedidoOrigenId: number | null;
  pedidoOrigen: string | null;
  filas: PeggingFilaResponse[];
  totalAsignado: number;
}

/**
 * Árbol de pegging: pedido de cliente → producto terminado → componentes.
 *
 * La agrupación es por `pedidoOrigenId`; el backend entrega un pegging **agregado** (no
 * desagrega la cantidad por número de orden padre), por eso cada grupo lista sus componentes
 * con su artículo padre como referencia.
 */
@Component({
  selector: 'app-pegging-arbol',
  standalone: true,
  imports: [CommonModule, DecimalPipe, SkeletonModule, TooltipModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="bg-white rounded-xl border border-line shadow-xs overflow-hidden">
      <div class="overflow-x-auto">
        <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[880px]">
          <thead>
            <tr
              class="border-b border-line bg-subtle text-[0.6875rem] font-semibold text-muted uppercase tracking-wider">
              <th class="py-2.5 px-3.5 min-w-[280px]">Artículo</th>
              <th class="py-2.5 px-3.5 w-44">Artículo padre</th>
              <th class="py-2.5 px-3.5 w-24 text-center">Semana</th>
              <th class="py-2.5 px-3.5 w-32 text-right">Cantidad asignada</th>
              <th class="py-2.5 px-3.5 w-36 text-center">Orden planificada</th>
            </tr>
          </thead>

          <tbody class="divide-y divide-slate-100">
            @if (loading()) {
              @for (i of [1, 2, 3]; track i) {
                <tr class="h-[52px]">
                  <td class="py-2.5 px-3.5"><p-skeleton width="12rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="6rem" height="1rem" /></td>
                  <td class="py-2.5 px-3.5 text-center"><p-skeleton width="2.5rem" height="1rem" styleClass="mx-auto" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="5rem" height="1rem" styleClass="ml-auto" /></td>
                  <td class="py-2.5 px-3.5"><p-skeleton width="4rem" height="1rem" styleClass="mx-auto" /></td>
                </tr>
              }
            } @else {
              @for (grupo of grupos(); track grupo.clave) {
                <!-- Cabecera del grupo: pedido de origen -->
                <tr
                  class="bg-slate-50/80 border-y border-line cursor-pointer hover:bg-slate-100/80 transition-colors"
                  (click)="toggle(grupo.clave)"
                  tabindex="0"
                  (keydown.enter)="toggle(grupo.clave)"
                  [attr.aria-expanded]="esExpandido(grupo.clave)">
                  <td colspan="5" class="py-2 px-3.5">
                    <div class="flex items-center justify-between gap-3">
                      <div class="flex items-center gap-2">
                        <i
                          class="pi text-[10px] text-muted transition-transform"
                          [ngClass]="esExpandido(grupo.clave) ? 'pi-chevron-down' : 'pi-chevron-right'"></i>
                        <i class="pi pi-shopping-cart text-xs text-brand"></i>
                        <span class="text-xs font-bold text-ink">
                          @if (grupo.pedidoOrigenId !== null) {
                            {{ grupo.pedidoOrigen ?? 'Pedido #' + grupo.pedidoOrigenId }}
                          } @else {
                            Sin pedido de origen
                          }
                        </span>
                        <span
                          class="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-white border border-slate-200 text-muted font-mono">
                          {{ grupo.filas.length }} componente(s)
                        </span>
                      </div>
                      <div class="flex items-center gap-1.5 text-[11px] text-muted">
                        <span>Total asignado</span>
                        <span class="font-mono font-bold text-ink">
                          {{ grupo.totalAsignado | number: '1.0-2' }}
                        </span>
                      </div>
                    </div>
                  </td>
                </tr>

                <!-- Filas del grupo -->
                @if (esExpandido(grupo.clave)) {
                  @for (fila of grupo.filas; track fila.id) {
                    <tr class="hover:bg-slate-50/70 transition-colors">
                      <td class="py-2.5 px-3.5">
                        <span class="font-mono text-xs font-semibold text-brand">
                          {{ fila.articuloCodigo }}
                        </span>
                        <span class="text-xs text-ink ml-2">{{ fila.articuloDescripcion }}</span>
                      </td>
                      <td class="py-2.5 px-3.5 text-xs font-mono text-slate-600">
                        {{ fila.articuloPadreCodigo || '—' }}
                      </td>
                      <td class="py-2.5 px-3.5 text-center text-xs font-mono font-semibold text-ink">
                        S{{ fila.semanaPeriodo }}
                      </td>
                      <td class="py-2.5 px-3.5 text-right text-xs font-mono text-ink">
                        {{ fila.cantidadAsignada | number: '1.0-2' }}
                      </td>
                      <td class="py-2.5 px-3.5 text-center text-xs font-mono text-slate-500">
                        #{{ fila.ordenPlanificadaId }}
                      </td>
                    </tr>
                  }
                }
              } @empty {
                <tr>
                  <td colspan="5" class="py-12 text-center text-muted">
                    <div class="flex flex-col items-center justify-center space-y-1.5">
                      <i class="pi pi-sitemap text-2xl text-slate-300"></i>
                      <p class="font-medium text-slate-700 text-sm">Sin rastreo de origen</p>
                      <p class="text-[11px] text-muted">
                        La corrida seleccionada no generó pegging para los filtros aplicados.
                      </p>
                    </div>
                  </td>
                </tr>
              }
            }
          </tbody>
        </table>
      </div>

      @if (!loading() && grupos().length > 0) {
        <div class="flex items-center justify-end gap-2 px-3.5 py-2 border-t border-line bg-white">
          <button
            type="button"
            (click)="expandirTodos()"
            class="px-2.5 py-1 text-[11px] font-semibold text-brand hover:bg-blue-50 rounded-lg transition cursor-pointer">
            Expandir todo
          </button>
          <button
            type="button"
            (click)="colapsarTodos()"
            class="px-2.5 py-1 text-[11px] font-semibold text-muted hover:bg-slate-100 rounded-lg transition cursor-pointer">
            Colapsar todo
          </button>
        </div>
      }
    </div>
  `,
})
export class PeggingArbol {
  readonly filas = input<PeggingFilaResponse[]>([]);
  readonly loading = input<boolean>(false);

  private readonly expandidos = signal<ReadonlySet<string>>(new Set<string>());

  readonly grupos = computed<PeggingGrupo[]>(() => {
    const mapa = new Map<string, PeggingGrupo>();

    for (const fila of this.filas()) {
      const clave = fila.pedidoOrigenId !== null ? `pedido-${fila.pedidoOrigenId}` : 'sin-pedido';
      let grupo = mapa.get(clave);
      if (!grupo) {
        grupo = {
          clave,
          pedidoOrigenId: fila.pedidoOrigenId,
          pedidoOrigen: fila.pedidoOrigen ?? null,
          filas: [],
          totalAsignado: 0,
        };
        mapa.set(clave, grupo);
      }
      grupo.filas.push(fila);
      grupo.totalAsignado += fila.cantidadAsignada ?? 0;
    }

    return [...mapa.values()].sort(
      (a, b) => (a.pedidoOrigenId ?? Number.MAX_SAFE_INTEGER) - (b.pedidoOrigenId ?? Number.MAX_SAFE_INTEGER),
    );
  });

  esExpandido(clave: string): boolean {
    return this.expandidos().has(clave);
  }

  toggle(clave: string): void {
    this.expandidos.update((actual) => {
      const siguiente = new Set(actual);
      if (siguiente.has(clave)) {
        siguiente.delete(clave);
      } else {
        siguiente.add(clave);
      }
      return siguiente;
    });
  }

  expandirTodos(): void {
    this.expandidos.set(new Set(this.grupos().map((g) => g.clave)));
  }

  colapsarTodos(): void {
    this.expandidos.set(new Set<string>());
  }
}

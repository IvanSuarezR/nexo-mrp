import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { mensajeError } from '@shared/utils/api';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { SelectModule } from 'primeng/select';
import { CandidataCompra, OrdenCompra } from '../models/orden-compra.models';
import { OrdenesCompraService } from '../services/ordenes-compra.service';

/** Sp3-10: órdenes planificadas de compra de la última corrida oficial, agrupadas en un borrador por proveedor. */
@Component({
  selector: 'app-compras-desde-mrp-dialog',
  standalone: true,
  imports: [DatePipe, DecimalPipe, FormsModule, DialogModule, SelectModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog [visible]="visible()" (visibleChange)="visibleChange.emit($event)" [modal]="true" [draggable]="false"
      [resizable]="false" [style]="{ width: '56rem', maxWidth: '95vw' }" header="Generar órdenes de compra desde el MRP">
      <div class="space-y-3 pt-1">
        <p class="text-xs text-muted">
          Se arma un borrador por proveedor (el predeterminado de cada artículo) con su precio. Las que no tienen
          proveedor no se pueden elegir: asígnale uno en <strong class="text-ink">Compras › Proveedores</strong>.
        </p>
        <div class="max-w-xs">
          <label for="oc-mrp-horizonte" class="block text-xs font-semibold text-ink mb-1">Se liberan</label>
          <p-select inputId="oc-mrp-horizonte" [options]="horizontes" [ngModel]="horizonte()" (ngModelChange)="cambiarHorizonte($event)"
            optionLabel="label" optionValue="value" class="w-full" appendTo="body" />
        </div>
        <div class="rounded-xl border border-line overflow-hidden">
          <div class="overflow-x-auto max-h-[45vh]">
            <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[680px]">
              <thead class="sticky top-0 bg-subtle">
                <tr class="border-b border-line text-meta font-semibold text-muted uppercase tracking-wider">
                  <th class="py-2 px-3 w-10"><input type="checkbox" [checked]="todas()" (change)="marcarTodas($any($event.target).checked)" aria-label="Elegir todas" class="cursor-pointer" /></th>
                  <th class="py-2 px-3">Artículo</th>
                  <th class="py-2 px-3 text-right">Cantidad</th>
                  <th class="py-2 px-3">Proveedor</th>
                  <th class="py-2 px-3">Liberar</th>
                  <th class="py-2 px-3">Requerida</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @for (c of visibles(); track c.ordenPlanificadaId) {
                  <tr [class.opacity-60]="!c.proveedorId">
                    <td class="py-2 px-3"><input type="checkbox" [checked]="marcadas().has(c.ordenPlanificadaId)" [disabled]="!c.proveedorId"
                      (change)="alternar(c.ordenPlanificadaId)" [attr.aria-label]="'Elegir ' + c.articuloCodigo + ' semana ' + c.semana" class="cursor-pointer" /></td>
                    <td class="py-2 px-3 text-xs"><span class="font-mono font-semibold text-ink">{{ c.articuloCodigo }}</span>
                      <span class="block text-muted line-clamp-1">{{ c.articuloDescripcion }}</span></td>
                    <td class="py-2 px-3 text-xs text-right font-mono whitespace-nowrap">{{ c.cantidad | number: '1.0-4' }} {{ c.unidad }}</td>
                    <td class="py-2 px-3 text-xs" [class.text-amber-800]="!c.proveedorId">{{ c.proveedor || 'Sin proveedor' }}</td>
                    <td class="py-2 px-3 text-xs font-mono whitespace-nowrap">{{ c.fechaLiberacion | date: 'dd/MM/yyyy' }}</td>
                    <td class="py-2 px-3 text-xs font-mono whitespace-nowrap">{{ c.fechaRequerida | date: 'dd/MM/yyyy' }}</td>
                  </tr>
                } @empty {
                  <tr><td colspan="6" class="py-10 text-center text-xs text-muted">
                    {{ cargando() ? 'Buscando órdenes planificadas…' : candidatas().length ? 'Ninguna se libera en ese plazo: elige uno más largo.' : 'No hay órdenes planificadas de compra pendientes. Ejecuta una corrida oficial del MRP.' }}
                  </td></tr>
                }
              </tbody>
            </table>
          </div>
        </div>
        <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-2 pt-3 border-t border-line">
          <p class="text-xs text-muted">{{ marcadas().size }} elegidas · {{ proveedoresElegidos() }} proveedores</p>
          <div class="flex justify-end gap-2">
            <button type="button" (click)="visibleChange.emit(false)" class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg cursor-pointer">Cancelar</button>
            <button type="button" (click)="generar()" [disabled]="!marcadas().size || generando()"
              class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer disabled:opacity-60 disabled:cursor-not-allowed">
              {{ generando() ? 'Generando…' : 'Generar ' + proveedoresElegidos() + ' borradores' }}
            </button>
          </div>
        </div>
      </div>
    </p-dialog>
  `,
})
export class ComprasDesdeMrpDialog {
  private readonly service = inject(OrdenesCompraService);
  private readonly mensajes = inject(MessageService);

  readonly visible = input(false);
  readonly visibleChange = output<boolean>();
  readonly convertidas = output<OrdenCompra[]>();

  readonly candidatas = signal<CandidataCompra[]>([]);
  readonly marcadas = signal<Set<number>>(new Set());
  readonly cargando = signal(false);
  readonly generando = signal(false);
  readonly horizonte = signal(14);
  readonly horizontes = [
    { value: 7, label: 'En los próximos 7 días' },
    { value: 14, label: 'En las próximas 2 semanas' },
    { value: 28, label: 'En las próximas 4 semanas' },
    { value: 0, label: 'Todas las del horizonte' },
  ];

  readonly visibles = computed(() => {
    const dias = this.horizonte();
    if (!dias) return this.candidatas();
    const limite = new Date();
    limite.setDate(limite.getDate() + dias);
    const tope = limite.toISOString().slice(0, 10);
    return this.candidatas().filter((c) => c.fechaLiberacion <= tope);
  });
  readonly todas = computed(() => {
    const posibles = this.visibles().filter((c) => c.proveedorId);
    return posibles.length > 0 && posibles.every((c) => this.marcadas().has(c.ordenPlanificadaId));
  });
  readonly proveedoresElegidos = computed(
    () => new Set(this.candidatas().filter((c) => this.marcadas().has(c.ordenPlanificadaId)).map((c) => c.proveedorId)).size,
  );

  constructor() {
    effect(() => {
      if (this.visible()) this.cargar();
    });
  }

  private cargar(): void {
    this.cargando.set(true);
    this.marcadas.set(new Set());
    this.service.candidatas().subscribe({
      next: (lista) => {
        this.candidatas.set(lista);
        this.cargando.set(false);
      },
      error: (e) => {
        this.cargando.set(false);
        this.mensajes.add({ severity: 'error', summary: 'MRP', detail: mensajeError(e, 'No se pudieron leer las órdenes planificadas.') });
      },
    });
  }

  alternar(id: number): void {
    this.marcadas.update((a) => {
      const n = new Set(a);
      if (n.has(id)) n.delete(id);
      else n.add(id);
      return n;
    });
  }

  marcarTodas(marcar: boolean): void {
    this.marcadas.set(new Set(marcar ? this.visibles().filter((c) => c.proveedorId).map((c) => c.ordenPlanificadaId) : []));
  }

  cambiarHorizonte(dias: number): void {
    this.horizonte.set(dias);
    this.marcadas.set(new Set());
  }

  generar(): void {
    this.generando.set(true);
    this.service.desdeMrp([...this.marcadas()]).subscribe({
      next: (r) => {
        this.generando.set(false);
        this.convertidas.emit(r.creadas);
        this.mensajes.add({
          severity: r.creadas.length ? 'success' : 'warn',
          summary: `${r.creadas.length} borradores generados`,
          detail: r.omitidas.length ? 'Sin convertir: ' + r.omitidas.join(' ') : 'Revísalos y envíalos a aprobar.',
          life: r.omitidas.length ? 9000 : 4000,
        });
        this.visibleChange.emit(false);
      },
      error: (e) => {
        this.generando.set(false);
        this.mensajes.add({ severity: 'error', summary: 'No se generaron', detail: mensajeError(e, 'Inténtalo de nuevo.') });
      },
    });
  }
}

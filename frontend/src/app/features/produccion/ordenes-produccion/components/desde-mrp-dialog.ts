import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { SelectModule } from 'primeng/select';
import {
  almacenDeTerminados,
  CandidataMrp,
  mensajeError,
  OpcionesProduccion,
  OrdenProduccion,
} from '../models/orden-produccion.models';
import { OrdenesProduccionService } from '../services/ordenes-produccion.service';

/** Sp3-02: convierte órdenes planificadas de producción de la última corrida oficial en órdenes reales. */
@Component({
  selector: 'app-desde-mrp-dialog',
  standalone: true,
  imports: [DatePipe, DecimalPipe, FormsModule, DialogModule, SelectModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog [visible]="visible()" (visibleChange)="visibleChange.emit($event)" [modal]="true" [draggable]="false"
      [resizable]="false" [style]="{ width: '52rem', maxWidth: '95vw' }" header="Generar órdenes desde el MRP">
      <div class="space-y-3 pt-1">
        <p class="text-xs text-muted">
          Órdenes planificadas de producción de la <strong class="text-ink">última corrida oficial</strong> que todavía no
          tienen orden. Al generarlas, quedan liberadas en el MRP.
        </p>
        <div class="grid grid-cols-1 sm:grid-cols-3 gap-3">
          <div>
            <label for="mrp-horizonte" class="block text-xs font-semibold text-ink mb-1">Se liberan</label>
            <p-select inputId="mrp-horizonte" [options]="horizontes" [ngModel]="horizonte()" (ngModelChange)="cambiarHorizonte($event)"
              optionLabel="label" optionValue="value" class="w-full" appendTo="body" />
          </div>
          <div>
            <label for="mrp-alm-comp" class="block text-xs font-semibold text-ink mb-1">Toma los componentes de</label>
            <p-select inputId="mrp-alm-comp" [options]="opciones()?.almacenes ?? []" [(ngModel)]="almacenComponentes"
              optionLabel="nombre" optionValue="id" placeholder="Cualquier almacén con stock" [showClear]="true"
              class="w-full" appendTo="body" />
          </div>
          <div>
            <label for="mrp-alm-dest" class="block text-xs font-semibold text-ink mb-1">Entrega el terminado en</label>
            <p-select inputId="mrp-alm-dest" [options]="opciones()?.almacenes ?? []" [(ngModel)]="almacenDestino"
              optionLabel="nombre" optionValue="id" placeholder="Almacén" class="w-full" appendTo="body" />
          </div>
        </div>
        <div class="rounded-xl border border-line overflow-hidden">
          <div class="overflow-x-auto max-h-[45vh]">
            <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[620px]">
              <thead class="sticky top-0 bg-subtle">
                <tr class="border-b border-line text-meta font-semibold text-muted uppercase tracking-wider">
                  <th class="py-2 px-3 w-10">
                    <input type="checkbox" [checked]="todasMarcadas()" (change)="marcarTodas($any($event.target).checked)"
                      aria-label="Elegir todas las órdenes" class="cursor-pointer" />
                  </th>
                  <th class="py-2 px-3">Artículo</th>
                  <th class="py-2 px-3 text-right">Cantidad</th>
                  <th class="py-2 px-3">Liberar</th>
                  <th class="py-2 px-3">Requerida</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @for (c of visibles(); track c.ordenPlanificadaId) {
                  <tr [class.opacity-60]="!c.tieneEstructura">
                    <td class="py-2 px-3">
                      <input type="checkbox" [checked]="marcadas().has(c.ordenPlanificadaId)" [disabled]="!c.tieneEstructura"
                        (change)="alternar(c.ordenPlanificadaId)" [attr.aria-label]="'Elegir ' + c.articuloCodigo + ' semana ' + c.semana"
                        class="cursor-pointer" />
                    </td>
                    <td class="py-2 px-3 text-xs">
                      <span class="font-mono font-semibold text-ink">{{ c.articuloCodigo }}</span>
                      <span class="block text-muted line-clamp-1">{{ c.articuloDescripcion }}</span>
                      @if (!c.tieneEstructura) { <span class="block text-meta text-amber-800">Sin lista de materiales activa</span> }
                    </td>
                    <td class="py-2 px-3 text-xs text-right font-mono">{{ c.cantidad | number: '1.0-4' }}</td>
                    <td class="py-2 px-3 text-xs font-mono whitespace-nowrap">{{ c.fechaLiberacion | date: 'dd/MM/yyyy' }}</td>
                    <td class="py-2 px-3 text-xs font-mono whitespace-nowrap">{{ c.fechaRequerida | date: 'dd/MM/yyyy' }}</td>
                  </tr>
                } @empty {
                  <tr><td colspan="5" class="py-10 text-center text-xs text-muted">
                    {{ cargando() ? 'Buscando órdenes planificadas…' : (candidatas().length ? 'Ninguna se libera en ese plazo: elige un plazo más largo.' : 'No hay órdenes planificadas de producción pendientes. Ejecuta una corrida oficial del MRP.') }}
                  </td></tr>
                }
              </tbody>
            </table>
          </div>
        </div>
        <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-2 pt-3 border-t border-line">
          <p class="text-xs text-muted">{{ marcadas().size }} de {{ visibles().length }} elegidas · {{ candidatas().length }} pendientes en total</p>
          <div class="flex justify-end gap-2">
            <button type="button" (click)="visibleChange.emit(false)"
              class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg cursor-pointer">Cancelar</button>
            <button type="button" (click)="generar()" [disabled]="!marcadas().size || generando()"
              class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer disabled:opacity-60 disabled:cursor-not-allowed">
              {{ generando() ? 'Generando…' : 'Generar ' + marcadas().size + ' órdenes' }}
            </button>
          </div>
        </div>
      </div>
    </p-dialog>
  `,
})
export class DesdeMrpDialog {
  private readonly service = inject(OrdenesProduccionService);
  private readonly mensajes = inject(MessageService);

  readonly visible = input(false);
  readonly opciones = input<OpcionesProduccion | null>(null);
  readonly visibleChange = output<boolean>();
  readonly convertidas = output<OrdenProduccion[]>();

  readonly candidatas = signal<CandidataMrp[]>([]);
  readonly marcadas = signal<Set<number>>(new Set());
  readonly cargando = signal(false);
  readonly generando = signal(false);
  readonly almacenComponentes = signal<number | null>(null);
  readonly almacenDestino = signal<number | null>(null);

  readonly horizontes = [
    { value: 7, label: 'En los próximos 7 días' },
    { value: 14, label: 'En las próximas 2 semanas' },
    { value: 28, label: 'En las próximas 4 semanas' },
    { value: 0, label: 'Todas las del horizonte' },
  ];
  readonly horizonte = signal(14);

  /** Las atrasadas y las que se liberan dentro del plazo elegido: convertir todo el horizonte no es lo habitual. */
  readonly visibles = computed(() => {
    const dias = this.horizonte();
    if (!dias) return this.candidatas();
    const limite = new Date();
    limite.setDate(limite.getDate() + dias);
    const tope = limite.toISOString().slice(0, 10);
    return this.candidatas().filter((c) => c.fechaLiberacion <= tope);
  });

  readonly todasMarcadas = computed(() => {
    const posibles = this.visibles().filter((c) => c.tieneEstructura);
    return posibles.length > 0 && posibles.every((c) => this.marcadas().has(c.ordenPlanificadaId));
  });

  constructor() {
    effect(() => {
      if (this.visible()) this.cargar();
    });
    effect(() => {
      const almacenes = this.opciones()?.almacenes ?? [];
      if (almacenes.length && !this.almacenDestino()) this.almacenDestino.set(almacenDeTerminados(almacenes));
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
    this.marcadas.update((actual) => {
      const nuevo = new Set(actual);
      if (nuevo.has(id)) nuevo.delete(id);
      else nuevo.add(id);
      return nuevo;
    });
  }

  marcarTodas(marcar: boolean): void {
    this.marcadas.set(
      new Set(marcar ? this.visibles().filter((c) => c.tieneEstructura).map((c) => c.ordenPlanificadaId) : []),
    );
  }

  cambiarHorizonte(dias: number): void {
    this.horizonte.set(dias);
    this.marcadas.set(new Set());
  }

  generar(): void {
    const comp = this.almacenComponentes();
    const dest = this.almacenDestino();
    if (!dest) {
      this.mensajes.add({ severity: 'warn', summary: 'Falta el almacén', detail: 'Elige a qué almacén entra el terminado.' });
      return;
    }
    this.generando.set(true);
    this.service.desdeMrp([...this.marcadas()], comp, dest).subscribe({
      next: (r) => {
        this.generando.set(false);
        this.convertidas.emit(r.creadas);
        this.mensajes.add({
          severity: r.creadas.length ? 'success' : 'warn',
          summary: `${r.creadas.length} órdenes generadas`,
          detail: r.omitidas.length ? 'Sin convertir: ' + r.omitidas.join(' ') : 'Ya están en la lista, planificadas.',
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

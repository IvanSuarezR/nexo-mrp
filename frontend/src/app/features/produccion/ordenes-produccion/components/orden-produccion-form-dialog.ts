import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { SelectModule } from 'primeng/select';
import {
  almacenDeTerminados,
  hoyIso,
  mensajeError,
  OpcionesProduccion,
  OrdenProduccion,
} from '../models/orden-produccion.models';
import { OrdenesProduccionService } from '../services/ordenes-produccion.service';

/** HU-30: nueva orden de producción a mano (las del MRP se generan desde su propio diálogo). */
@Component({
  selector: 'app-orden-produccion-form-dialog',
  standalone: true,
  imports: [FormsModule, DialogModule, InputNumberModule, SelectModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog [visible]="visible()" (visibleChange)="cerrar($event)" [modal]="true" [draggable]="false" [resizable]="false"
      [style]="{ width: '34rem', maxWidth: '95vw' }" header="Nueva orden de producción">
      <form class="space-y-3 pt-1" (ngSubmit)="guardar()" novalidate>
        @if (!opciones()?.articulos?.length) {
          <p class="text-xs text-amber-800 bg-amber-50 border border-amber-200 rounded-lg px-3 py-2">
            No hay artículos para fabricar: hace falta un artículo de origen Fabricado con su lista de materiales activa.
          </p>
        }
        <div>
          <label for="op-articulo" class="block text-xs font-semibold text-ink mb-1">Artículo a fabricar</label>
          <p-select inputId="op-articulo" [options]="articulos()" [(ngModel)]="articuloId" name="articulo"
            optionLabel="etiqueta" optionValue="id" [filter]="true" filterBy="etiqueta" placeholder="Elige un artículo"
            class="w-full" appendTo="body" (onBlur)="tocado.set(true)" />
          @if (tocado() && !articuloId()) {
            <p class="text-meta text-red-700 mt-1">Elige el artículo que vas a fabricar.</p>
          }
        </div>
        <div>
          <label for="op-cantidad" class="block text-xs font-semibold text-ink mb-1">Cantidad</label>
          <p-inputnumber inputId="op-cantidad" [(ngModel)]="cantidad" name="cantidad" [min]="0" [maxFractionDigits]="4"
            locale="es-BO" class="w-full" inputStyleClass="w-full" (onBlur)="tocado.set(true)" />
          @if (tocado() && !(cantidad() > 0)) {
            <p class="text-meta text-red-700 mt-1">La cantidad debe ser mayor que cero.</p>
          }
        </div>
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label for="op-inicio" class="block text-xs font-semibold text-ink mb-1">Inicio</label>
            <input id="op-inicio" type="date" [(ngModel)]="inicio" name="inicio"
              class="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink" />
          </div>
          <div>
            <label for="op-entrega" class="block text-xs font-semibold text-ink mb-1">Entrega</label>
            <input id="op-entrega" type="date" [(ngModel)]="entrega" name="entrega" [min]="inicio()"
              class="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink" />
            @if (entrega() && inicio() && entrega() < inicio()) {
              <p class="text-meta text-red-700 mt-1">La entrega no puede ser antes del inicio.</p>
            }
          </div>
        </div>
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label for="op-alm-comp" class="block text-xs font-semibold text-ink mb-1">Toma los componentes de</label>
            <p-select inputId="op-alm-comp" [options]="opciones()?.almacenes ?? []" [(ngModel)]="almacenComponentes"
              name="almacenComponentes" optionLabel="nombre" optionValue="id" placeholder="Cualquier almacén con stock"
              [showClear]="true" class="w-full" appendTo="body" />
          </div>
          <div>
            <label for="op-alm-dest" class="block text-xs font-semibold text-ink mb-1">Entrega el terminado en</label>
            <p-select inputId="op-alm-dest" [options]="opciones()?.almacenes ?? []" [(ngModel)]="almacenDestino"
              name="almacenDestino" optionLabel="nombre" optionValue="id" placeholder="Almacén" class="w-full" appendTo="body" />
          </div>
        </div>
        <div>
          <label for="op-obs" class="block text-xs font-semibold text-ink mb-1">Observaciones <span class="text-muted font-normal">(opcional)</span></label>
          <textarea id="op-obs" rows="2" maxlength="500" [(ngModel)]="observaciones" name="observaciones"
            class="w-full px-3 py-2 bg-slate-50 border border-line rounded-lg text-xs text-ink"></textarea>
        </div>
        <div class="flex justify-end gap-2 pt-3 border-t border-line">
          <button type="button" (click)="cerrar(false)"
            class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg cursor-pointer">Cancelar</button>
          <button type="submit" [disabled]="guardando()"
            class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer disabled:opacity-60">
            {{ guardando() ? 'Creando…' : 'Crear orden' }}
          </button>
        </div>
      </form>
    </p-dialog>
  `,
})
export class OrdenProduccionFormDialog {
  private readonly service = inject(OrdenesProduccionService);
  private readonly mensajes = inject(MessageService);

  readonly visible = input(false);
  readonly opciones = input<OpcionesProduccion | null>(null);
  readonly visibleChange = output<boolean>();
  readonly creada = output<OrdenProduccion>();

  readonly articuloId = signal<number | null>(null);
  readonly cantidad = signal<number>(0);
  readonly inicio = signal(hoyIso());
  readonly entrega = signal(hoyIso());
  readonly almacenComponentes = signal<number | null>(null);
  readonly almacenDestino = signal<number | null>(null);
  readonly observaciones = signal('');
  readonly tocado = signal(false);
  readonly guardando = signal(false);

  readonly articulos = computed(() =>
    (this.opciones()?.articulos ?? []).map((a) => ({ id: a.id, etiqueta: `${a.codigo} · ${a.descripcion}` })),
  );

  constructor() {
    // Por defecto los componentes salen de cualquier almacén con stock y el terminado va al de terminados.
    effect(() => {
      const almacenes = this.opciones()?.almacenes ?? [];
      if (this.visible() && almacenes.length && !this.almacenDestino()) {
        this.almacenDestino.set(almacenDeTerminados(almacenes));
      }
    });
  }

  guardar(): void {
    this.tocado.set(true);
    const articuloId = this.articuloId();
    const comp = this.almacenComponentes();
    const dest = this.almacenDestino();
    if (!articuloId || !(this.cantidad() > 0) || !dest || this.entrega() < this.inicio()) {
      if (!dest) {
        this.mensajes.add({ severity: 'warn', summary: 'Falta el almacén', detail: 'Elige a qué almacén entra el terminado.' });
      }
      return;
    }
    this.guardando.set(true);
    this.service
      .crear({
        articuloId,
        cantidad: this.cantidad(),
        fechaInicio: this.inicio(),
        fechaEntrega: this.entrega(),
        almacenComponentesId: comp,
        almacenDestinoId: dest,
        observaciones: this.observaciones().trim() || null,
      })
      .subscribe({
        next: (orden) => {
          this.guardando.set(false);
          this.mensajes.add({ severity: 'success', summary: 'Orden creada', detail: `${orden.codigo}: ${orden.articuloCodigo}` });
          this.creada.emit(orden);
          this.reiniciar();
          this.visibleChange.emit(false);
        },
        error: (e) => {
          this.guardando.set(false);
          this.mensajes.add({ severity: 'error', summary: 'No se creó la orden', detail: mensajeError(e, 'Revisa los datos e inténtalo de nuevo.') });
        },
      });
  }

  cerrar(visible: boolean): void {
    if (!visible) this.tocado.set(false);
    this.visibleChange.emit(visible);
  }

  private reiniciar(): void {
    this.articuloId.set(null);
    this.cantidad.set(0);
    this.inicio.set(hoyIso());
    this.entrega.set(hoyIso());
    this.observaciones.set('');
    this.tocado.set(false);
  }
}

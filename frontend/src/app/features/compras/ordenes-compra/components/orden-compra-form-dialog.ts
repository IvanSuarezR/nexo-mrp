import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { hoyIso, mensajeError } from '@shared/utils/api';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { SelectModule } from 'primeng/select';
import { OpcionesCompra, OrdenCompra, PrecioProveedor } from '../models/orden-compra.models';
import { OrdenesCompraService } from '../services/ordenes-compra.service';

interface LineaForm {
  clave: number;
  articuloId: number | null;
  cantidad: number;
  precio: number | null;
}

/** HU-26: nueva orden de compra o corrección de un borrador o una orden rechazada. */
@Component({
  selector: 'app-orden-compra-form-dialog',
  standalone: true,
  imports: [DecimalPipe, FormsModule, DialogModule, InputNumberModule, SelectModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog [visible]="visible()" (visibleChange)="cerrar($event)" [modal]="true" [draggable]="false" [resizable]="false"
      [style]="{ width: '50rem', maxWidth: '95vw' }" [header]="orden() ? 'Corregir ' + orden()!.codigo : 'Nueva orden de compra'">
      <form class="space-y-3 pt-1" (ngSubmit)="guardar()" novalidate>
        @if (orden()?.motivo && orden()?.estado === 'RECHAZADA') {
          <p class="text-xs bg-red-50 border border-red-200 text-red-700 rounded-lg px-3 py-2">Motivo del rechazo: {{ orden()!.motivo }}</p>
        }
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label for="oc-proveedor" class="block text-xs font-semibold text-ink mb-1">Proveedor</label>
            <p-select inputId="oc-proveedor" [options]="opciones()?.proveedores ?? []" [ngModel]="proveedorId()"
              (ngModelChange)="cambiarProveedor($event)" name="proveedor" optionLabel="nombre" optionValue="id"
              [filter]="true" filterBy="nombre" placeholder="Elige un proveedor" class="w-full" appendTo="body" />
            @if (tocado() && !proveedorId()) { <p class="text-meta text-red-700 mt-1">Elige el proveedor.</p> }
          </div>
          <div>
            <label for="oc-entrega" class="block text-xs font-semibold text-ink mb-1">Fecha de entrega</label>
            <input id="oc-entrega" type="date" [(ngModel)]="entrega" name="entrega" [min]="hoy"
              class="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink" />
            @if (entrega() < hoy) { <p class="text-meta text-red-700 mt-1">La entrega no puede ser antes de hoy.</p> }
          </div>
        </div>

        <div>
          <div class="flex items-center justify-between mb-1.5">
            <h3 class="text-xs font-bold text-ink">Artículos</h3>
            <button type="button" (click)="agregar()" class="text-xs font-semibold text-brand hover:underline cursor-pointer">
              <i class="pi pi-plus text-meta"></i> Agregar artículo
            </button>
          </div>
          <div class="space-y-2">
            @for (l of lineas(); track l.clave; let i = $index) {
              <div class="grid grid-cols-12 gap-2 items-start rounded-lg border border-line p-2">
                <div class="col-span-12 sm:col-span-6">
                  <label [for]="'oc-art-' + l.clave" class="sr-only">Artículo</label>
                  <p-select [inputId]="'oc-art-' + l.clave" [options]="articulos()" [ngModel]="l.articuloId"
                    (ngModelChange)="cambiarArticulo(i, $event)" [name]="'art' + l.clave" optionLabel="etiqueta" optionValue="id"
                    [filter]="true" filterBy="etiqueta" placeholder="Artículo" class="w-full" appendTo="body" />
                </div>
                <div class="col-span-5 sm:col-span-2">
                  <label [for]="'oc-cant-' + l.clave" class="block text-meta text-muted">Cantidad</label>
                  <p-inputnumber [inputId]="'oc-cant-' + l.clave" [ngModel]="l.cantidad" (ngModelChange)="cambiar(i, 'cantidad', $event)"
                    [name]="'cant' + l.clave" [min]="0" [maxFractionDigits]="4" locale="es-BO" inputStyleClass="w-full" class="w-full" />
                </div>
                <div class="col-span-5 sm:col-span-3">
                  <label [for]="'oc-precio-' + l.clave" class="block text-meta text-muted">Precio ({{ opciones()?.moneda }})</label>
                  <p-inputnumber [inputId]="'oc-precio-' + l.clave" [ngModel]="l.precio" (ngModelChange)="cambiar(i, 'precio', $event)"
                    [name]="'precio' + l.clave" [min]="0" [minFractionDigits]="2" [maxFractionDigits]="4" locale="es-BO"
                    inputStyleClass="w-full" class="w-full" />
                </div>
                <div class="col-span-2 sm:col-span-1 flex justify-end pt-4">
                  <button type="button" (click)="quitar(i)" [attr.aria-label]="'Quitar línea ' + (i + 1)"
                    class="w-8 h-8 inline-flex items-center justify-center rounded-lg text-muted hover:text-red-600 hover:bg-red-50 cursor-pointer">
                    <i class="pi pi-trash text-xs"></i>
                  </button>
                </div>
              </div>
            } @empty {
              <p class="text-xs text-muted text-center py-4 border border-dashed border-line rounded-lg">Agrega al menos un artículo.</p>
            }
          </div>
          @if (tocado() && invalidas()) {
            <p class="text-meta text-red-700 mt-1">Cada línea necesita un artículo distinto y una cantidad mayor que cero.</p>
          }
          <p class="text-xs text-right text-ink mt-2">Total: <strong class="font-mono">{{ total() | number: '1.2-2' }} {{ opciones()?.moneda }}</strong></p>
        </div>

        <div>
          <label for="oc-obs" class="block text-xs font-semibold text-ink mb-1">Observaciones <span class="text-muted font-normal">(opcional)</span></label>
          <textarea id="oc-obs" rows="2" maxlength="500" [(ngModel)]="observaciones" name="observaciones"
            class="w-full px-3 py-2 bg-slate-50 border border-line rounded-lg text-xs text-ink"></textarea>
        </div>
        <div class="flex justify-end gap-2 pt-3 border-t border-line">
          <button type="button" (click)="cerrar(false)" class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg cursor-pointer">Cancelar</button>
          <button type="submit" [disabled]="guardando()"
            class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer disabled:opacity-60">
            {{ guardando() ? 'Guardando…' : orden() ? 'Guardar cambios' : 'Crear borrador' }}
          </button>
        </div>
      </form>
    </p-dialog>
  `,
})
export class OrdenCompraFormDialog {
  private readonly service = inject(OrdenesCompraService);
  private readonly mensajes = inject(MessageService);

  readonly visible = input(false);
  readonly opciones = input<OpcionesCompra | null>(null);
  readonly orden = input<OrdenCompra | null>(null);
  readonly visibleChange = output<boolean>();
  readonly guardada = output<OrdenCompra>();

  readonly hoy = hoyIso();
  readonly proveedorId = signal<number | null>(null);
  readonly entrega = signal(hoyIso(7));
  readonly observaciones = signal('');
  readonly lineas = signal<LineaForm[]>([]);
  readonly precios = signal<PrecioProveedor[]>([]);
  readonly tocado = signal(false);
  readonly guardando = signal(false);
  private siguienteClave = 1;

  readonly articulos = computed(() =>
    (this.opciones()?.articulos ?? []).map((a) => ({ id: a.id, etiqueta: `${a.codigo} · ${a.descripcion}` })),
  );
  readonly total = computed(() => this.lineas().reduce((s, l) => s + (l.cantidad || 0) * (l.precio || 0), 0));
  readonly invalidas = computed(() => {
    const ids = this.lineas().map((l) => l.articuloId);
    return this.lineas().some((l) => !l.articuloId || !(l.cantidad > 0)) || new Set(ids).size !== ids.length;
  });

  constructor() {
    effect(() => {
      if (!this.visible()) return;
      const o = this.orden();
      this.tocado.set(false);
      if (o) {
        this.proveedorId.set(o.proveedorId);
        this.entrega.set(o.fechaEntrega < this.hoy ? this.hoy : o.fechaEntrega);
        this.observaciones.set(o.observaciones ?? '');
        this.lineas.set(o.lineas.map((l) => ({ clave: this.siguienteClave++, articuloId: l.articuloId, cantidad: l.cantidad, precio: l.precioUnitario })));
        this.cargarPrecios(o.proveedorId);
      } else {
        this.proveedorId.set(null);
        this.entrega.set(hoyIso(7));
        this.observaciones.set('');
        this.lineas.set([{ clave: this.siguienteClave++, articuloId: null, cantidad: 0, precio: null }]);
      }
    });
  }

  cambiarProveedor(id: number | null): void {
    this.proveedorId.set(id);
    if (id) this.cargarPrecios(id, true);
  }

  private cargarPrecios(id: number, aplicar = false): void {
    this.service.precios(id).subscribe({
      next: (p) => {
        this.precios.set(p);
        if (aplicar) {
          this.lineas.update((ls) => ls.map((l) => ({ ...l, precio: this.precioDe(l.articuloId) ?? l.precio })));
        }
      },
      error: () => this.precios.set([]),
    });
  }

  private precioDe(articuloId: number | null): number | null {
    return this.precios().find((p) => p.articuloId === articuloId)?.precioUnitario ?? null;
  }

  agregar(): void {
    this.lineas.update((ls) => [...ls, { clave: this.siguienteClave++, articuloId: null, cantidad: 0, precio: null }]);
  }

  quitar(i: number): void {
    this.lineas.update((ls) => ls.filter((_, j) => j !== i));
  }

  cambiarArticulo(i: number, articuloId: number | null): void {
    this.lineas.update((ls) => ls.map((l, j) => (j === i ? { ...l, articuloId, precio: this.precioDe(articuloId) ?? l.precio } : l)));
  }

  cambiar(i: number, campo: 'cantidad' | 'precio', valor: number | null): void {
    this.lineas.update((ls) => ls.map((l, j) => (j === i ? { ...l, [campo]: campo === 'cantidad' ? (valor ?? 0) : valor } : l)));
  }

  guardar(): void {
    this.tocado.set(true);
    const proveedorId = this.proveedorId();
    if (!proveedorId || !this.lineas().length || this.invalidas() || this.entrega() < this.hoy) return;
    const datos = {
      proveedorId,
      fechaEntrega: this.entrega(),
      observaciones: this.observaciones().trim() || null,
      lineas: this.lineas().map((l) => ({ articuloId: l.articuloId!, cantidad: l.cantidad, precioUnitario: l.precio })),
    };
    const o = this.orden();
    this.guardando.set(true);
    (o ? this.service.actualizar(o.id, datos) : this.service.crear(datos)).subscribe({
      next: (guardada) => {
        this.guardando.set(false);
        this.mensajes.add({ severity: 'success', summary: o ? 'Orden corregida' : 'Borrador creado', detail: `${guardada.codigo} · ${guardada.proveedor}` });
        this.guardada.emit(guardada);
        this.visibleChange.emit(false);
      },
      error: (e) => {
        this.guardando.set(false);
        this.mensajes.add({ severity: 'error', summary: 'No se guardó', detail: mensajeError(e, 'Revisa los datos e inténtalo de nuevo.') });
      },
    });
  }

  cerrar(visible: boolean): void {
    this.visibleChange.emit(visible);
  }
}

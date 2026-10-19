import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import {
  FormArray,
  FormBuilder,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { ArticuloResponse } from '@shared/models/articulo.models';
import { LineaPedidoRequest, PedidoRequest, PedidoResponse } from '../models/pedido.models';
import { PedidosService } from '../services/pedidos.service';

/** Fecha de hoy (ISO `yyyy-MM-dd`) en la zona horaria local del navegador. */
function hoyIso(): string {
  const hoy = new Date();
  const mes = String(hoy.getMonth() + 1).padStart(2, '0');
  const dia = String(hoy.getDate()).padStart(2, '0');
  return `${hoy.getFullYear()}-${mes}-${dia}`;
}

@Component({
  selector: 'app-pedido-form-dialog',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    DialogModule,
    SelectModule,
    InputNumberModule,
    TooltipModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog
      [visible]="visible()"
      (visibleChange)="onVisibleChange($event)"
      [modal]="true"
      [dismissableMask]="false"
      [closeOnEscape]="true"
      [draggable]="false"
      [resizable]="false"
      [style]="{ width: '60rem', maxWidth: '96vw' }"
      [header]="esEdicion() ? 'Editar pedido de cliente' : 'Nuevo pedido de cliente'">

      <form [formGroup]="form" (ngSubmit)="guardar()" class="space-y-4 pt-1">

        <div class="grid grid-cols-1 sm:grid-cols-12 gap-3">
          <!-- Código (opcional al crear; inmutable al editar) -->
          <div class="sm:col-span-4">
            <label for="pedido-codigo" class="block text-xs font-semibold text-[#0F172A] mb-1">
              Código del pedido
            </label>
            <input
              type="text"
              id="pedido-codigo"
              formControlName="codigoPedido"
              maxlength="50"
              placeholder="Se genera automáticamente"
              class="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB] focus:bg-white transition-all disabled:opacity-60 disabled:cursor-not-allowed"
              [class.border-red-400]="isInvalid('codigoPedido')"
            />
            @if (esEdicion()) {
              <p class="text-[10px] text-[#64748B] mt-1">El código no se modifica al editar.</p>
            }
            @if (isInvalid('codigoPedido')) {
              <p class="text-[11px] text-red-500 mt-1">El código admite hasta 50 caracteres.</p>
            }
          </div>

          <!-- Cliente -->
          <div class="sm:col-span-5">
            <label for="pedido-cliente" class="block text-xs font-semibold text-[#0F172A] mb-1">
              Cliente <span class="text-red-500">*</span>
            </label>
            <input
              type="text"
              id="pedido-cliente"
              formControlName="cliente"
              maxlength="150"
              placeholder="Nombre o razón social del cliente"
              class="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs text-[#0F172A] placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB] focus:bg-white transition-all"
              [class.border-red-400]="isInvalid('cliente')"
            />
            @if (isInvalid('cliente')) {
              <p class="text-[11px] text-red-500 mt-1">El nombre del cliente es obligatorio (máx. 150).</p>
            }
          </div>

          <!-- Fecha comprometida -->
          <div class="sm:col-span-3">
            <label for="pedido-fecha" class="block text-xs font-semibold text-[#0F172A] mb-1">
              Fecha comprometida <span class="text-red-500">*</span>
            </label>
            <input
              type="date"
              id="pedido-fecha"
              formControlName="fechaComprometida"
              [min]="fechaMinima()"
              class="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB] focus:bg-white transition-all"
              [class.border-red-400]="isInvalid('fechaComprometida')"
            />
            @if (isInvalid('fechaComprometida')) {
              <p class="text-[11px] text-red-500 mt-1">La fecha comprometida es obligatoria.</p>
            }
          </div>
        </div>

        <!-- Líneas del pedido -->
        <div class="rounded-xl border border-[#E2E8F0] overflow-hidden">
          <div class="flex items-center justify-between px-3 py-2 bg-[#F8FAFC] border-b border-[#E2E8F0]">
            <div>
              <h3 class="text-xs font-bold text-[#0F172A]">Líneas del pedido</h3>
              <p class="text-[10px] text-[#64748B]">Solo se admiten productos terminados activos.</p>
            </div>
            <button
              type="button"
              (click)="agregarLinea()"
              class="inline-flex items-center gap-1 h-7 px-2.5 bg-white hover:bg-slate-50 border border-[#E2E8F0] text-[#2563EB] rounded-lg text-[11px] font-semibold transition cursor-pointer">
              <i class="pi pi-plus text-[10px]"></i>
              <span>Agregar línea</span>
            </button>
          </div>

          @if (lineasValidas.length > 0) {
            <div class="grid grid-cols-12 gap-3 px-3 pt-2.5 pb-1 text-[10px] font-semibold text-[#64748B] uppercase tracking-wide">
              <div class="col-span-7">Artículo (producto terminado)</div>
              <div class="col-span-3 text-right">Cantidad</div>
              <div class="col-span-2"></div>
            </div>
          }

          <div class="p-3 space-y-2" formArrayName="lineas">
            @for (linea of lineasValidas; track $index; let i = $index) {
              <div [formGroupName]="i" class="grid grid-cols-12 gap-3 items-start">
                <div class="col-span-7">
                  <p-select
                    [inputId]="'linea-art-' + i"
                    [options]="articuloOpciones()"
                    formControlName="idArticulo"
                    optionLabel="label"
                    optionValue="value"
                    placeholder="Seleccionar producto terminado"
                    [filter]="true"
                    filterBy="label"
                    [showClear]="false"
                    styleClass="w-full !h-9 text-xs flex items-center"
                    size="small"
                  />
                  @if (esLineaInvalida(i, 'idArticulo')) {
                    <p class="text-[11px] text-red-500 mt-1">Selecciona un artículo.</p>
                  }
                </div>

                <div class="col-span-3">
                  <p-inputnumber
                    [inputId]="'linea-cant-' + i"
                    formControlName="cantidad"
                    [min]="0"
                    [minFractionDigits]="0"
                    [maxFractionDigits]="4"
                    placeholder="0"
                    styleClass="w-full !h-9 text-xs"
                    inputStyleClass="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] text-right focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB]"
                  />
                  @if (esLineaInvalida(i, 'cantidad')) {
                    <p class="text-[11px] text-red-500 mt-1">Cantidad mayor a cero.</p>
                  }
                </div>

                <div class="col-span-2 flex items-center justify-end">
                  <button
                    type="button"
                    (click)="quitarLinea(i)"
                    [disabled]="lineasValidas.length === 1"
                    pTooltip="Quitar línea"
                    tooltipPosition="top"
                    aria-label="Quitar línea"
                    class="w-8 h-9 inline-flex items-center justify-center rounded-lg text-slate-400 hover:text-red-600 hover:bg-red-50 disabled:opacity-40 disabled:cursor-not-allowed transition cursor-pointer">
                    <i class="pi pi-trash text-xs"></i>
                  </button>
                </div>
              </div>
            } @empty {
              <p class="text-xs text-[#64748B] text-center py-4">
                Agrega al menos una línea al pedido.
              </p>
            }
          </div>
        </div>

        @if (generalError()) {
          <div class="p-2.5 bg-red-50 border border-red-200 text-red-700 rounded-lg text-xs flex items-center gap-2">
            <i class="pi pi-exclamation-triangle text-red-600 shrink-0"></i>
            <span>{{ generalError() }}</span>
          </div>
        }

        <div class="flex items-center justify-end gap-2 pt-3 border-t border-[#E2E8F0]">
          <button
            type="button"
            (click)="cerrar()"
            [disabled]="saving()"
            class="px-3.5 py-2 text-xs font-semibold text-[#64748B] hover:text-[#0F172A] hover:bg-slate-100 rounded-lg transition-colors cursor-pointer">
            Cancelar
          </button>
          <button
            type="submit"
            [disabled]="form.invalid || saving()"
            class="inline-flex items-center gap-1.5 px-4 py-2 bg-[#2563EB] hover:bg-[#1D4ED8] disabled:opacity-50 text-white rounded-lg text-xs font-semibold shadow-xs transition-all cursor-pointer">
            @if (saving()) {
              <i class="pi pi-spinner animate-spin text-xs"></i>
              <span>Guardando...</span>
            } @else {
              <span>Guardar</span>
            }
          </button>
        </div>

      </form>
    </p-dialog>
  `,
})
export class PedidoFormDialog {
  private readonly fb = inject(FormBuilder);
  private readonly pedidosService = inject(PedidosService);
  private readonly messageService = inject(MessageService);

  readonly visible = input<boolean>(false);
  readonly pedido = input<PedidoResponse | null>(null);

  readonly visibleChange = output<boolean>();
  readonly guardado = output<PedidoResponse>();

  readonly saving = signal<boolean>(false);
  readonly generalError = signal<string | null>(null);
  readonly catalogo = signal<ArticuloResponse[]>([]);

  readonly esEdicion = computed(() => Boolean(this.pedido()));

  readonly fechaMinima = computed(() => this.pedido()?.fechaEmision ?? hoyIso());

  readonly form: FormGroup = this.fb.group({
    codigoPedido: ['', [Validators.maxLength(50)]],
    cliente: ['', [Validators.required, Validators.maxLength(150)]],
    fechaComprometida: ['', [Validators.required]],
    lineas: this.fb.array<FormGroup>([]),
  });

  get lineas(): FormArray<FormGroup> {
    return this.form.get('lineas') as FormArray<FormGroup>;
  }

  /** Controles de línea vigentes (getter: el array cambia al agregar/quitar filas). */
  get lineasValidas(): FormGroup[] {
    return this.lineas.controls;
  }

  readonly articuloOpciones = computed(() => {
    const map = new Map<number, string>();
    for (const a of this.catalogo()) {
      map.set(a.id, `${a.codigo} – ${a.descripcion}`);
    }
    const pedido = this.pedido();
    if (pedido) {
      for (const l of pedido.lineas) {
        if (!map.has(l.idArticulo)) {
          map.set(l.idArticulo, `${l.codigoArticulo} – ${l.descripcionArticulo}`);
        }
      }
    }
    return [...map.entries()].map(([value, label]) => ({ value, label }));
  });

  constructor() {
    effect(() => {
      if (!this.visible()) return;

      this.generalError.set(null);
      this.saving.set(false);

      const pedido = this.pedido();
      this.lineas.clear();

      if (pedido) {
        this.form.reset({
          codigoPedido: pedido.codigoPedido,
          cliente: pedido.cliente,
          fechaComprometida: pedido.fechaComprometida,
        });
        this.form.controls['codigoPedido'].disable();
        for (const l of pedido.lineas) {
          this.lineas.push(this.crearLinea(l.idArticulo, l.cantidad));
        }
      } else {
        this.form.controls['codigoPedido'].enable();
        this.form.reset({
          codigoPedido: '',
          cliente: '',
          fechaComprometida: hoyIso(),
        });
        this.lineas.push(this.crearLinea());
      }

      this.cargarCatalogo();
    });
  }

  private crearLinea(idArticulo: number | null = null, cantidad: number | null = null): FormGroup {
    return this.fb.group({
      idArticulo: [idArticulo, [Validators.required]],
      cantidad: [cantidad, [Validators.required, Validators.min(0.0001)]],
    });
  }

  private cargarCatalogo(): void {
    this.pedidosService.getArticulos({ tipo: 'PRODUCTO_TERMINADO' }).subscribe({
      next: (data) => this.catalogo.set(data ?? []),
      error: () => this.catalogo.set([]),
    });
  }

  agregarLinea(): void {
    this.lineas.push(this.crearLinea());
  }

  quitarLinea(index: number): void {
    if (this.lineas.length <= 1) return;
    this.lineas.removeAt(index);
  }

  isInvalid(controlName: string): boolean {
    const c = this.form.get(controlName);
    return Boolean(c && c.invalid && (c.dirty || c.touched));
  }

  esLineaInvalida(index: number, controlName: string): boolean {
    const linea = this.lineas.at(index);
    const c = linea?.get(controlName);
    return Boolean(c && c.invalid && (c.dirty || c.touched));
  }

  onVisibleChange(v: boolean): void {
    this.visibleChange.emit(v);
  }

  cerrar(): void {
    this.visibleChange.emit(false);
  }

  guardar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue() as {
      codigoPedido: string;
      cliente: string;
      fechaComprometida: string;
      lineas: { idArticulo: number | null; cantidad: number | null }[];
    };

    const request: PedidoRequest = {
      codigoPedido: raw.codigoPedido?.trim() || null,
      cliente: raw.cliente.trim(),
      fechaComprometida: raw.fechaComprometida,
      lineas: raw.lineas.map<LineaPedidoRequest>((l) => ({
        idArticulo: l.idArticulo as number,
        cantidad: l.cantidad as number,
      })),
    };

    const actual = this.pedido();
    this.saving.set(true);
    this.generalError.set(null);

    const peticion = actual
      ? this.pedidosService.actualizarPedido(actual.id, request)
      : this.pedidosService.crearPedido(request);

    peticion.subscribe({
      next: (resp) => {
        this.saving.set(false);
        this.messageService.add({
          severity: 'success',
          summary: 'Éxito',
          detail: actual ? 'Pedido actualizado' : 'Pedido registrado',
        });
        this.guardado.emit(resp);
        this.cerrar();
      },
      error: (err) => this.handleError(err),
    });
  }

  private handleError(err: HttpErrorResponse): void {
    this.saving.set(false);

    if (err.status === 409) {
      const msg =
        err.error?.message ?? err.error?.detail ?? 'Conflicto al guardar el pedido.';
      this.generalError.set(msg);
      this.messageService.add({ severity: 'warn', summary: 'Conflicto', detail: msg });
      return;
    }

    if (err.status === 400 || err.status === 404) {
      const msg =
        err.error?.message ?? err.error?.detail ?? 'Datos del pedido inválidos.';
      this.generalError.set(msg);
      return;
    }

    if (err.status === 403) {
      this.messageService.add({
        severity: 'error',
        summary: 'Sin permisos',
        detail: 'No tienes permiso para realizar esta acción.',
      });
      return;
    }

    this.generalError.set('Error inesperado al guardar el pedido.');
  }
}

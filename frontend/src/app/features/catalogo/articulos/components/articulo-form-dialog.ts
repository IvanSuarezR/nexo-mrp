import { CommonModule } from '@angular/common';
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
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { SelectModule } from 'primeng/select';
import {
  ArticuloResponse,
  CreateArticuloRequest,
  OrigenArticulo,
  TipoArticulo,
  UpdateArticuloRequest,
} from '@shared/models/articulo.models';
import { UnidadMedidaResponse } from '@shared/models/unidad-medida.model';
import { ArticulosService } from '../services/articulos.service';
import {
  ORIGEN_ARTICULO_LABELS,
  TIPO_ARTICULO_LABELS,
  TIPO_ARTICULO_OPCIONES,
} from '../utils/articulo-labels';

@Component({
  selector: 'app-articulo-form-dialog',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    DialogModule,
    SelectModule,
    InputNumberModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog
      [visible]="visible()"
      (visibleChange)="onVisibleChange($event)"
      [modal]="true"
      [dismissableMask]="true"
      [closeOnEscape]="true"
      [draggable]="false"
      [resizable]="false"
      [style]="{ width: '38rem', maxWidth: '95vw' }"
      [header]="esEdicion() ? 'Editar artículo' : 'Nuevo artículo'">

      <form [formGroup]="form" (ngSubmit)="guardar()" class="space-y-4 pt-1">
        
        <!-- Fila 1: Código y Descripción -->
        <div class="grid grid-cols-1 sm:grid-cols-12 gap-3">
          
          <!-- Código -->
          <div class="sm:col-span-4">
            <label class="block text-xs font-semibold text-ink mb-1">
              Código <span class="text-red-500">*</span>
            </label>
            <input
              type="text"
              formControlName="codigo"
              (input)="onCodigoInput($event)"
              placeholder="Ej. PROD-001"
              maxlength="50"
              class="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono font-semibold text-ink placeholder-slate-400 uppercase focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-brand focus:bg-white transition-all disabled:opacity-60 disabled:bg-slate-100 disabled:cursor-not-allowed"
              [class.border-red-400]="isInvalid('codigo') || codigoConflictError()"
            />
            @if (isInvalid('codigo')) {
              <p class="text-[11px] text-red-500 mt-1">El código es obligatorio (máx. 50).</p>
            }
            @if (codigoConflictError()) {
              <p class="text-[11px] text-red-500 mt-1 font-medium">{{ codigoConflictError() }}</p>
            }
          </div>

          <!-- Descripción -->
          <div class="sm:col-span-8">
            <label class="block text-xs font-semibold text-ink mb-1">
              Descripción <span class="text-red-500">*</span>
            </label>
            <input
              type="text"
              formControlName="descripcion"
              placeholder="Descripción detallada del artículo"
              maxlength="255"
              class="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs text-ink placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-brand focus:bg-white transition-all"
              [class.border-red-400]="isInvalid('descripcion')"
            />
            @if (isInvalid('descripcion')) {
              <p class="text-[11px] text-red-500 mt-1">La descripción es obligatoria (máx. 255).</p>
            }
          </div>

        </div>

        <!-- Fila 2: Tipo y Origen -->
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          
          <!-- Tipo -->
          <div>
            <label class="block text-xs font-semibold text-ink mb-1">
              Tipo de artículo <span class="text-red-500">*</span>
            </label>
            <p-select
              [options]="tipoOpciones"
              formControlName="tipo"
              optionLabel="label"
              optionValue="value"
              placeholder="Seleccionar tipo"
              styleClass="w-full !h-9 text-xs flex items-center"
              size="small"
            />
            @if (isInvalid('tipo')) {
              <p class="text-[11px] text-red-500 mt-1">Selecciona un tipo válido.</p>
            }
          </div>

          <!-- Origen -->
          <div>
            <label class="block text-xs font-semibold text-ink mb-1">
              Origen <span class="text-red-500">*</span>
            </label>
            <p-select
              [options]="origenOpciones"
              formControlName="origen"
              optionLabel="label"
              optionValue="value"
              placeholder="Seleccionar origen"
              styleClass="w-full !h-9 text-xs flex items-center"
              size="small"
            />
            @if (isInvalid('origen')) {
              <p class="text-[11px] text-red-500 mt-1">Selecciona un origen válido.</p>
            }
          </div>

        </div>

        <!-- Fila 3: Unidad de Medida (con enlace rápida a + Nueva unidad) -->
        <div>
          <div class="flex items-center justify-between mb-1">
            <label class="block text-xs font-semibold text-ink">
              Unidad de medida <span class="text-red-500">*</span>
            </label>
            @if (canCrearUnidad()) {
              <button
                type="button"
                (click)="abrirNuevaUnidad.emit()"
                class="text-[11px] font-semibold text-brand hover:text-brand-strong hover:underline cursor-pointer">
                + Nueva unidad
              </button>
            }
          </div>
          <p-select
            [options]="unidadOpciones()"
            formControlName="idUnidad"
            optionLabel="label"
            optionValue="value"
            placeholder="Seleccionar unidad de medida"
            [filter]="true"
            filterBy="label"
            styleClass="w-full !h-9 text-xs flex items-center"
            size="small"
          />
          @if (isInvalid('idUnidad')) {
            <p class="text-[11px] text-red-500 mt-1">Selecciona una unidad de medida.</p>
          }
        </div>

        <!-- Fila 4: Lead time y Consumo anual -->
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          
          <!-- Lead Time -->
          <div>
            <label class="block text-xs font-semibold text-ink mb-1">
              Lead time <span class="text-red-500">*</span>
            </label>
            <p-inputnumber
              formControlName="leadTime"
              [min]="0"
              [max]="9999"
              suffix=" días"
              placeholder="0 días"
              styleClass="w-full !h-9 text-xs"
              inputStyleClass="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-brand focus:bg-white"
            />
            @if (isInvalid('leadTime')) {
              <p class="text-[11px] text-red-500 mt-1">El lead time debe ser un entero mayor o igual a 0.</p>
            }
          </div>

          <!-- Consumo Anual -->
          <div>
            <label class="block text-xs font-semibold text-ink mb-1">
              Consumo anual proyectado <span class="text-red-500">*</span>
            </label>
            <p-inputnumber
              formControlName="consumoAnual"
              [min]="0"
              [minFractionDigits]="2"
              [maxFractionDigits]="2"
              mode="decimal"
              placeholder="0.00"
              styleClass="w-full !h-9 text-xs"
              inputStyleClass="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink text-right focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-brand focus:bg-white"
            />
            @if (isInvalid('consumoAnual')) {
              <p class="text-[11px] text-red-500 mt-1">El consumo debe ser mayor o igual a 0.00.</p>
            }
          </div>

        </div>

        <!-- Control de Lotes y Vencimientos (HU-14) -->
        <div class="p-3 bg-indigo-50/70 rounded-xl border border-indigo-200 flex items-center justify-between">
          <div>
            <span class="block text-xs font-semibold text-indigo-950 flex items-center gap-1.5">
              <i class="pi pi-tags text-indigo-600"></i>
              Seguimiento por lotes y vencimientos (HU-14)
            </span>
            <span class="block text-[11px] text-indigo-800 mt-0.5">
              @if (form.controls.manejaLotes.value) {
                El artículo exige registrar lote, fechas y salida FEFO en cada movimiento.
              } @else {
                Existencias globales sin control individual de lote ni vencimiento.
              }
            </span>
          </div>

          <label class="inline-flex items-center cursor-pointer select-none">
            <input
              type="checkbox"
              formControlName="manejaLotes"
              class="sr-only peer"
            />
            <div
              class="w-10 h-6 bg-slate-200 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-slate-300 after:border after:rounded-full after:h-5 after:width-5 after:w-5 after:transition-all peer-checked:bg-indigo-600 relative">
            </div>
          </label>
        </div>

        <!-- En modo edición: Toggle Activo -->
        @if (esEdicion()) {
          <div class="p-3 bg-slate-50 rounded-xl border border-line flex items-center justify-between">
            <div>
              <span class="block text-xs font-semibold text-ink">Estado del artículo</span>
              <span class="block text-[11px] text-muted">
                @if (form.controls.activo.value) {
                  El artículo se encuentra activo y disponible para órdenes y BOMs.
                } @else {
                  El artículo está inactivo (no disponible para nuevas estructuras).
                }
              </span>
            </div>

            <label class="inline-flex items-center cursor-pointer select-none">
              <input
                type="checkbox"
                formControlName="activo"
                class="sr-only peer"
                [disabled]="!canDesactivar()"
              />
              <div
                class="w-10 h-6 bg-slate-200 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-slate-300 after:border after:rounded-full after:h-5 after:width-5 after:w-5 after:transition-all peer-checked:bg-[#16A34A] peer-disabled:opacity-40 peer-disabled:cursor-not-allowed relative">
              </div>
            </label>
          </div>
        }

        <!-- Error global backend si existe -->
        @if (generalError()) {
          <div class="p-2.5 bg-red-50 border border-red-200 text-red-700 rounded-lg text-xs flex items-center gap-2">
            <i class="pi pi-exclamation-triangle text-red-600"></i>
            <span>{{ generalError() }}</span>
          </div>
        }

        <!-- Botones de Acción -->
        <div class="flex items-center justify-end gap-2 pt-3 border-t border-line">
          <button
            type="button"
            (click)="cerrar()"
            class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg transition-colors cursor-pointer">
            Cancelar
          </button>
          <button
            type="submit"
            [disabled]="form.invalid || saving()"
            class="inline-flex items-center gap-1.5 px-4 py-2 bg-brand hover:bg-brand-strong disabled:opacity-50 text-white rounded-lg text-xs font-semibold shadow-xs transition-all cursor-pointer">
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
export class ArticuloFormDialog {
  private readonly articulosService = inject(ArticulosService);
  private readonly messageService = inject(MessageService);

  readonly visible = input<boolean>(false);
  readonly articulo = input<ArticuloResponse | null>(null);
  readonly unidades = input<UnidadMedidaResponse[]>([]);
  readonly canDesactivar = input<boolean>(false);
  readonly canCrearUnidad = input<boolean>(false);

  readonly visibleChange = output<boolean>();
  readonly guardado = output<{ articulo: ArticuloResponse; abrirPlanificacion?: boolean }>();
  readonly abrirNuevaUnidad = output<void>();

  readonly saving = signal<boolean>(false);
  readonly generalError = signal<string | null>(null);
  readonly codigoConflictError = signal<string | null>(null);

  readonly esEdicion = computed(() => Boolean(this.articulo()));

  readonly tipoOpciones = TIPO_ARTICULO_OPCIONES.map((t) => ({
    value: t,
    label: TIPO_ARTICULO_LABELS[t].label,
  }));

  readonly origenOpciones: { value: OrigenArticulo; label: string }[] = [
    { value: 'FABRICADO', label: 'Fabricado' },
    { value: 'COMPRADO', label: 'Comprado' },
  ];

  readonly unidadOpciones = computed(() =>
    this.unidades().map((u) => ({
      value: u.id,
      label: `${u.nombre} (${u.simbolo})`,
    }))
  );

  readonly form = new FormGroup({
    codigo: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(50)],
    }),
    descripcion: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(255)],
    }),
    tipo: new FormControl<TipoArticulo>('PRODUCTO_TERMINADO', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    origen: new FormControl<OrigenArticulo>('FABRICADO', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    idUnidad: new FormControl<number | null>(null, {
      validators: [Validators.required],
    }),
    leadTime: new FormControl<number>(0, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(0)],
    }),
    consumoAnual: new FormControl<number>(0, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(0)],
    }),
    activo: new FormControl<boolean>(true, { nonNullable: true }),
    manejaLotes: new FormControl<boolean>(false, { nonNullable: true }),
  });

  constructor() {
    effect(() => {
      const art = this.articulo();
      if (this.visible()) {
        this.generalError.set(null);
        this.codigoConflictError.set(null);
        this.saving.set(false);

        if (art) {
          // Modo Edición
          this.form.reset({
            codigo: art.codigo,
            descripcion: art.descripcion,
            tipo: art.tipo,
            origen: art.origen === 'FANTASMA' ? 'FABRICADO' : art.origen,
            idUnidad: art.idUnidad,
            leadTime: art.leadTime ?? 0,
            consumoAnual: art.consumoAnual ?? 0,
            activo: art.activo,
            manejaLotes: Boolean(art.manejaLotes),
          });
          this.form.controls.codigo.disable();
          if (!this.canDesactivar()) {
            this.form.controls.activo.disable();
          } else {
            this.form.controls.activo.enable();
          }
        } else {
          // Modo Creación
          this.form.reset({
            codigo: '',
            descripcion: '',
            tipo: 'PRODUCTO_TERMINADO',
            origen: 'FABRICADO',
            idUnidad: this.unidades().length > 0 ? this.unidades()[0].id : null,
            leadTime: 0,
            consumoAnual: 0,
            activo: true,
            manejaLotes: false,
          });
          this.form.controls.codigo.enable();
          this.form.controls.activo.enable();
        }
      }
    });
  }

  isInvalid(controlName: keyof typeof this.form.controls): boolean {
    const c = this.form.get(controlName);
    return Boolean(c && c.invalid && (c.dirty || c.touched));
  }

  onCodigoInput(event: Event): void {
    const inputEl = event.target as HTMLInputElement;
    const val = inputEl.value.toUpperCase();
    this.form.controls.codigo.setValue(val, { emitEvent: false });
    this.codigoConflictError.set(null);
  }

  seleccionarUnidad(unidadId: number): void {
    this.form.controls.idUnidad.setValue(unidadId);
    this.form.controls.idUnidad.markAsDirty();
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

    const raw = this.form.getRawValue();
    const art = this.articulo();
    this.saving.set(true);
    this.generalError.set(null);
    this.codigoConflictError.set(null);

    if (art) {
      // PUT /api/articulos/{id}
      const updateReq: UpdateArticuloRequest = {
        codigo: raw.codigo,
        descripcion: raw.descripcion.trim(),
        tipo: raw.tipo,
        origen: raw.origen,
        idUnidad: raw.idUnidad!,
        leadTime: Math.round(raw.leadTime),
        consumoAnual: Number(raw.consumoAnual),
        activo: raw.activo,
        manejaLotes: raw.manejaLotes,
      };

      this.articulosService.updateArticulo(art.id, updateReq).subscribe({
        next: (resp) => {
          this.saving.set(false);
          this.messageService.add({
            severity: 'success',
            summary: 'Éxito',
            detail: 'Artículo actualizado',
          });
          this.guardado.emit({ articulo: resp });
          this.cerrar();
        },
        error: (err) => this.handleError(err),
      });
    } else {
      // POST /api/articulos
      const createReq: CreateArticuloRequest = {
        codigo: raw.codigo.trim().toUpperCase(),
        descripcion: raw.descripcion.trim(),
        tipo: raw.tipo,
        origen: raw.origen,
        idUnidad: raw.idUnidad!,
        leadTime: Math.round(raw.leadTime),
        consumoAnual: Number(raw.consumoAnual),
        manejaLotes: raw.manejaLotes,
      };

      this.articulosService.createArticulo(createReq).subscribe({
        next: (resp) => {
          this.saving.set(false);
          this.messageService.add({
            severity: 'success',
            summary: 'Éxito',
            detail: 'Artículo creado',
          });
          this.guardado.emit({ articulo: resp, abrirPlanificacion: true });
          this.cerrar();
        },
        error: (err) => this.handleError(err),
      });
    }
  }

  private handleError(err: any): void {
    this.saving.set(false);
    if (err.status === 409) {
      const msg = err.error?.message ?? err.error?.detail ?? 'Ya existe un artículo con este código.';
      this.codigoConflictError.set(msg);
      this.messageService.add({
        severity: 'warn',
        summary: 'Código duplicado',
        detail: msg,
      });
      return;
    }

    if (err.status === 400) {
      const msg = err.error?.message ?? err.error?.detail ?? 'Datos de artículo inválidos.';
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

    this.generalError.set('Error inesperado al guardar el artículo.');
  }
}

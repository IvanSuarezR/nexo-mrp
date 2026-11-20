import { CommonModule, DecimalPipe } from '@angular/common';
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
  FormBuilder,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { SelectModule } from 'primeng/select';
import { SelectButtonModule } from 'primeng/selectbutton';
import { Almacen } from '@shared/models/almacen.model';
import { ArticuloResponse } from '@shared/models/articulo.models';
import {
  CreateMovimientoRequest,
  TipoMovimiento,
} from '@shared/models/movimiento.model';
import { UbicacionResponse } from '@shared/models/ubicacion.model';
import { SaldoInventario } from '@shared/models/saldos-inventario.model';
import { SaldosInventarioService } from '../services/saldos-inventario.service';
import { MovimientosService } from '../services/movimientos.service';
import { ConfirmarMovimientoData, ConfirmarMovimientoDialog } from './confirmar-movimiento-dialog';

@Component({
  selector: 'app-movimiento-form-dialog',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    DialogModule,
    SelectModule,
    SelectButtonModule,
    InputNumberModule,
    DecimalPipe,
    ConfirmarMovimientoDialog,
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
      styleClass="w-full max-w-lg mx-4 !rounded-2xl overflow-hidden shadow-2xl"
      header="Registrar movimiento de inventario"
    >
      <form [formGroup]="form" (ngSubmit)="solicitarEnvio()" class="space-y-4 pt-1">
        
        <!-- 1. TIPO DE MOVIMIENTO (SelectButton semántico) -->
        <div class="space-y-1.5">
          <label class="block text-xs font-semibold text-ink">
            Tipo de movimiento <span class="text-red-500">*</span>
          </label>
          <div class="grid grid-cols-2 sm:grid-cols-4 gap-1.5 p-1 bg-slate-100 rounded-xl">
            @for (opt of opcionesTipo; track opt.value) {
              <button
                type="button"
                (click)="setTipo(opt.value)"
                [class]="getTipoBtnClass(opt.value)"
                class="py-1.5 px-2 text-center text-xs font-semibold rounded-lg transition-all cursor-pointer"
              >
                {{ opt.label }}
              </button>
            }
          </div>
        </div>

        <!-- Alerta de falta de permisos para catálogos -->
        @if (!canConsultarArticulos() || !canConsultarAlmacenes()) {
          <div class="p-3 bg-amber-50 border border-amber-200 rounded-xl text-amber-900 text-xs flex gap-2 items-center">
            <i class="pi pi-lock text-amber-600"></i>
            <span>
              @if (!canConsultarArticulos() && !canConsultarAlmacenes()) {
                No tienes permisos para consultar el catálogo de artículos ni almacenes.
              } @else if (!canConsultarArticulos()) {
                No tienes permiso para consultar la lista de artículos (ARTICULOS_CONSULTAR).
              } @else {
                No tienes permiso para consultar almacenes (ALMACENES_CONSULTAR).
              }
            </span>
          </div>
        }

        <!-- 2. ARTÍCULO -->
        <div class="space-y-1">
          <label for="movimiento-form-dialog-idArticulo" class="block text-xs font-semibold text-ink">
            Artículo <span class="text-red-500">*</span>
          </label>
          <p-select inputId="movimiento-form-dialog-idArticulo"
            formControlName="idArticulo"
            [options]="articulos()"
            optionValue="id"
            [filter]="true"
            filterBy="codigo,descripcion"
            placeholder="Seleccionar artículo..."
            styleClass="w-full !h-9 text-xs flex items-center"
            size="small"
            (onChange)="onArticuloChange()"
          >
            <ng-template #selectedItem let-selected>
              @if (selected) {
                <div class="flex items-center gap-2 truncate">
                  <span class="font-mono font-semibold text-brand">{{ selected.codigo }}</span>
                  <span class="text-muted">—</span>
                  <span class="truncate text-slate-800">{{ selected.descripcion }}</span>
                </div>
              }
            </ng-template>
            <ng-template #item let-item>
              <div class="flex flex-col py-0.5">
                <div class="flex items-center gap-2">
                  <span class="font-mono font-semibold text-brand text-xs">{{ item.codigo }}</span>
                  <span class="text-xs text-slate-800 truncate">{{ item.descripcion }}</span>
                </div>
                <span class="text-meta text-muted">Unidad: {{ item.simboloUnidad || item.nombreUnidad || 'un' }}</span>
              </div>
            </ng-template>
          </p-select>
          @if (form.get('idArticulo')?.touched && form.get('idArticulo')?.invalid) {
            <p class="text-meta text-red-600">El artículo es requerido.</p>
          }
        </div>

        <!-- 3. ALMACÉN Y UBICACIÓN (En dos columnas) -->
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <!-- Almacén -->
          <div class="space-y-1">
            <label for="movimiento-form-dialog-idAlmacen" class="block text-xs font-semibold text-ink">
              Almacén <span class="text-red-500">*</span>
            </label>
            <p-select inputId="movimiento-form-dialog-idAlmacen"
              formControlName="idAlmacen"
              [options]="almacenes()"
              optionLabel="nombre"
              optionValue="id"
              [filter]="true"
              placeholder="Seleccionar almacén..."
              styleClass="w-full !h-9 text-xs flex items-center"
              size="small"
              (onChange)="onAlmacenChange()"
            />
            @if (form.get('idAlmacen')?.touched && form.get('idAlmacen')?.invalid) {
              <p class="text-meta text-red-600">El almacén es requerido.</p>
            }
          </div>

          <!-- Ubicación (dependiente del almacén) -->
          <div class="space-y-1">
            <label for="movimiento-form-dialog-idUbicacion" class="block text-xs font-semibold text-ink">
              Ubicación <span class="text-muted font-normal">(Opcional)</span>
            </label>
            <p-select inputId="movimiento-form-dialog-idUbicacion"
              formControlName="idUbicacion"
              [options]="ubicacionesOpciones()"
              optionLabel="label"
              optionValue="value"
              [placeholder]="placeholderUbicacion()"
              [disabled]="cargandoUbicaciones() || !form.get('idAlmacen')?.value"
              styleClass="w-full !h-9 text-xs flex items-center"
              size="small"
            />
          </div>
        </div>

        <!-- 4. PANEL INFORMATIVO DE DISPONIBILIDAD -->
        @if (form.get('idArticulo')?.value && form.get('idAlmacen')?.value) {
          <div class="p-3 bg-brand-soft border border-line rounded-xl flex items-center justify-between text-xs">
            <div class="flex items-center gap-2 text-ink">
              <i class="pi pi-box text-brand"></i>
              <span class="font-medium">Disponible actual en almacén:</span>
            </div>
            <div class="font-mono font-bold text-sm text-ink">
              @if (cargandoSaldo()) {
                <span class="text-muted text-xs">Consultando...</span>
              } @else {
                {{ disponibleActual() | number:'1.2-2' }} <span class="text-xs font-normal text-brand">{{ unidadArticulo() }}</span>
              }
            </div>
          </div>
        }

        <!-- 5. CANTIDAD -->
        <div class="space-y-1">
          <label for="movimiento-form-dialog-cantidad" class="block text-xs font-semibold text-ink">
            Cantidad <span class="text-red-500">*</span>
          </label>
          <p-inputnumber inputId="movimiento-form-dialog-cantidad"
            formControlName="cantidad"
            [min]="0.01"
            [minFractionDigits]="2"
            [maxFractionDigits]="2"
            mode="decimal"
            placeholder="0.00"
            styleClass="w-full !h-9 text-xs"
            [inputStyleClass]="'w-full !h-9 text-xs font-mono font-semibold'"
          />
          @if (errorStockInsuficiente()) {
            <p class="text-meta text-red-600 font-medium flex items-center gap-1">
              <i class="pi pi-exclamation-circle text-meta"></i>
              <span>{{ errorStockInsuficiente() }}</span>
            </p>
          } @else if (form.get('cantidad')?.touched && form.get('cantidad')?.invalid) {
            <p class="text-meta text-red-600">La cantidad debe ser mayor a 0.</p>
          }
        </div>

        <!-- 5b. LOTE (HU-14): solo para artículos que se controlan por lote -->
        @if (controlaLote()) {
          <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div class="space-y-1">
              <label for="movimiento-form-dialog-lote" class="block text-xs font-semibold text-ink">
                Lote @if (esEntrada()) { <span class="text-red-500">*</span> }
              </label>
              <input id="movimiento-form-dialog-lote" type="text" formControlName="lote" maxlength="60"
                [placeholder]="esEntrada() ? 'Ej. L-2026-11' : 'Vacío: sale el que vence primero'"
                class="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs text-ink uppercase placeholder:normal-case focus:outline-none focus:ring-2 focus:ring-brand/20 focus:border-brand focus:bg-white" />
              @if (loteFaltante()) {
                <p class="text-meta text-red-600">Este artículo se controla por lote: escribe el lote que entra.</p>
              }
            </div>
            @if (esEntrada()) {
              <div class="space-y-1">
                <label for="movimiento-form-dialog-vence" class="block text-xs font-semibold text-ink">Vence <span class="text-muted font-normal">(opcional)</span></label>
                <input id="movimiento-form-dialog-vence" type="date" formControlName="fechaVencimiento"
                  class="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink" />
              </div>
            }
          </div>
        }

        <!-- 6. MOTIVO -->
        <div class="space-y-1">
          <div class="flex items-center justify-between">
            <label for="movimiento-form-dialog-motivo" class="block text-xs font-semibold text-ink">
              Motivo <span class="text-red-500">*</span>
            </label>
            <span class="text-meta text-muted font-mono">
              {{ (form.get('motivo')?.value || '').length }}/255
            </span>
          </div>
          <textarea id="movimiento-form-dialog-motivo"
            formControlName="motivo"
            rows="2"
            maxlength="255"
            placeholder="Describe la razón del movimiento (ej. Recepción de OC #102, Ajuste por inventario físico, Consumo de taller...)"
            class="w-full p-2.5 bg-slate-50 border border-line rounded-lg text-xs text-ink placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-brand/20 focus:border-brand focus:bg-white transition-all resize-none"
          ></textarea>
          @if (form.get('motivo')?.touched && form.get('motivo')?.invalid) {
            <p class="text-meta text-red-600">El motivo es requerido (máx. 255 caracteres).</p>
          }
        </div>

        <!-- 7. AVISO DE AUDITORÍA -->
        <div class="flex items-center gap-2 p-2.5 bg-slate-50 border border-slate-200/80 rounded-xl text-slate-600 text-meta">
          <i class="pi pi-shield text-slate-500 text-xs shrink-0"></i>
          <span>El movimiento queda registrado a nombre de tu usuario.</span>
        </div>

        <!-- 8. ERROR GENERAL DEL SERVIDOR (ej. 409) -->
        @if (serverError()) {
          <div class="p-2.5 bg-red-50 border border-red-200 text-red-700 rounded-lg text-xs flex items-center gap-2">
            <i class="pi pi-exclamation-triangle text-red-600 shrink-0"></i>
            <span>{{ serverError() }}</span>
          </div>
        }

        <!-- 9. BOTONES DE ACCIÓN -->
        <div class="flex items-center justify-end gap-2 pt-3 border-t border-slate-100">
          <button
            type="button"
            (click)="cerrar()"
            [disabled]="guardando()"
            class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg transition-colors cursor-pointer"
          >
            Cancelar
          </button>
          <button
            type="submit"
            [disabled]="form.invalid || guardando() || !!errorStockInsuficiente()"
            class="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold text-brand-contrast bg-brand hover:bg-brand-strong disabled:opacity-50 disabled:cursor-not-allowed rounded-lg shadow-xs transition-all cursor-pointer"
          >
            @if (guardando()) {
              <i class="pi pi-spinner animate-spin text-xs"></i>
              <span>Registrando...</span>
            } @else {
              <span>Registrar</span>
            }
          </button>
        </div>
      </form>
    </p-dialog>

    <!-- Modal de confirmación de movimiento de riesgo (Salida / Ajuste negativo) -->
    <app-confirmar-movimiento-dialog
      [visible]="showConfirmDialog()"
      (visibleChange)="showConfirmDialog.set($event)"
      [data]="confirmDialogData()"
      (confirmar)="ejecutarGuardado()"
      (cancelar)="showConfirmDialog.set(false)"
    />
  `,
})
export class MovimientoFormDialog {
  private readonly fb = inject(FormBuilder);
  private readonly saldosService = inject(SaldosInventarioService);
  private readonly movimientosService = inject(MovimientosService);

  readonly visible = input<boolean>(false);
  readonly saldoInicial = input<SaldoInventario | null>(null);
  readonly articulos = input<ArticuloResponse[]>([]);
  readonly almacenes = input<Almacen[]>([]);
  readonly canConsultarArticulos = input<boolean>(true);
  readonly canConsultarAlmacenes = input<boolean>(true);

  readonly visibleChange = output<boolean>();
  readonly guardadoExitoso = output<{ movimientoId: number; articuloId: number; almacenId: number }>();

  readonly opcionesTipo: { label: string; value: TipoMovimiento }[] = [
    { label: 'Entrada', value: 'ENTRADA' },
    { label: 'Salida', value: 'SALIDA' },
    { label: 'Ajuste (+)', value: 'AJUSTE_POSITIVO' },
    { label: 'Ajuste (−)', value: 'AJUSTE_NEGATIVO' },
  ];

  readonly form: FormGroup = this.fb.group({
    tipo: ['ENTRADA', [Validators.required]],
    idArticulo: [null, [Validators.required]],
    idAlmacen: [null, [Validators.required]],
    idUbicacion: [null],
    cantidad: [null, [Validators.required, Validators.min(0.01)]],
    motivo: ['', [Validators.required, Validators.maxLength(255)]],
    lote: [''],
    fechaVencimiento: [''],
  });

  /** HU-14: el artículo elegido se controla por lote. */
  controlaLote(): boolean {
    const artId = this.form.get('idArticulo')?.value;
    return Boolean(this.articulos().find((a) => a.id === artId)?.controlaLote);
  }

  esEntrada(): boolean {
    const tipo = this.form.get('tipo')?.value;
    return tipo === 'ENTRADA' || tipo === 'AJUSTE_POSITIVO';
  }

  loteFaltante(): boolean {
    return this.controlaLote() && this.esEntrada() && !String(this.form.get('lote')?.value ?? '').trim()
      && Boolean(this.form.get('lote')?.touched || this.form.get('cantidad')?.touched);
  }

  readonly ubicaciones = signal<UbicacionResponse[]>([]);
  readonly cargandoUbicaciones = signal<boolean>(false);
  readonly disponibleActual = signal<number>(0);
  readonly cargandoSaldo = signal<boolean>(false);
  readonly guardando = signal<boolean>(false);
  readonly serverError = signal<string | null>(null);

  // Confirm dialog state
  readonly showConfirmDialog = signal<boolean>(false);
  readonly confirmDialogData = signal<ConfirmarMovimientoData | null>(null);

  readonly ubicacionesOpciones = computed(() => {
    const list = this.ubicaciones();
    if (list.length === 0) {
      return [{ label: 'Sin ubicaciones en este almacén', value: null }];
    }
    return [
      { label: 'Ninguna ubicación (general)', value: null },
      ...list.map((u) => ({ label: u.nombre, value: u.id })),
    ];
  });

  readonly placeholderUbicacion = computed(() => {
    if (!this.form.get('idAlmacen')?.value) {
      return 'Selecciona un almacén primero';
    }
    if (this.cargandoUbicaciones()) {
      return 'Cargando ubicaciones...';
    }
    if (this.ubicaciones().length === 0) {
      return 'Sin ubicaciones';
    }
    return 'Seleccionar ubicación...';
  });

  readonly unidadArticulo = computed(() => {
    const artId = this.form.get('idArticulo')?.value;
    if (!artId) return 'un';
    const found = this.articulos().find((a) => a.id === artId);
    return found?.simboloUnidad || found?.nombreUnidad || 'un';
  });

  readonly errorStockInsuficiente = computed(() => {
    const tipo: TipoMovimiento = this.form.get('tipo')?.value;
    if (tipo !== 'SALIDA' && tipo !== 'AJUSTE_NEGATIVO') {
      return null;
    }
    const cant = Number(this.form.get('cantidad')?.value) || 0;
    const disp = this.disponibleActual();
    if (cant > 0 && cant > disp) {
      return `La cantidad (${cant.toFixed(2)}) supera las existencias disponibles (${disp.toFixed(2)} ${this.unidadArticulo()}).`;
    }
    return null;
  });

  constructor() {
    effect(() => {
      const isVis = this.visible();
      const inicial = this.saldoInicial();

      if (isVis) {
        this.serverError.set(null);
        if (inicial) {
          this.form.reset({
            tipo: 'ENTRADA',
            idArticulo: inicial.idArticulo,
            idAlmacen: inicial.idAlmacen,
            idUbicacion: inicial.idUbicacion ?? null,
            cantidad: null,
            motivo: '',
          });
          this.cargarUbicaciones(inicial.idAlmacen);
          this.consultarSaldo(inicial.idArticulo, inicial.idAlmacen);
        } else {
          this.form.reset({
            tipo: 'ENTRADA',
            idArticulo: null,
            idAlmacen: null,
            idUbicacion: null,
            cantidad: null,
            motivo: '',
          });
          this.ubicaciones.set([]);
          this.disponibleActual.set(0);
        }
      }
    });
  }

  setTipo(tipo: TipoMovimiento): void {
    this.form.patchValue({ tipo });
  }

  getTipoBtnClass(tipo: TipoMovimiento): string {
    const current = this.form.get('tipo')?.value;
    const isSelected = current === tipo;

    if (!isSelected) {
      return 'text-slate-600 hover:text-slate-900 hover:bg-slate-200/60 bg-transparent';
    }

    switch (tipo) {
      case 'ENTRADA':
        return 'bg-emerald-600 text-white shadow-xs font-bold';
      case 'SALIDA':
        return 'bg-red-600 text-white shadow-xs font-bold';
      case 'AJUSTE_POSITIVO':
        return 'bg-blue-600 text-white shadow-xs font-bold';
      case 'AJUSTE_NEGATIVO':
        return 'bg-amber-600 text-white shadow-xs font-bold';
      default:
        return 'bg-slate-900 text-white';
    }
  }

  onArticuloChange(): void {
    const artId = this.form.get('idArticulo')?.value;
    const almId = this.form.get('idAlmacen')?.value;
    if (artId && almId) {
      this.consultarSaldo(artId, almId);
    }
  }

  onAlmacenChange(): void {
    const almId = this.form.get('idAlmacen')?.value;
    this.form.patchValue({ idUbicacion: null });
    if (almId) {
      this.cargarUbicaciones(almId);
      const artId = this.form.get('idArticulo')?.value;
      if (artId) {
        this.consultarSaldo(artId, almId);
      }
    } else {
      this.ubicaciones.set([]);
    }
  }

  private cargarUbicaciones(almacenId: number): void {
    this.cargandoUbicaciones.set(true);
    this.saldosService.getUbicaciones(almacenId).subscribe({
      next: (list) => {
        this.ubicaciones.set(list);
        this.cargandoUbicaciones.set(false);
      },
      error: () => {
        this.ubicaciones.set([]);
        this.cargandoUbicaciones.set(false);
      },
    });
  }

  private consultarSaldo(articuloId: number, almacenId: number): void {
    this.cargandoSaldo.set(true);
    this.saldosService.getSaldos(articuloId, almacenId).subscribe({
      next: (saldos) => {
        const item = saldos.find((s) => s.idArticulo === articuloId && s.idAlmacen === almacenId) || saldos[0];
        this.disponibleActual.set(item ? Number(item.cantidadDisponible) || 0 : 0);
        this.cargandoSaldo.set(false);
      },
      error: () => {
        this.disponibleActual.set(0);
        this.cargandoSaldo.set(false);
      },
    });
  }

  solicitarEnvio(): void {
    const sinLote = this.controlaLote() && this.esEntrada() && !String(this.form.get('lote')?.value ?? '').trim();
    if (this.form.invalid || this.errorStockInsuficiente() || sinLote) {
      this.form.markAllAsTouched();
      return;
    }

    const val = this.form.value;
    const tipo: TipoMovimiento = val.tipo;
    const cantidad = Number(val.cantidad);

    // Modal 3: Confirmación de riesgo para SALIDA o AJUSTE_NEGATIVO
    if ((tipo === 'SALIDA' || tipo === 'AJUSTE_NEGATIVO') && cantidad > 0) {
      const art = this.articulos().find((a) => a.id === val.idArticulo);
      const alm = this.almacenes().find((a) => a.id === val.idAlmacen);
      const disp = this.disponibleActual();

      this.confirmDialogData.set({
        tipo,
        cantidad,
        unidad: this.unidadArticulo(),
        codigoArticulo: art?.codigo || `#${val.idArticulo}`,
        nombreAlmacen: alm?.nombre || `#${val.idAlmacen}`,
        saldoActual: disp,
        saldoResultante: disp - cantidad,
      });
      this.showConfirmDialog.set(true);
      return;
    }

    this.ejecutarGuardado();
  }

  ejecutarGuardado(): void {
    this.showConfirmDialog.set(false);
    this.guardando.set(true);
    this.serverError.set(null);

    const formVal = this.form.value;
    const request: CreateMovimientoRequest = {
      idArticulo: Number(formVal.idArticulo),
      idAlmacen: Number(formVal.idAlmacen),
      idUbicacion: formVal.idUbicacion ? Number(formVal.idUbicacion) : null,
      tipo: formVal.tipo,
      cantidad: Math.abs(Number(formVal.cantidad)),
      motivo: formVal.motivo.trim(),
      lote: this.controlaLote() ? String(formVal.lote ?? '').trim() || null : null,
      fechaVencimiento: this.controlaLote() && this.esEntrada() ? formVal.fechaVencimiento || null : null,
    };

    this.movimientosService.registrarMovimiento(request).subscribe({
      next: (mov) => {
        this.guardando.set(false);
        this.guardadoExitoso.emit({
          movimientoId: mov.id,
          articuloId: request.idArticulo,
          almacenId: request.idAlmacen,
        });
        this.cerrar();
      },
      error: (err) => {
        this.guardando.set(false);
        console.error('Error al registrar movimiento:', err);
        const msg = err.error?.message || err.error?.error || 'No se pudo registrar el movimiento. Revisa los datos ingresados.';
        this.serverError.set(msg);
      },
    });
  }

  cerrar(): void {
    this.visibleChange.emit(false);
    this.form.reset({ tipo: 'ENTRADA' });
    this.serverError.set(null);
  }

  onVisibleChange(val: boolean): void {
    if (!val) {
      this.cerrar();
    } else {
      this.visibleChange.emit(true);
    }
  }
}

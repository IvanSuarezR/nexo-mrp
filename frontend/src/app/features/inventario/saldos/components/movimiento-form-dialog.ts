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
  untracked,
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
import { LoteResponse, StockLoteResponse } from '@shared/models/lote.model';
import {
  CreateMovimientoRequest,
  TipoMovimiento,
} from '@shared/models/movimiento.model';
import { UbicacionResponse } from '@shared/models/ubicacion.model';
import { SaldoInventario } from '@shared/models/saldos-inventario.model';
import { SaldosInventarioService } from '../services/saldos-inventario.service';
import { MovimientosService } from '../services/movimientos.service';
import { LoteService } from '../services/lote.service';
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
        
        <!-- 1. TIPO DE MOVIMIENTO (Selector semántico por pestañas) -->
        <div class="space-y-1.5">
          <span class="block text-xs font-semibold text-ink">
            Tipo de movimiento <span class="text-red-500">*</span>
          </span>
          <div class="grid grid-cols-2 sm:grid-cols-4 gap-1.5 p-1 bg-slate-100 rounded-xl">
            @for (opt of opcionesTipo; track opt.value) {
              <button
                type="button"
                (click)="setTipo(opt.value)"
                [class]="getTipoBtnClass(opt.value)"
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
          <label for="articulo-select" class="block text-xs font-semibold text-ink">
            Artículo <span class="text-red-500">*</span>
          </label>
          <p-select
            inputId="articulo-select"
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
                  <span class="font-mono font-semibold text-blue-600">{{ selected.codigo }}</span>
                  <span class="text-slate-400">—</span>
                  <span class="truncate text-slate-800">{{ selected.descripcion }}</span>
                  @if (selected.manejaLotes) {
                    <span class="px-1.5 py-0.5 rounded text-[10px] font-semibold bg-indigo-50 text-indigo-700 border border-indigo-200 ml-1">
                      Lotes
                    </span>
                  }
                </div>
              }
            </ng-template>
            <ng-template #item let-item>
              <div class="flex flex-col py-0.5">
                <div class="flex items-center gap-2">
                  <span class="font-mono font-semibold text-blue-600 text-xs">{{ item.codigo }}</span>
                  <span class="text-xs text-slate-800 truncate">{{ item.descripcion }}</span>
                  @if (item.manejaLotes) {
                    <span class="px-1.5 py-0.2 rounded text-[9px] font-semibold bg-indigo-50 text-indigo-700 border border-indigo-200">
                      Lotes
                    </span>
                  }
                </div>
                <span class="text-[10px] text-slate-400">Unidad: {{ item.simboloUnidad || item.nombreUnidad || 'un' }}</span>
              </div>
            </ng-template>
          </p-select>
          @if (form.get('idArticulo')?.touched && form.get('idArticulo')?.invalid) {
            <p class="text-[11px] text-red-600">El artículo es requerido.</p>
          }
        </div>

        <!-- 3. ALMACÉN Y UBICACIÓN (En dos columnas) -->
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <!-- Almacén -->
          <div class="space-y-1">
            <label for="almacen-select" class="block text-xs font-semibold text-ink">
              Almacén <span class="text-red-500">*</span>
            </label>
            <p-select
              inputId="almacen-select"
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
              <p class="text-[11px] text-red-600">El almacén es requerido.</p>
            }
          </div>

          <!-- Ubicación (dependiente del almacén) -->
          <div class="space-y-1">
            <label for="ubicacion-select" class="block text-xs font-semibold text-ink">
              Ubicación <span class="text-slate-400 font-normal">(Opcional)</span>
            </label>
            <p-select
              inputId="ubicacion-select"
              formControlName="idUbicacion"
              [options]="ubicacionesOpciones()"
              optionLabel="label"
              optionValue="value"
              [placeholder]="placeholderUbicacion()"
              [disabled]="cargandoUbicaciones() || !selectedAlmacenId()"
              styleClass="w-full !h-9 text-xs flex items-center"
              size="small"
            />
          </div>
        </div>

        <!-- 3.1. SECCIÓN DE TRAZABILIDAD POR LOTES (HU-14) -->
        @if (articuloManejaLotes()) {
          <div class="p-3.5 bg-indigo-50/70 border border-indigo-200/90 rounded-xl space-y-2.5 text-xs">
            <div class="flex items-center justify-between">
              <div class="flex items-center gap-1.5 text-indigo-950 font-semibold">
                <i class="pi pi-tags text-indigo-600"></i>
                <span>Trazabilidad por Lotes (HU-14)</span>
              </div>
              @if (selectedTipo() === 'SALIDA') {
                <label class="flex items-center gap-1.5 text-[11px] text-indigo-900 cursor-pointer select-none">
                  <input
                    type="checkbox"
                    formControlName="usarFefo"
                    (change)="onUsarFefoToggle()"
                    class="rounded border-indigo-300 text-indigo-600 focus:ring-indigo-500"
                  />
                  <span class="font-medium">Despacho automático FEFO</span>
                </label>
              }
            </div>

            <!-- Caso 1: SALIDA con FEFO automático (distribución multilote) -->
            @if (selectedTipo() === 'SALIDA' && usarFefo()) {
              <div class="p-2.5 bg-white/95 rounded-lg border border-indigo-100 space-y-1">
                <div class="flex items-center gap-1.5 text-indigo-900 font-medium">
                  <i class="pi pi-bolt text-indigo-600 text-xs"></i>
                  <span>Despacho automatizado FEFO (First-Expired, First-Out)</span>
                </div>
                <p class="text-[11px] text-indigo-700 leading-relaxed">
                  El sistema asignará automáticamente las existencias de los lotes aptos según su fecha de vencimiento más próxima (FEFO), distribuyendo la cantidad solicitada entre varios lotes de forma atómica si es necesario.
                </p>
              </div>
            } @else {
              <!-- Caso 2: ENTRADA, AJUSTE_POSITIVO, AJUSTE_NEGATIVO o SALIDA Manual (Selección de lote existente requerida) -->
              <div class="space-y-1">
                <div class="flex items-center justify-between">
                  <label for="lote-select" class="block text-[11px] font-semibold text-indigo-950">
                    @if (selectedTipo() === 'ENTRADA' || selectedTipo() === 'AJUSTE_POSITIVO') {
                      Lote de recepción <span class="text-red-500">*</span>
                    } @else {
                      Lote de origen <span class="text-red-500">*</span>
                    }
                  </label>
                  @if (cargandoLotes()) {
                    <span class="text-[10px] text-indigo-500 flex items-center gap-1">
                      <i class="pi pi-spinner animate-spin text-[10px]"></i> Cargando lotes...
                    </span>
                  }
                </div>

                @if (opcionesLotes().length > 0) {
                  <p-select
                    inputId="lote-select"
                    formControlName="idLote"
                    [options]="opcionesLotes()"
                    optionLabel="label"
                    optionValue="value"
                    [filter]="true"
                    filterBy="label"
                    placeholder="Seleccionar lote existente..."
                    styleClass="w-full !h-9 text-xs flex items-center"
                    size="small"
                    (onChange)="onLoteChange($event.value)"
                  />
                } @else if (!cargandoLotes()) {
                  <div class="p-2.5 bg-amber-50 border border-amber-200 rounded-lg text-amber-900 text-[11px] flex items-start gap-2">
                    <i class="pi pi-exclamation-triangle text-amber-600 mt-0.5 shrink-0"></i>
                    <div>
                      <p class="font-semibold">No hay lotes registrados para este artículo.</p>
                      <p class="text-amber-700 mt-0.5">
                        @if (selectedTipo() === 'ENTRADA' || selectedTipo() === 'AJUSTE_POSITIVO') {
                          Cree primero un lote desde la opción "Trazabilidad por Lotes" en la tabla de saldos para poder recepcionar unidades.
                        } @else {
                          No existen existencias por lote en este almacén para el movimiento seleccionado.
                        }
                      </p>
                    </div>
                  </div>
                }

                @if (form.get('idLote')?.touched && form.get('idLote')?.invalid && !(selectedTipo() === 'SALIDA' && usarFefo())) {
                  <p class="text-[11px] text-red-600 font-medium">Debe seleccionar un lote existente para este artículo.</p>
                }
              </div>
            }

            <!-- Subtipo de movimiento para AJUSTE_NEGATIVO -->
            @if (selectedTipo() === 'AJUSTE_NEGATIVO') {
              <div class="space-y-1 pt-1 border-t border-indigo-100">
                <label for="subtipo-select" class="block text-[11px] font-semibold text-indigo-950">
                  Causa de baja / ajuste <span class="text-red-500">*</span>
                </label>
                <p-select
                  inputId="subtipo-select"
                  formControlName="subtipo"
                  [options]="opcionesSubtipo"
                  optionLabel="label"
                  optionValue="value"
                  styleClass="w-full !h-9 text-xs flex items-center"
                  size="small"
                />
              </div>
            }
          </div>
        }

        <!-- 4. PANEL INFORMATIVO DE DISPONIBILIDAD -->
        @if (selectedArticuloId() && selectedAlmacenId()) {
          <div class="p-3 bg-blue-50/70 border border-blue-200/80 rounded-xl flex items-center justify-between text-xs">
            <div class="flex items-center gap-2 text-blue-900">
              <i class="pi pi-box text-blue-600"></i>
              <span class="font-medium">Disponible actual en almacén:</span>
            </div>
            <div class="font-mono font-bold text-sm text-blue-950">
              @if (cargandoSaldo()) {
                <span class="text-slate-400 text-xs">Consultando...</span>
              } @else {
                {{ disponibleActual() | number:'1.2-2' }} <span class="text-xs font-normal text-blue-700">{{ unidadArticulo() }}</span>
              }
            </div>
          </div>
        }

        <!-- 5. CANTIDAD -->
        <div class="space-y-1">
          <label for="cantidad-input" class="block text-xs font-semibold text-ink">
            Cantidad <span class="text-red-500">*</span>
          </label>
          <p-inputnumber
            inputId="cantidad-input"
            formControlName="cantidad"
            [min]="0.01"
            [minFractionDigits]="2"
            [maxFractionDigits]="2"
            mode="decimal"
            placeholder="0.00"
            styleClass="w-full !h-9 text-xs"
            [inputStyleClass]="'w-full !h-9 text-xs font-mono font-semibold'"
            (onInput)="onCantidadInput($event.value)"
          />
          @if (errorStockInsuficiente()) {
            <p class="text-[11px] text-red-600 font-medium flex items-center gap-1">
              <i class="pi pi-exclamation-circle text-[11px]"></i>
              <span>{{ errorStockInsuficiente() }}</span>
            </p>
          } @else if (form.get('cantidad')?.touched && form.get('cantidad')?.invalid) {
            <p class="text-[11px] text-red-600">La cantidad debe ser mayor a 0.</p>
          }
        </div>

        <!-- 6. MOTIVO -->
        <div class="space-y-1">
          <div class="flex items-center justify-between">
            <label for="motivo-textarea" class="block text-xs font-semibold text-ink">
              Motivo <span class="text-red-500">*</span>
            </label>
            <span class="text-[10px] text-slate-400 font-mono">
              {{ (form.get('motivo')?.value || '').length }}/255
            </span>
          </div>
          <textarea
            id="motivo-textarea"
            formControlName="motivo"
            rows="2"
            maxlength="255"
            placeholder="Describe la razón del movimiento (ej. Recepción de OC #102, Ajuste por inventario físico, Consumo de taller...)"
            class="w-full p-2.5 bg-slate-50 border border-line rounded-lg text-xs text-ink placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-brand focus:bg-white transition-all resize-none"
          ></textarea>
          @if (form.get('motivo')?.touched && form.get('motivo')?.invalid) {
            <p class="text-[11px] text-red-600">El motivo es requerido (máx. 255 caracteres).</p>
          }
        </div>

        <!-- 7. AVISO DE AUDITORÍA -->
        <div class="flex items-center gap-2 p-2.5 bg-slate-50 border border-slate-200/80 rounded-xl text-slate-600 text-[11px]">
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
            class="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold text-white bg-brand hover:bg-brand-strong disabled:opacity-50 disabled:cursor-not-allowed rounded-lg shadow-xs transition-all cursor-pointer"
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
  private readonly loteService = inject(LoteService);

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

  readonly opcionesSubtipo = [
    { label: 'Ordinario (Operación normal)', value: 'ORDINARIO' },
    { label: 'Baja por Vencimiento (Lote vencido)', value: 'BAJA_VENCIMIENTO' },
    { label: 'Baja por Cuarentena / Merma', value: 'BAJA_CUARENTENA' },
  ];

  readonly form: FormGroup = this.fb.group({
    tipo: ['ENTRADA', [Validators.required]],
    idArticulo: [null, [Validators.required]],
    idAlmacen: [null, [Validators.required]],
    idUbicacion: [null],
    cantidad: [null, [Validators.required, Validators.min(0.01)]],
    motivo: ['', [Validators.required, Validators.maxLength(255)]],
    idLote: [null],
    subtipo: ['ORDINARIO'],
    usarFefo: [false],
  });

  // Señales reactivas explícitas para sincronización con signals/computed de Angular
  readonly selectedArticuloId = signal<number | null>(null);
  readonly selectedAlmacenId = signal<number | null>(null);
  readonly selectedTipo = signal<TipoMovimiento>('ENTRADA');
  readonly usarFefo = signal<boolean>(false);
  readonly cantidadIngresada = signal<number>(0);

  readonly ubicaciones = signal<UbicacionResponse[]>([]);
  readonly cargandoUbicaciones = signal<boolean>(false);
  readonly disponibleActual = signal<number>(0);
  readonly cargandoSaldo = signal<boolean>(false);
  readonly guardando = signal<boolean>(false);
  readonly serverError = signal<string | null>(null);

  readonly lotes = signal<LoteResponse[]>([]);
  readonly stockLotes = signal<StockLoteResponse[]>([]);
  readonly cargandoLotes = signal<boolean>(false);

  // Confirm dialog state
  readonly showConfirmDialog = signal<boolean>(false);
  readonly confirmDialogData = signal<ConfirmarMovimientoData | null>(null);

  // Variables privadas para detectar cambios reales de apertura de modal
  private lastVisible = false;
  private lastSaldoInicial: SaldoInventario | null = null;

  readonly selectedArticulo = computed(() => {
    const id = this.selectedArticuloId();
    if (!id) return null;
    return this.articulos().find((a) => a.id === id) ?? null;
  });

  readonly articuloManejaLotes = computed(() => {
    const art = this.selectedArticulo();
    if (art && art.manejaLotes !== undefined) {
      return !!art.manejaLotes;
    }
    const ini = this.saldoInicial();
    if (ini && ini.idArticulo === this.selectedArticuloId() && ini.manejaLotes !== undefined) {
      return !!ini.manejaLotes;
    }
    return false;
  });

  readonly opcionesLotes = computed(() => {
    const tipo = this.selectedTipo();
    if (tipo === 'ENTRADA' || tipo === 'AJUSTE_POSITIVO') {
      return this.lotes().map((l) => ({
        label: `${l.numeroLote} (${l.estado}${l.fechaVencimiento ? ' — Vence: ' + l.fechaVencimiento : ''})`,
        value: l.id,
      }));
    }
    return this.stockLotes().map((sl) => ({
      label: `${sl.numeroLote} — Disponible: ${sl.cantidadDisponible} (${sl.estadoLote}${sl.fechaVencimiento ? ' — Vence: ' + sl.fechaVencimiento : ''})`,
      value: sl.idLote,
    }));
  });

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
    if (!this.selectedAlmacenId()) {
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
    const art = this.selectedArticulo();
    return art?.simboloUnidad || art?.nombreUnidad || 'un';
  });

  readonly errorStockInsuficiente = computed(() => {
    const tipo: TipoMovimiento = this.selectedTipo();
    if (tipo !== 'SALIDA' && tipo !== 'AJUSTE_NEGATIVO') {
      return null;
    }
    const cant = this.cantidadIngresada();
    const disp = this.disponibleActual();
    if (cant > 0 && cant > disp) {
      return `La cantidad (${cant.toFixed(2)}) supera las existencias disponibles (${disp.toFixed(2)} ${this.unidadArticulo()}).`;
    }
    return null;
  });

  constructor() {
    // Sincronización del diálogo al abrirse o cambiar saldoInicial
    // IMPORTANTE: el cuerpo de inicialización se ejecuta bajo untracked(...)
    // para evitar que señales internas (como selectedTipo) queden registradas como dependencias del effect.
    effect(() => {
      const isVis = this.visible();
      const inicial = this.saldoInicial();

      if (isVis && (!this.lastVisible || inicial !== this.lastSaldoInicial)) {
        this.lastVisible = true;
        this.lastSaldoInicial = inicial;
        untracked(() => {
          this.inicializarFormulario(inicial);
        });
      } else if (!isVis && this.lastVisible) {
        this.lastVisible = false;
        this.lastSaldoInicial = null;
      }
    });

    // Carga reactiva de lotes ante cambios de artículo o almacén
    effect(() => {
      const isVis = this.visible();
      const artId = this.selectedArticuloId();
      const almId = this.selectedAlmacenId();
      const maneja = this.articuloManejaLotes();

      if (isVis && artId && maneja) {
        untracked(() => {
          this.cargarLotes(artId, almId ?? undefined);
        });
      } else if (!maneja) {
        untracked(() => {
          this.lotes.set([]);
          this.stockLotes.set([]);
        });
      }
    });
  }

  private inicializarFormulario(inicial: SaldoInventario | null): void {
    this.serverError.set(null);
    if (inicial) {
      this.selectedArticuloId.set(inicial.idArticulo);
      this.selectedAlmacenId.set(inicial.idAlmacen);
      this.selectedTipo.set('ENTRADA');
      this.usarFefo.set(false);
      this.cantidadIngresada.set(0);

      this.form.reset({
        tipo: 'ENTRADA',
        idArticulo: inicial.idArticulo,
        idAlmacen: inicial.idAlmacen,
        idUbicacion: inicial.idUbicacion ?? null,
        cantidad: null,
        motivo: '',
        idLote: null,
        subtipo: 'ORDINARIO',
        usarFefo: false,
      });

      this.actualizarValidadores();
      this.cargarUbicaciones(inicial.idAlmacen);
      this.consultarSaldo(inicial.idArticulo, inicial.idAlmacen);
      this.cargarLotes(inicial.idArticulo, inicial.idAlmacen);
    } else {
      this.selectedArticuloId.set(null);
      this.selectedAlmacenId.set(null);
      this.selectedTipo.set('ENTRADA');
      this.usarFefo.set(false);
      this.cantidadIngresada.set(0);

      this.form.reset({
        tipo: 'ENTRADA',
        idArticulo: null,
        idAlmacen: null,
        idUbicacion: null,
        cantidad: null,
        motivo: '',
        idLote: null,
        subtipo: 'ORDINARIO',
        usarFefo: false,
      });

      this.actualizarValidadores();
      this.ubicaciones.set([]);
      this.disponibleActual.set(0);
      this.lotes.set([]);
      this.stockLotes.set([]);
    }
  }

  setTipo(tipo: TipoMovimiento): void {
    this.confirmDialogData.set(null);
    this.selectedTipo.set(tipo);
    const fefoDefault = tipo === 'SALIDA';
    this.usarFefo.set(fefoDefault);

    this.form.patchValue({
      tipo,
      idLote: null,
      usarFefo: fefoDefault,
    });

    this.actualizarValidadores();
  }

  onUsarFefoToggle(): void {
    this.confirmDialogData.set(null);
    const val = !!this.form.get('usarFefo')?.value;
    this.usarFefo.set(val);
    if (val) {
      this.form.patchValue({ idLote: null });
    }
    this.actualizarValidadores();
  }

  getTipoBtnClass(tipo: TipoMovimiento): string {
    const base = 'py-1.5 px-2 text-center text-xs rounded-lg transition-all cursor-pointer ';
    const isSelected = this.selectedTipo() === tipo;

    if (!isSelected) {
      return base + 'text-slate-600 hover:text-slate-900 hover:bg-slate-200/60 bg-transparent font-medium';
    }

    switch (tipo) {
      case 'ENTRADA':
        return base + 'bg-emerald-600 text-white shadow-xs font-bold';
      case 'SALIDA':
        return base + 'bg-red-600 text-white shadow-xs font-bold';
      case 'AJUSTE_POSITIVO':
        return base + 'bg-blue-600 text-white shadow-xs font-bold';
      case 'AJUSTE_NEGATIVO':
        return base + 'bg-amber-600 text-white shadow-xs font-bold';
      default:
        return base + 'bg-slate-900 text-white font-bold';
    }
  }

  onArticuloChange(): void {
    this.confirmDialogData.set(null);
    const artId = this.form.get('idArticulo')?.value ?? null;
    this.selectedArticuloId.set(artId);
    this.form.patchValue({ idLote: null });
    this.actualizarValidadores();

    if (artId && this.selectedAlmacenId()) {
      this.consultarSaldo(artId, this.selectedAlmacenId()!);
    }
  }

  onAlmacenChange(): void {
    this.confirmDialogData.set(null);
    const almId = this.form.get('idAlmacen')?.value ?? null;
    this.selectedAlmacenId.set(almId);
    this.form.patchValue({ idUbicacion: null });

    const tipo = this.selectedTipo();
    if (tipo === 'SALIDA' || tipo === 'AJUSTE_NEGATIVO') {
      if (!this.usarFefo()) {
        const currentLote = this.extraerIdLote(this.form.get('idLote')?.value);
        if (currentLote && !this.stockLotes().some((sl) => sl.idLote === currentLote)) {
          this.form.patchValue({ idLote: null });
        }
      }
    }
    this.actualizarValidadores();

    if (almId) {
      this.cargarUbicaciones(almId);
      if (this.selectedArticuloId()) {
        this.consultarSaldo(this.selectedArticuloId()!, almId);
      }
    } else {
      this.ubicaciones.set([]);
      this.disponibleActual.set(0);
    }
  }

  extraerIdLote(rawVal: unknown): number | null {
    if (rawVal === null || rawVal === undefined || rawVal === '') {
      return null;
    }
    if (typeof rawVal === 'number') {
      return isNaN(rawVal) || rawVal <= 0 ? null : rawVal;
    }
    if (typeof rawVal === 'object' && rawVal !== null) {
      const obj = rawVal as Record<string, unknown>;
      if (obj['value'] !== undefined && obj['value'] !== null) {
        const num = Number(obj['value']);
        return isNaN(num) || num <= 0 ? null : num;
      }
      if (obj['id'] !== undefined && obj['id'] !== null) {
        const num = Number(obj['id']);
        return isNaN(num) || num <= 0 ? null : num;
      }
      if (obj['idLote'] !== undefined && obj['idLote'] !== null) {
        const num = Number(obj['idLote']);
        return isNaN(num) || num <= 0 ? null : num;
      }
    }
    const parsed = Number(rawVal);
    return isNaN(parsed) || parsed <= 0 ? null : parsed;
  }

  onLoteChange(val: unknown): void {
    const id = this.extraerIdLote(val);
    this.form.patchValue({ idLote: id }, { emitEvent: false });
    this.actualizarValidadores();
  }

  onCantidadInput(val: number | null | undefined): void {
    this.confirmDialogData.set(null);
    this.cantidadIngresada.set(Number(val) || 0);
  }

  private actualizarValidadores(): void {
    const idLoteCtrl = this.form.get('idLote');
    const maneja = this.articuloManejaLotes();
    const tipo = this.selectedTipo();
    const fefo = this.usarFefo();

    if (maneja) {
      if (tipo === 'SALIDA' && fefo) {
        idLoteCtrl?.clearValidators();
      } else {
        idLoteCtrl?.setValidators([Validators.required]);
      }
    } else {
      idLoteCtrl?.clearValidators();
    }
    idLoteCtrl?.updateValueAndValidity({ emitEvent: false });
  }

  private cargarLotes(articuloId: number, almacenId?: number): void {
    this.cargandoLotes.set(true);
    this.loteService.listLotes(articuloId).subscribe({
      next: (lots) => {
        this.lotes.set(lots);
        this.cargandoLotes.set(false);

        const tipo = this.selectedTipo();
        if (tipo === 'ENTRADA' || tipo === 'AJUSTE_POSITIVO') {
          const currentId = this.extraerIdLote(this.form.get('idLote')?.value);
          const existe = currentId && lots.some((l) => l.id === currentId);
          if (!existe) {
            const activos = lots.filter((l) => l.estado === 'ACTIVO');
            if (activos.length === 1) {
              this.form.patchValue({ idLote: activos[0].id });
            } else {
              this.form.patchValue({ idLote: null });
            }
          }
        }
      },
      error: () => {
        this.lotes.set([]);
        this.cargandoLotes.set(false);
      },
    });

    if (almacenId) {
      this.loteService.listStockLotes(articuloId, almacenId).subscribe({
        next: (sls) => {
          this.stockLotes.set(sls);
          const tipo = this.selectedTipo();
          if ((tipo === 'SALIDA' || tipo === 'AJUSTE_NEGATIVO') && !this.usarFefo()) {
            const currentId = this.extraerIdLote(this.form.get('idLote')?.value);
            const existe = currentId && sls.some((s) => s.idLote === currentId);
            if (!existe) {
              if (sls.length === 1 && sls[0].cantidadDisponible > 0) {
                this.form.patchValue({ idLote: sls[0].idLote });
              } else {
                this.form.patchValue({ idLote: null });
              }
            }
          }
        },
        error: () => this.stockLotes.set([]),
      });
    } else {
      this.stockLotes.set([]);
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
    this.actualizarValidadores();
    if (this.form.invalid || this.errorStockInsuficiente()) {
      this.form.markAllAsTouched();
      return;
    }

    const val = this.form.value;

    // Validación de lote obligatorio si maneja lotes
    if (this.articuloManejaLotes()) {
      const tipo = this.selectedTipo();
      const fefo = this.usarFefo();
      const idLoteVal = this.extraerIdLote(val.idLote);
      if (!(tipo === 'SALIDA' && fefo) && !idLoteVal) {
        this.serverError.set('Debe seleccionar un lote existente para registrar el movimiento de este artículo.');
        return;
      }
    }

    const tipo: TipoMovimiento = this.selectedTipo();
    const cantidad = Number(val.cantidad);

    // Modal de confirmación de riesgo para SALIDA o AJUSTE_NEGATIVO
    if ((tipo === 'SALIDA' || tipo === 'AJUSTE_NEGATIVO') && cantidad > 0) {
      const art = this.selectedArticulo();
      const alm = this.almacenes().find((a) => a.id === val.idAlmacen);
      const disp = this.disponibleActual();
      const esFefo = this.articuloManejaLotes() && tipo === 'SALIDA' && this.usarFefo();

      if (esFefo) {
        this.guardando.set(true);
        this.serverError.set(null);
        this.loteService.previsualizarSalidaFefo(
          Number(val.idArticulo),
          Number(val.idAlmacen),
          cantidad
        ).subscribe({
          next: (preview) => {
            this.guardando.set(false);
            this.confirmDialogData.set({
              tipo,
              cantidad,
              unidad: this.unidadArticulo(),
              codigoArticulo: art?.codigo || `#${val.idArticulo}`,
              nombreAlmacen: alm?.nombre || `#${val.idAlmacen}`,
              saldoActual: disp,
              saldoResultante: disp - cantidad,
              fefoActivo: true,
              previewFefo: preview,
            });
            this.showConfirmDialog.set(true);
          },
          error: (err) => {
            this.guardando.set(false);
            const msg = err.error?.message || err.error?.error || 'No se pudo obtener la vista previa FEFO.';
            this.serverError.set(msg);
          },
        });
        return;
      }

      this.confirmDialogData.set({
        tipo,
        cantidad,
        unidad: this.unidadArticulo(),
        codigoArticulo: art?.codigo || `#${val.idArticulo}`,
        nombreAlmacen: alm?.nombre || `#${val.idAlmacen}`,
        saldoActual: disp,
        saldoResultante: disp - cantidad,
        fefoActivo: false,
        previewFefo: null,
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
    const tipo = this.selectedTipo();

    // Despacho automatizado FEFO
    if (this.articuloManejaLotes() && tipo === 'SALIDA' && this.usarFefo()) {
      this.loteService.salidaFefo({
        idArticulo: Number(formVal.idArticulo),
        idAlmacen: Number(formVal.idAlmacen),
        idUbicacion: formVal.idUbicacion ? Number(formVal.idUbicacion) : undefined,
        cantidadTotal: Math.abs(Number(formVal.cantidad)),
        motivo: formVal.motivo.trim(),
      }).subscribe({
        next: (res) => {
          this.guardando.set(false);
          this.guardadoExitoso.emit({
            movimientoId: res.movimientosGenerados?.[0] || 0,
            articuloId: Number(formVal.idArticulo),
            almacenId: Number(formVal.idAlmacen),
          });
          this.cerrar();
        },
        error: (err) => {
          this.guardando.set(false);
          console.error('Error al registrar salida FEFO:', err);
          if (err.status === 409) {
            this.serverError.set(
              'La disponibilidad de los lotes cambió concurrentemente mientras confirmabas la operación. ' +
              'Se han actualizado los saldos disponibles. Por favor revisa la nueva asignación y vuelve a confirmar.'
            );
            if (formVal.idArticulo && formVal.idAlmacen) {
              this.consultarSaldo(Number(formVal.idArticulo), Number(formVal.idAlmacen));
              this.cargarLotes(Number(formVal.idArticulo), Number(formVal.idAlmacen));
            }
          } else {
            const msg = err.error?.message || err.error?.error || 'Error al ejecutar despacho FEFO.';
            this.serverError.set(msg);
          }
        },
      });
      return;
    }

    const request: CreateMovimientoRequest = {
      idArticulo: Number(formVal.idArticulo),
      idAlmacen: Number(formVal.idAlmacen),
      idUbicacion: formVal.idUbicacion ? Number(formVal.idUbicacion) : null,
      tipo: tipo,
      cantidad: Math.abs(Number(formVal.cantidad)),
      motivo: formVal.motivo.trim(),
      idLote: this.articuloManejaLotes() ? this.extraerIdLote(formVal.idLote) : null,
      subtipo: tipo === 'AJUSTE_NEGATIVO' ? formVal.subtipo : 'ORDINARIO',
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
    this.lastVisible = false;
    this.lastSaldoInicial = null;
    this.selectedArticuloId.set(null);
    this.selectedAlmacenId.set(null);
    this.selectedTipo.set('ENTRADA');
    this.usarFefo.set(false);
    this.cantidadIngresada.set(0);
    this.form.reset({ tipo: 'ENTRADA', subtipo: 'ORDINARIO', usarFefo: false });
    this.actualizarValidadores();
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

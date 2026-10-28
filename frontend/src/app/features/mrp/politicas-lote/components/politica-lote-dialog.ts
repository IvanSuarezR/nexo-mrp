import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import {
  AbstractControl,
  FormBuilder,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { ArticuloResponse } from '@shared/models/articulo.models';
import {
  ParametroPlanificacionResponse,
  PoliticaLote,
  UpdateParametroPlanificacionRequest,
} from '@shared/models/planificacion.model';
import { MrpService } from '../../services/mrp.service';

interface PoliticaOpcion {
  label: string;
  value: PoliticaLote;
  descripcion: string;
}

function puntoReordenValidator(control: AbstractControl): ValidationErrors | null {
  const ss = control.get('stockSeguridad')?.value;
  const pr = control.get('puntoReorden')?.value;
  if (ss != null && pr != null && Number(pr) < Number(ss)) {
    return { puntoReordenMenorQueStockSeguridad: true };
  }
  return null;
}

@Component({
  selector: 'app-politica-lote-dialog',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, DialogModule, SelectModule, TooltipModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog
      [visible]="visible()"
      (visibleChange)="onVisibleChange($event)"
      [modal]="true"
      [dismissableMask]="!guardando()"
      [closeOnEscape]="!guardando()"
      [draggable]="false"
      [resizable]="false"
      styleClass="w-full max-w-[560px] mx-4 !rounded-2xl overflow-hidden shadow-2xl"
    >
      <ng-template #header>
        <div class="flex items-center gap-2.5">
          <div class="w-9 h-9 rounded-xl bg-purple-50 border border-purple-100 flex items-center justify-center text-purple-700 shrink-0">
            <i class="pi pi-sliders-h text-sm"></i>
          </div>
          <div>
            <h2 class="text-base font-bold text-[#0F172A] leading-tight">
              Política de Dimensionamiento de Lote
            </h2>
            <p class="text-xs text-[#64748B]">
              @if (articulo(); as a) {
                {{ a.codigo }} · {{ a.descripcion }}
              } @else {
                Configura cómo se calcula el tamaño de lote en el MRP
              }
            </p>
          </div>
        </div>
      </ng-template>

      @if (cargando()) {
        <div class="py-12 flex flex-col items-center justify-center text-slate-400 gap-2">
          <i class="pi pi-spin pi-spinner text-2xl text-[#1F5FE8]"></i>
          <span class="text-xs">Cargando parámetros de planificación...</span>
        </div>
      } @else {
        <form [formGroup]="form" (ngSubmit)="guardar()" class="space-y-4 pt-1">
          <!-- Selector de Política de Lote -->
          <div class="space-y-1.5">
            <label for="politicaLote" class="block text-xs font-semibold text-[#0F172A]">
              Política de Dimensionamiento <span class="text-red-500">*</span>
            </label>
            <p-select
              id="politicaLote"
              formControlName="politicaLote"
              [options]="politicasOpciones"
              [appendTo]="'body'"
              optionLabel="label"
              optionValue="value"
              placeholder="Seleccione una política"
              styleClass="w-full !h-10 text-xs flex items-center"
            >
              <ng-template #selectedItem let-selected>
                <div class="flex items-center gap-2">
                  <span
                    class="w-2 h-2 rounded-full"
                    [class.bg-blue-600]="selected?.value === 'LOTE_A_LOTE'"
                    [class.bg-emerald-600]="selected?.value === 'CANTIDAD_FIJA'"
                    [class.bg-purple-600]="selected?.value === 'POQ'"
                  ></span>
                  <span class="font-semibold text-xs text-[#0F172A]">{{ selected?.label }}</span>
                </div>
              </ng-template>
              <ng-template #item let-opt>
                <div class="py-1">
                  <div class="flex items-center gap-2">
                    <span
                      class="w-2 h-2 rounded-full shrink-0"
                      [class.bg-blue-600]="opt.value === 'LOTE_A_LOTE'"
                      [class.bg-emerald-600]="opt.value === 'CANTIDAD_FIJA'"
                      [class.bg-purple-600]="opt.value === 'POQ'"
                    ></span>
                    <span class="font-semibold text-xs text-[#0F172A]">{{ opt.label }}</span>
                  </div>
                  <p class="text-[11px] text-slate-500 mt-0.5 pl-4">{{ opt.descripcion }}</p>
                </div>
              </ng-template>
            </p-select>
          </div>

          <!-- Banner Informativo según la política seleccionada -->
          @if (politicaActual() === 'LOTE_A_LOTE') {
            <div class="p-3 bg-blue-50/70 border border-blue-200 rounded-xl text-xs text-blue-900 flex items-start gap-2.5">
              <i class="pi pi-info-circle text-blue-600 text-sm shrink-0 mt-0.5"></i>
              <div>
                <p class="font-semibold">Lote a Lote (Lot-for-Lot):</p>
                <p class="text-[11px] text-blue-800 mt-0.5">
                  La orden se genera por la cantidad exacta requerida en cada período (Q = NN),
                  minimizando los inventarios remanentes en almacén.
                </p>
              </div>
            </div>
          } @else if (politicaActual() === 'CANTIDAD_FIJA') {
            <div class="p-3 bg-emerald-50/70 border border-emerald-200 rounded-xl text-xs text-emerald-900 flex items-start gap-2.5">
              <i class="pi pi-check-circle text-emerald-600 text-sm shrink-0 mt-0.5"></i>
              <div>
                <p class="font-semibold">Cantidad Fija (Mínimo y Múltiplo):</p>
                <p class="text-[11px] text-emerald-800 mt-0.5">
                  La orden respeta el lote mínimo (Lmin) y se redondea hacia arriba al múltiplo (Lmult).
                  Fórmula: Q = ⌈max(NN, Lmin) / Lmult⌉ × Lmult.
                </p>
              </div>
            </div>
          } @else if (politicaActual() === 'POQ') {
            <div class="p-3 bg-purple-50/70 border border-purple-200 rounded-xl text-xs text-purple-900 flex items-start gap-2.5">
              <i class="pi pi-calendar text-purple-600 text-sm shrink-0 mt-0.5"></i>
              <div>
                <p class="font-semibold">POQ (Period Order Quantity):</p>
                <p class="text-[11px] text-purple-800 mt-0.5">
                  Agrupa las necesidades netas de P períodos consecutivos en una sola orden emitida
                  en la semana inicial de requerimiento, reduciendo fletes y costos de emisión.
                </p>
              </div>
            </div>
          }

          <!-- Campos dinámicos según política -->
          @if (politicaActual() === 'POQ') {
            <!-- Períodos POQ -->
            <div class="p-3 bg-slate-50 border border-slate-200 rounded-xl space-y-1.5">
              <label for="periodosPoq" class="block text-xs font-semibold text-[#0F172A]">
                Períodos a Consolidar (POQ) <span class="text-red-500">*</span>
              </label>
              <div class="relative">
                <input
                  id="periodosPoq"
                  type="number"
                  min="1"
                  step="1"
                  formControlName="periodosPoq"
                  class="w-full h-9 px-3 bg-white border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] focus:outline-none focus:ring-2 focus:ring-purple-500/20 focus:border-purple-600 transition-all"
                />
                <span class="absolute right-3 top-1/2 -translate-y-1/2 text-[11px] text-slate-400">
                  semanas
                </span>
              </div>
              <p class="text-[11px] text-slate-500">
                Número de semanas de demanda futura agrupadas en cada lote de aprovisionamiento (mínimo 1, sugerido: 2 a 4).
              </p>
              @if (form.get('periodosPoq')?.invalid && form.get('periodosPoq')?.touched) {
                <p class="text-[11px] text-red-600">El valor de períodos POQ debe ser un número entero mayor o igual a 1.</p>
              }
            </div>
          }

          @if (politicaActual() === 'CANTIDAD_FIJA') {
            <!-- Lote Mínimo y Lote Múltiplo -->
            <div class="p-3 bg-slate-50 border border-slate-200 rounded-xl grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div class="space-y-1">
                <label for="loteMinimo" class="block text-xs font-semibold text-[#0F172A]">
                  Lote Mínimo (Lmin) <span class="text-red-500">*</span>
                </label>
                <input
                  id="loteMinimo"
                  type="number"
                  min="0.0001"
                  step="0.01"
                  formControlName="loteMinimo"
                  class="w-full h-9 px-3 bg-white border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] focus:outline-none focus:ring-2 focus:ring-emerald-500/20 focus:border-emerald-600 transition-all"
                />
                <p class="text-[10px] text-slate-500">Tamaño mínimo por pedido/orden.</p>
              </div>

              <div class="space-y-1">
                <label for="loteMultiplo" class="block text-xs font-semibold text-[#0F172A]">
                  Lote Múltiplo (Lmult) <span class="text-red-500">*</span>
                </label>
                <input
                  id="loteMultiplo"
                  type="number"
                  min="0.0001"
                  step="0.01"
                  formControlName="loteMultiplo"
                  class="w-full h-9 px-3 bg-white border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] focus:outline-none focus:ring-2 focus:ring-emerald-500/20 focus:border-emerald-600 transition-all"
                />
                <p class="text-[10px] text-slate-500">Múltiplo de empaque / lote estándar.</p>
              </div>
            </div>
          }

          <!-- Parámetros de Inventario (Comunes) -->
          <div class="border-t border-[#E2E8F0] pt-3">
            <h3 class="text-xs font-bold text-[#0F172A] uppercase tracking-wider mb-2.5">
              Parámetros de Seguridad de Inventario
            </h3>
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div class="space-y-1">
                <label for="stockSeguridad" class="block text-xs font-semibold text-[#0F172A]">
                  Stock de Seguridad (SS) <span class="text-red-500">*</span>
                </label>
                <input
                  id="stockSeguridad"
                  type="number"
                  min="0"
                  step="0.01"
                  formControlName="stockSeguridad"
                  class="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#1F5FE8] focus:bg-white transition-all"
                />
                <p class="text-[10px] text-slate-500">Colchón amortiguador contra variabilidad.</p>
              </div>

              <div class="space-y-1">
                <label for="puntoReorden" class="block text-xs font-semibold text-[#0F172A]">
                  Punto de Reorden (ROP) <span class="text-red-500">*</span>
                </label>
                <input
                  id="puntoReorden"
                  type="number"
                  min="0"
                  step="0.01"
                  formControlName="puntoReorden"
                  class="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#1F5FE8] focus:bg-white transition-all"
                />
                <p class="text-[10px] text-slate-500">Nivel de disparo para reabastecimiento.</p>
              </div>
            </div>

            @if (form.hasError('puntoReordenMenorQueStockSeguridad')) {
              <div class="p-2.5 mt-2.5 bg-amber-50 border border-amber-200 rounded-lg text-amber-800 text-[11px] flex items-center gap-1.5">
                <i class="pi pi-exclamation-triangle text-amber-600 text-xs shrink-0"></i>
                <span>El punto de reorden debe ser mayor o igual al stock de seguridad.</span>
              </div>
            }
          </div>

          <!-- Feedback de Error -->
          @if (errorMensaje()) {
            <div class="p-3 bg-red-50 border border-red-200 rounded-lg text-red-700 text-xs flex items-center gap-2">
              <i class="pi pi-exclamation-circle text-sm shrink-0"></i>
              <span>{{ errorMensaje() }}</span>
            </div>
          }

          <!-- Botones de Acción -->
          <div class="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E2E8F0]">
            <button
              type="button"
              (click)="cerrar()"
              [disabled]="guardando()"
              class="px-4 py-2 border border-[#E2E8F0] hover:bg-slate-100 text-[#0F172A] rounded-lg text-xs font-semibold transition-all disabled:opacity-50 cursor-pointer"
            >
              Cancelar
            </button>
            <button
              type="submit"
              [disabled]="form.invalid || guardando()"
              class="inline-flex items-center gap-2 px-5 py-2 bg-[#1F5FE8] hover:bg-[#184ec3] active:scale-98 text-white rounded-lg text-xs font-semibold shadow-xs transition-all disabled:opacity-50 cursor-pointer"
            >
              @if (guardando()) {
                <i class="pi pi-spin pi-spinner text-xs"></i>
                <span>Guardando...</span>
              } @else {
                <i class="pi pi-check text-xs"></i>
                <span>Guardar Parámetros</span>
              }
            </button>
          </div>
        </form>
      }
    </p-dialog>
  `,
})
export class PoliticaLoteDialog {
  private readonly fb = inject(FormBuilder);
  private readonly mrpService = inject(MrpService);
  private readonly messageService = inject(MessageService);

  readonly visible = input.required<boolean>();
  readonly visibleChange = output<boolean>();
  readonly articulo = input<ArticuloResponse | null>(null);
  readonly guardado = output<ParametroPlanificacionResponse>();

  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly errorMensaje = signal<string | null>(null);

  readonly politicasOpciones: PoliticaOpcion[] = [
    {
      label: 'Lote a lote (L4L)',
      value: 'LOTE_A_LOTE',
      descripcion: 'Ordena la cantidad exacta requerida. Minimiza inventario en almacén.',
    },
    {
      label: 'Cantidad fija (Mín/Mult)',
      value: 'CANTIDAD_FIJA',
      descripcion: 'Respeta tamaño mínimo de lote y redondea al múltiplo de empaque.',
    },
    {
      label: 'Período de orden (POQ)',
      value: 'POQ',
      descripcion: 'Agrupa necesidades de varios períodos en una sola orden.',
    },
  ];

  readonly form: FormGroup = this.fb.group(
    {
      politicaLote: ['LOTE_A_LOTE' as PoliticaLote, [Validators.required]],
      periodosPoq: [2, [Validators.min(1)]],
      loteMinimo: [1.0, [Validators.min(0.0001)]],
      loteMultiplo: [1.0, [Validators.min(0.0001)]],
      stockSeguridad: [0.0, [Validators.required, Validators.min(0)]],
      puntoReorden: [0.0, [Validators.required, Validators.min(0)]],
    },
    { validators: [puntoReordenValidator] }
  );

  politicaActual(): PoliticaLote {
    return this.form.get('politicaLote')?.value as PoliticaLote;
  }

  constructor() {
    effect(() => {
      const art = this.articulo();
      const isVisible = this.visible();
      if (art && isVisible) {
        this.cargarParametros(art.id);
      }
    });

    // Suscribirse a cambios de política para ajustar validaciones
    this.form.get('politicaLote')?.valueChanges.subscribe((politica: PoliticaLote) => {
      this.ajustarValidaciones(politica);
    });
  }

  private ajustarValidaciones(politica: PoliticaLote): void {
    const poqCtrl = this.form.get('periodosPoq');
    const lminCtrl = this.form.get('loteMinimo');
    const lmultCtrl = this.form.get('loteMultiplo');

    if (politica === 'POQ') {
      poqCtrl?.setValidators([Validators.required, Validators.min(1)]);
      if (!poqCtrl?.value || poqCtrl.value < 1) {
        poqCtrl?.setValue(2);
      }
      lminCtrl?.clearValidators();
      lmultCtrl?.clearValidators();
    } else if (politica === 'CANTIDAD_FIJA') {
      poqCtrl?.clearValidators();
      lminCtrl?.setValidators([Validators.required, Validators.min(0.0001)]);
      lmultCtrl?.setValidators([Validators.required, Validators.min(0.0001)]);
    } else {
      poqCtrl?.clearValidators();
      lminCtrl?.clearValidators();
      lmultCtrl?.clearValidators();
    }

    poqCtrl?.updateValueAndValidity({ emitEvent: false });
    lminCtrl?.updateValueAndValidity({ emitEvent: false });
    lmultCtrl?.updateValueAndValidity({ emitEvent: false });
  }

  onVisibleChange(val: boolean): void {
    this.visibleChange.emit(val);
  }

  cerrar(): void {
    this.visibleChange.emit(false);
  }

  private cargarParametros(articuloId: number): void {
    this.cargando.set(true);
    this.errorMensaje.set(null);

    this.mrpService.getParametrosPlanificacion(articuloId).subscribe({
      next: (params) => {
        const pol = params.politicaLote ?? 'LOTE_A_LOTE';
        this.form.patchValue({
          politicaLote: pol,
          periodosPoq: params.periodosPoq ?? 2,
          loteMinimo: params.loteMinimo ?? 1.0,
          loteMultiplo: params.loteMultiplo ?? 1.0,
          stockSeguridad: params.stockSeguridad ?? 0.0,
          puntoReorden: params.puntoReorden ?? 0.0,
        });
        this.ajustarValidaciones(pol);
        this.cargando.set(false);
      },
      error: () => {
        // Si no existen parámetros iniciales o hubo error 404, inicializa valores por defecto
        this.form.patchValue({
          politicaLote: 'LOTE_A_LOTE',
          periodosPoq: 2,
          loteMinimo: 1.0,
          loteMultiplo: 1.0,
          stockSeguridad: 0.0,
          puntoReorden: 0.0,
        });
        this.ajustarValidaciones('LOTE_A_LOTE');
        this.cargando.set(false);
      },
    });
  }

  guardar(): void {
    if (this.form.invalid || this.guardando()) {
      this.form.markAllAsTouched();
      return;
    }

    const art = this.articulo();
    if (!art) return;

    this.guardando.set(true);
    this.errorMensaje.set(null);

    const val = this.form.value;
    const req: UpdateParametroPlanificacionRequest = {
      politicaLote: val.politicaLote,
      periodosPoq: val.politicaLote === 'POQ' ? Number(val.periodosPoq) : (val.periodosPoq ? Number(val.periodosPoq) : 2),
      loteMinimo: val.politicaLote === 'CANTIDAD_FIJA' ? Number(val.loteMinimo) : (val.loteMinimo ? Number(val.loteMinimo) : 1.0),
      loteMultiplo: val.politicaLote === 'CANTIDAD_FIJA' ? Number(val.loteMultiplo) : (val.loteMultiplo ? Number(val.loteMultiplo) : 1.0),
      stockSeguridad: Number(val.stockSeguridad),
      puntoReorden: Number(val.puntoReorden),
    };

    this.mrpService.updateParametrosPlanificacion(art.id, req).subscribe({
      next: (resp) => {
        this.guardando.set(false);
        this.messageService.add({
          severity: 'success',
          summary: 'Parámetros actualizados',
          detail: `Política ${resp.politicaLote} guardada correctamente para ${art.codigo}.`,
        });
        this.guardado.emit(resp);
        this.cerrar();
      },
      error: (err) => {
        this.guardando.set(false);
        const msg =
          err?.error?.message ||
          'No se pudo actualizar los parámetros de planificación en el servidor.';
        this.errorMensaje.set(msg);
      },
    });
  }
}

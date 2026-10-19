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
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { SelectModule } from 'primeng/select';
import { ArticuloResponse } from '@shared/models/articulo.models';
import { MpsRequest, MpsResponse } from '../models/mps.models';
import { MpsService } from '../services/mps.service';

const ANIO_MINIMO = 2026;

@Component({
  selector: 'app-mps-form-dialog',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, DialogModule, SelectModule, InputNumberModule],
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
      [style]="{ width: '44rem', maxWidth: '95vw' }"
      [header]="esEdicion() ? 'Editar período del MPS' : 'Nuevo período del MPS'">

      <form [formGroup]="form" (ngSubmit)="guardar()" class="space-y-4 pt-1">

        <div class="grid grid-cols-1 sm:grid-cols-12 gap-3">
          <!-- Artículo -->
          <div class="sm:col-span-7">
            <label for="mps-articulo" class="block text-xs font-semibold text-[#0F172A] mb-1">
              Producto terminado <span class="text-red-500">*</span>
            </label>
            <p-select
              inputId="mps-articulo"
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
            @if (isInvalid('idArticulo')) {
              <p class="text-[11px] text-red-500 mt-1">Selecciona un producto terminado.</p>
            }
          </div>

          <!-- Año -->
          <div class="sm:col-span-2">
            <label for="mps-anio" class="block text-xs font-semibold text-[#0F172A] mb-1">
              Año <span class="text-red-500">*</span>
            </label>
            <p-inputnumber
              inputId="mps-anio"
              formControlName="anio"
              [min]="anioMinimo"
              [max]="2099"
              [useGrouping]="false"
              placeholder="2026"
              styleClass="w-full !h-9 text-xs"
              inputStyleClass="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB]"
            />
            @if (isInvalid('anio')) {
              <p class="text-[11px] text-red-500 mt-1">Año mínimo {{ anioMinimo }}.</p>
            }
          </div>

          <!-- Semana -->
          <div class="sm:col-span-3">
            <label for="mps-semana" class="block text-xs font-semibold text-[#0F172A] mb-1">
              Semana <span class="text-red-500">*</span>
            </label>
            <p-inputnumber
              inputId="mps-semana"
              formControlName="semanaPeriodo"
              [min]="1"
              [max]="53"
              [useGrouping]="false"
              placeholder="1 - 53"
              styleClass="w-full !h-9 text-xs"
              inputStyleClass="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB]"
            />
            @if (isInvalid('semanaPeriodo')) {
              <p class="text-[11px] text-red-500 mt-1">Semana entre 1 y 53.</p>
            }
          </div>
        </div>

        <div class="rounded-xl border border-[#E2E8F0] p-3 bg-slate-50/60">
          <p class="text-[11px] font-semibold text-[#64748B] uppercase tracking-wide mb-2">Cantidades del período</p>
          <div class="grid grid-cols-2 lg:grid-cols-4 gap-3">
            <div>
              <label for="mps-pronostico" class="block text-xs font-semibold text-[#0F172A] mb-1">Pronóstico</label>
              <p-inputnumber
                inputId="mps-pronostico"
                formControlName="cantidadPronosticada"
                [min]="0"
                [minFractionDigits]="0"
                [maxFractionDigits]="4"
                placeholder="0"
                styleClass="w-full !h-9 text-xs"
                inputStyleClass="w-full h-9 px-3 bg-white border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] text-right focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB]"
              />
            </div>
            <div>
              <label for="mps-firmes" class="block text-xs font-semibold text-[#0F172A] mb-1">Pedidos firmes</label>
              <p-inputnumber
                inputId="mps-firmes"
                formControlName="cantidadPedidosFirmes"
                [min]="0"
                [minFractionDigits]="0"
                [maxFractionDigits]="4"
                placeholder="0"
                styleClass="w-full !h-9 text-xs"
                inputStyleClass="w-full h-9 px-3 bg-white border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] text-right focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB]"
              />
            </div>
            <div>
              <label for="mps-final" class="block text-xs font-semibold text-[#0F172A] mb-1">MPS final</label>
              <p-inputnumber
                inputId="mps-final"
                formControlName="cantidadMpsFinal"
                [min]="0"
                [minFractionDigits]="0"
                [maxFractionDigits]="4"
                placeholder="0"
                styleClass="w-full !h-9 text-xs"
                inputStyleClass="w-full h-9 px-3 bg-white border border-[#E2E8F0] rounded-lg text-xs font-mono font-bold text-[#0F172A] text-right focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB]"
              />
            </div>
            <div>
              <label for="mps-atp" class="block text-xs font-semibold text-[#0F172A] mb-1">Disponible (ATP)</label>
              <p-inputnumber
                inputId="mps-atp"
                formControlName="disponibleParaPrometer"
                [min]="0"
                [minFractionDigits]="0"
                [maxFractionDigits]="4"
                placeholder="0"
                styleClass="w-full !h-9 text-xs"
                inputStyleClass="w-full h-9 px-3 bg-white border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] text-right focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB]"
              />
            </div>
          </div>
          <p class="text-[10px] text-slate-400 mt-2">
            El MRP consume la cantidad <strong>MPS final</strong> del período. La consolidación de pedidos firmes
            recalcula estas columnas.
          </p>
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
export class MpsFormDialog {
  private readonly fb = inject(FormBuilder);
  private readonly mpsService = inject(MpsService);
  private readonly messageService = inject(MessageService);

  readonly anioMinimo = ANIO_MINIMO;

  readonly visible = input<boolean>(false);
  readonly fila = input<MpsResponse | null>(null);
  readonly articulos = input<ArticuloResponse[]>([]);

  readonly visibleChange = output<boolean>();
  readonly guardado = output<MpsResponse>();

  readonly saving = signal<boolean>(false);
  readonly generalError = signal<string | null>(null);

  readonly esEdicion = computed(() => Boolean(this.fila()));

  readonly articuloOpciones = computed(() => {
    const map = new Map<number, string>();
    for (const a of this.articulos()) {
      map.set(a.id, `${a.codigo} – ${a.descripcion}`);
    }
    const fila = this.fila();
    if (fila && !map.has(fila.idArticulo)) {
      map.set(fila.idArticulo, `${fila.codigoArticulo} – ${fila.descripcionArticulo}`);
    }
    return [...map.entries()].map(([value, label]) => ({ value, label }));
  });

  readonly form: FormGroup = this.fb.group({
    idArticulo: [null as number | null, [Validators.required]],
    anio: [ANIO_MINIMO, [Validators.required, Validators.min(ANIO_MINIMO)]],
    semanaPeriodo: [
      null as number | null,
      [Validators.required, Validators.min(1), Validators.max(53)],
    ],
    cantidadPronosticada: [null as number | null, [Validators.min(0)]],
    cantidadPedidosFirmes: [null as number | null, [Validators.min(0)]],
    cantidadMpsFinal: [null as number | null, [Validators.min(0)]],
    disponibleParaPrometer: [null as number | null, [Validators.min(0)]],
  });

  constructor() {
    effect(() => {
      if (!this.visible()) return;

      this.generalError.set(null);
      this.saving.set(false);

      const fila = this.fila();
      this.form.reset(
        fila
          ? {
              idArticulo: fila.idArticulo,
              anio: fila.anio,
              semanaPeriodo: fila.semanaPeriodo,
              cantidadPronosticada: fila.cantidadPronosticada,
              cantidadPedidosFirmes: fila.cantidadPedidosFirmes,
              cantidadMpsFinal: fila.cantidadMpsFinal,
              disponibleParaPrometer: fila.disponibleParaPrometer,
            }
          : {
              idArticulo: null,
              anio: this.anioPorDefecto(),
              semanaPeriodo: null,
              cantidadPronosticada: null,
              cantidadPedidosFirmes: null,
              cantidadMpsFinal: null,
              disponibleParaPrometer: null,
            },
      );
    });
  }

  private anioPorDefecto(): number {
    return Math.max(ANIO_MINIMO, new Date().getFullYear());
  }

  isInvalid(controlName: string): boolean {
    const c = this.form.get(controlName);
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
      idArticulo: number;
      anio: number;
      semanaPeriodo: number;
      cantidadPronosticada: number | null;
      cantidadPedidosFirmes: number | null;
      cantidadMpsFinal: number | null;
      disponibleParaPrometer: number | null;
    };

    const request: MpsRequest = { ...raw };

    const actual = this.fila();
    this.saving.set(true);
    this.generalError.set(null);

    const peticion = actual
      ? this.mpsService.actualizarMps(actual.id, request)
      : this.mpsService.crearMps(request);

    peticion.subscribe({
      next: (resp) => {
        this.saving.set(false);
        this.messageService.add({
          severity: 'success',
          summary: 'Éxito',
          detail: actual ? 'Período actualizado' : 'Período registrado',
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
      const msg = err.error?.message ?? err.error?.detail ?? 'Ya existe un período para ese artículo y semana.';
      this.generalError.set(msg);
      this.messageService.add({ severity: 'warn', summary: 'Conflicto', detail: msg });
      return;
    }

    if (err.status === 400 || err.status === 404) {
      const msg = err.error?.message ?? err.error?.detail ?? 'Datos del período inválidos.';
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

    this.generalError.set('Error inesperado al guardar el período del MPS.');
  }
}

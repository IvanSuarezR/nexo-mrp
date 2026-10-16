import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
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
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { SelectModule } from 'primeng/select';
import { MrpService } from '../../services/mrp.service';
import { EjecutarMrpRequest, MrpCorridaResponse, TipoCorridaMrp } from '../../models/mrp.models';

interface TipoOpcion {
  label: string;
  description: string;
  value: TipoCorridaMrp;
}

@Component({
  selector: 'app-nueva-corrida-dialog',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, DialogModule, SelectModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog
      [visible]="visible()"
      (visibleChange)="onVisibleChange($event)"
      [modal]="true"
      [dismissableMask]="!loading()"
      [closeOnEscape]="!loading()"
      [draggable]="false"
      [resizable]="false"
      styleClass="w-full max-w-[500px] mx-4 !rounded-2xl overflow-hidden shadow-2xl"
    >
      <ng-template #header>
        <div class="flex items-center gap-2.5">
          <div class="w-9 h-9 rounded-xl bg-blue-50 border border-blue-100 flex items-center justify-center text-[#1F5FE8] shrink-0">
            <i class="pi pi-play text-sm"></i>
          </div>
          <div>
            <h2 class="text-base font-bold text-[#0F172A] leading-tight">Lanzar Nueva Corrida MRP</h2>
            <p class="text-xs text-[#64748B]">Configura y dispara el cálculo determinista de necesidades</p>
          </div>
        </div>
      </ng-template>

      <form [formGroup]="form" (ngSubmit)="iniciarCalculo()" class="space-y-4 pt-2">
        <!-- Campo Código (Opcional) -->
        <div class="space-y-1">
          <label for="codigo" class="block text-xs font-semibold text-[#0F172A]">
            Código de Corrida <span class="text-slate-400 font-normal">(Opcional)</span>
          </label>
          <input
            id="codigo"
            type="text"
            formControlName="codigo"
            [placeholder]="placeholderCodigo"
            class="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#1F5FE8] focus:bg-white transition-all"
          />
          <p class="text-[11px] text-slate-500">
            Si se deja en blanco, el sistema autogenerará un código semanal correlativo.
          </p>
        </div>

        <!-- Campo Tipo de Corrida (Obligatorio) -->
        <div class="space-y-1">
          <label for="tipo" class="block text-xs font-semibold text-[#0F172A]">
            Tipo de Corrida <span class="text-red-500">*</span>
          </label>
          <p-select
            id="tipo"
            formControlName="tipo"
            [options]="tipos"
            optionLabel="label"
            optionValue="value"
            placeholder="Seleccione el tipo de corrida"
            styleClass="w-full !h-10 text-xs flex items-center"
          >
            <ng-template #selectedItem let-selected>
              <div class="flex items-center gap-2">
                <span
                  class="w-2 h-2 rounded-full"
                  [class.bg-blue-600]="selected?.value === 'OFICIAL'"
                  [class.bg-purple-600]="selected?.value === 'SIMULACION'"
                ></span>
                <span class="font-semibold text-xs text-[#0F172A]">{{ selected?.label }}</span>
              </div>
            </ng-template>
            <ng-template #item let-opt>
              <div class="py-1">
                <div class="flex items-center gap-2">
                  <span
                    class="w-2 h-2 rounded-full shrink-0"
                    [class.bg-blue-600]="opt.value === 'OFICIAL'"
                    [class.bg-purple-600]="opt.value === 'SIMULACION'"
                  ></span>
                  <span class="font-semibold text-xs text-[#0F172A]">{{ opt.label }}</span>
                </div>
                <p class="text-[11px] text-slate-500 mt-0.5 pl-4">{{ opt.description }}</p>
              </div>
            </ng-template>
          </p-select>
        </div>

        <!-- Campo Observaciones (Opcional) -->
        <div class="space-y-1">
          <label for="observaciones" class="block text-xs font-semibold text-[#0F172A]">
            Observaciones <span class="text-slate-400 font-normal">(Opcional)</span>
          </label>
          <textarea
            id="observaciones"
            formControlName="observaciones"
            rows="3"
            maxlength="255"
            placeholder="Ej. Corrida semanal con ajuste de lote mínimo para línea de ensamble..."
            class="w-full px-3 py-2 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs text-[#0F172A] placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#1F5FE8] focus:bg-white transition-all resize-none"
          ></textarea>
        </div>

        <!-- Alerta de advertencia / feedback de error -->
        @if (errorMensaje()) {
          <div class="p-3 bg-red-50 border border-red-200 rounded-lg text-red-700 text-xs flex items-center gap-2">
            <i class="pi pi-exclamation-circle text-sm shrink-0"></i>
            <span>{{ errorMensaje() }}</span>
          </div>
        }

        <!-- Botones de Acción del Modal -->
        <div class="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E2E8F0]">
          <button
            type="button"
            (click)="cancelar()"
            [disabled]="loading()"
            class="px-4 py-2 border border-[#E2E8F0] hover:bg-slate-100 text-[#0F172A] rounded-lg text-xs font-semibold transition-all disabled:opacity-50 cursor-pointer"
          >
            Cancelar
          </button>
          <button
            type="submit"
            [disabled]="form.invalid || loading()"
            class="inline-flex items-center gap-2 px-5 py-2 bg-[#1F5FE8] hover:bg-[#184ec3] active:scale-98 text-white rounded-lg text-xs font-semibold shadow-xs transition-all disabled:opacity-50 cursor-pointer"
          >
            @if (loading()) {
              <i class="pi pi-spin pi-spinner text-xs"></i>
              <span>Calculando necesidades...</span>
            } @else {
              <i class="pi pi-play text-xs"></i>
              <span>Iniciar Cálculo</span>
            }
          </button>
        </div>
      </form>
    </p-dialog>
  `,
})
export class NuevaCorridaDialog {
  private readonly fb = inject(FormBuilder);
  private readonly mrpService = inject(MrpService);
  private readonly messageService = inject(MessageService);

  readonly visible = input.required<boolean>();
  readonly visibleChange = output<boolean>();
  readonly corridaCreada = output<MrpCorridaResponse>();

  readonly loading = signal(false);
  readonly errorMensaje = signal<string | null>(null);

  readonly placeholderCodigo = this.generarPlaceholderCodigo();

  readonly tipos: TipoOpcion[] = [
    {
      label: 'OFICIAL',
      description: 'Cálculo regenerativo definitivo para producción y compras.',
      value: 'OFICIAL',
    },
    {
      label: 'SIMULACIÓN',
      description: 'Corrida de prueba para análisis de escenarios sin comprometer stock.',
      value: 'SIMULACION',
    },
  ];

  readonly form: FormGroup = this.fb.group({
    codigo: [''],
    tipo: ['OFICIAL', [Validators.required]],
    observaciones: [''],
  });

  onVisibleChange(val: boolean): void {
    if (!this.loading()) {
      this.visibleChange.emit(val);
      if (!val) {
        this.reset();
      }
    }
  }

  cancelar(): void {
    if (!this.loading()) {
      this.visibleChange.emit(false);
      this.reset();
    }
  }

  iniciarCalculo(): void {
    if (this.form.invalid || this.loading()) {
      return;
    }

    const { codigo, tipo, observaciones } = this.form.value;
    const request: EjecutarMrpRequest = {
      tipo,
      codigo: codigo?.trim() ? codigo.trim() : undefined,
      observaciones: observaciones?.trim() ? observaciones.trim() : undefined,
    };

    this.loading.set(true);
    this.errorMensaje.set(null);

    this.mrpService.ejecutarMrp(request).subscribe({
      next: (corrida) => {
        this.loading.set(false);
        this.messageService.add({
          severity: 'success',
          summary: 'Cálculo completado',
          detail: `Corrida [${corrida.codigo}] completada`,
          life: 4000,
        });
        this.corridaCreada.emit(corrida);
        this.visibleChange.emit(false);
        this.reset();
      },
      error: (err) => {
        this.loading.set(false);
        const msg =
          err?.error?.message ||
          err?.error?.detail ||
          'Ocurrió un error al procesar la corrida MRP. Verifica la demanda y el stock disponible.';
        this.errorMensaje.set(msg);
      },
    });
  }

  private reset(): void {
    this.form.reset({
      codigo: '',
      tipo: 'OFICIAL',
      observaciones: '',
    });
    this.errorMensaje.set(null);
  }

  private generarPlaceholderCodigo(): string {
    const ahora = new Date();
    const anio = ahora.getFullYear();
    const semana = Math.ceil(
      ((ahora.getTime() - new Date(anio, 0, 1).getTime()) / 86400000 + 1) / 7
    );
    const semanaStr = semana < 10 ? `0${semana}` : `${semana}`;
    return `MRP-${anio}-W${semanaStr}-01`;
  }
}

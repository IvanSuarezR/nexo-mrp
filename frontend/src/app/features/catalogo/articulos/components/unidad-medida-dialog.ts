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
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { UnidadMedidaResponse } from '@shared/models/unidad-medida.model';
// TODO: quitar en FASE 5 (mismo dominio catalogo)
import { UnidadesMedidaService } from '../../unidades-medida/services/unidades-medida.service';

@Component({
  selector: 'app-unidad-medida-dialog',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, DialogModule],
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
      [style]="{ width: '24rem', maxWidth: '95vw' }"
      header="Nueva unidad de medida">

      <form [formGroup]="form" (ngSubmit)="guardar()" class="space-y-4 pt-1">
        
        <!-- Nombre -->
        <div>
          <label class="block text-xs font-semibold text-[#0F172A] mb-1">
            Nombre <span class="text-red-500">*</span>
          </label>
          <input
            type="text"
            formControlName="nombre"
            placeholder="Ej. Kilogramo, Unidad, Litro"
            maxlength="50"
            class="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs text-[#0F172A] placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB] focus:bg-white transition-all"
            [class.border-red-400]="isInvalid('nombre')"
          />
          @if (isInvalid('nombre')) {
            <p class="text-[11px] text-red-500 mt-1">El nombre es obligatorio (máx. 50 caracteres).</p>
          }
        </div>

        <!-- Símbolo -->
        <div>
          <label class="block text-xs font-semibold text-[#0F172A] mb-1">
            Símbolo <span class="text-red-500">*</span>
          </label>
          <input
            type="text"
            formControlName="simbolo"
            placeholder="Ej. kg, un, l"
            maxlength="10"
            class="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs text-[#0F172A] placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB] focus:bg-white transition-all font-mono"
            [class.border-red-400]="isInvalid('simbolo')"
          />
          @if (isInvalid('simbolo')) {
            <p class="text-[11px] text-red-500 mt-1">El símbolo es obligatorio (máx. 10 caracteres).</p>
          }
        </div>

        <!-- Error del servidor -->
        @if (errorMsg()) {
          <div class="p-2.5 bg-red-50 border border-red-200 text-red-700 rounded-lg text-xs">
            {{ errorMsg() }}
          </div>
        }

        <!-- Botones de Acción -->
        <div class="flex items-center justify-end gap-2 pt-3 border-t border-[#E2E8F0]">
          <button
            type="button"
            (click)="cerrar()"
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
export class UnidadMedidaDialog {
  private readonly unidadesMedidaService = inject(UnidadesMedidaService);
  private readonly messageService = inject(MessageService);

  readonly visible = input<boolean>(false);
  readonly visibleChange = output<boolean>();
  readonly unidadCreada = output<UnidadMedidaResponse>();

  readonly saving = signal<boolean>(false);
  readonly errorMsg = signal<string | null>(null);

  readonly form = new FormGroup({
    nombre: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(50)],
    }),
    simbolo: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(10)],
    }),
  });

  constructor() {
    effect(() => {
      if (this.visible()) {
        this.form.reset({ nombre: '', simbolo: '' });
        this.errorMsg.set(null);
        this.saving.set(false);
      }
    });
  }

  isInvalid(controlName: 'nombre' | 'simbolo'): boolean {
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

    const { nombre, simbolo } = this.form.getRawValue();
    this.saving.set(true);
    this.errorMsg.set(null);

    this.unidadesMedidaService
      .createUnidadMedida({ nombre: nombre.trim(), simbolo: simbolo.trim() })
      .subscribe({
        next: (nueva) => {
          this.saving.set(false);
          this.messageService.add({
            severity: 'success',
            summary: 'Éxito',
            detail: `Unidad "${nueva.nombre} (${nueva.simbolo})" creada`,
          });
          this.unidadCreada.emit(nueva);
          this.cerrar();
        },
        error: (err) => {
          this.saving.set(false);
          const msg =
            err.error?.message ??
            err.error?.detail ??
            'No se pudo registrar la unidad de medida.';
          this.errorMsg.set(msg);
        },
      });
  }
}

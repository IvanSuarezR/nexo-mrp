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
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { ProveedorRequest, ProveedorResponse } from '../models/proveedor.models';
import { ProveedoresService } from '../services/proveedores.service';

@Component({
  selector: 'app-proveedor-form-dialog',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, DialogModule, InputNumberModule],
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
      [style]="{ width: '40rem', maxWidth: '95vw' }"
      [header]="esEdicion() ? 'Editar proveedor' : 'Nuevo proveedor'">

      <form [formGroup]="form" (ngSubmit)="guardar()" class="space-y-4 pt-1">

        <!-- Razón social -->
        <div>
          <label for="proveedor-razon" class="block text-xs font-semibold text-[#0F172A] mb-1">
            Razón social <span class="text-red-500">*</span>
          </label>
          <input
            type="text"
            id="proveedor-razon"
            formControlName="razonSocial"
            placeholder="Ej. Acero Boliviano S.A."
            maxlength="150"
            class="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs text-[#0F172A] placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB] focus:bg-white transition-all"
            [class.border-red-400]="isInvalid('razonSocial') || razonSocialConflictError()"
          />
          @if (isInvalid('razonSocial')) {
            <p class="text-[11px] text-red-500 mt-1">La razón social es obligatoria (máx. 150).</p>
          }
          @if (razonSocialConflictError()) {
            <p class="text-[11px] text-red-500 mt-1 font-medium">{{ razonSocialConflictError() }}</p>
          }
        </div>

        <!-- Contacto y Teléfono -->
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label for="proveedor-contacto" class="block text-xs font-semibold text-[#0F172A] mb-1">Contacto</label>
            <input
              type="text"
              id="proveedor-contacto"
              formControlName="contacto"
              placeholder="Nombre del contacto"
              maxlength="100"
              class="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs text-[#0F172A] placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB] focus:bg-white transition-all"
              [class.border-red-400]="isInvalid('contacto')"
            />
            @if (isInvalid('contacto')) {
              <p class="text-[11px] text-red-500 mt-1">El contacto admite hasta 100 caracteres.</p>
            }
          </div>

          <div>
            <label for="proveedor-telefono" class="block text-xs font-semibold text-[#0F172A] mb-1">Teléfono</label>
            <input
              type="text"
              id="proveedor-telefono"
              formControlName="telefono"
              placeholder="Ej. 700-00000"
              maxlength="50"
              class="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB] focus:bg-white transition-all"
              [class.border-red-400]="isInvalid('telefono')"
            />
            @if (isInvalid('telefono')) {
              <p class="text-[11px] text-red-500 mt-1">El teléfono admite hasta 50 caracteres.</p>
            }
          </div>
        </div>

        <!-- Email y Lead time -->
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label for="proveedor-email" class="block text-xs font-semibold text-[#0F172A] mb-1">Email</label>
            <input
              type="email"
              id="proveedor-email"
              formControlName="email"
              placeholder="ventas@proveedor.com"
              maxlength="150"
              class="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs text-[#0F172A] placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB] focus:bg-white transition-all"
              [class.border-red-400]="isInvalid('email')"
            />
            @if (isInvalid('email')) {
              <p class="text-[11px] text-red-500 mt-1">El email no tiene un formato válido.</p>
            }
          </div>

          <div>
            <label for="proveedor-leadtime" class="block text-xs font-semibold text-[#0F172A] mb-1">Tiempo de entrega</label>
            <p-inputnumber
              inputId="proveedor-leadtime"
              formControlName="leadTimeDias"
              [min]="0"
              [max]="9999"
              suffix=" días"
              placeholder="0 días"
              styleClass="w-full !h-9 text-xs"
              inputStyleClass="w-full h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB] focus:bg-white"
            />
            @if (isInvalid('leadTimeDias')) {
              <p class="text-[11px] text-red-500 mt-1">El tiempo de entrega no puede ser negativo.</p>
            }
          </div>
        </div>

        @if (generalError()) {
          <div class="p-2.5 bg-red-50 border border-red-200 text-red-700 rounded-lg text-xs flex items-center gap-2">
            <i class="pi pi-exclamation-triangle text-red-600"></i>
            <span>{{ generalError() }}</span>
          </div>
        }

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
export class ProveedorFormDialog {
  private readonly proveedoresService = inject(ProveedoresService);
  private readonly messageService = inject(MessageService);

  readonly visible = input<boolean>(false);
  readonly proveedor = input<ProveedorResponse | null>(null);

  readonly visibleChange = output<boolean>();
  readonly guardado = output<ProveedorResponse>();

  readonly saving = signal<boolean>(false);
  readonly generalError = signal<string | null>(null);
  readonly razonSocialConflictError = signal<string | null>(null);

  readonly esEdicion = computed(() => Boolean(this.proveedor()));

  readonly form = new FormGroup({
    razonSocial: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(150)],
    }),
    contacto: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(100)] }),
    telefono: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(50)] }),
    email: new FormControl('', {
      nonNullable: true,
      validators: [Validators.email, Validators.maxLength(150)],
    }),
    leadTimeDias: new FormControl<number | null>(null, { validators: [Validators.min(0)] }),
  });

  constructor() {
    effect(() => {
      const p = this.proveedor();
      if (this.visible()) {
        this.generalError.set(null);
        this.razonSocialConflictError.set(null);
        this.saving.set(false);

        if (p) {
          this.form.reset({
            razonSocial: p.razonSocial,
            contacto: p.contacto ?? '',
            telefono: p.telefono ?? '',
            email: p.email ?? '',
            leadTimeDias: p.leadTimeDias,
          });
        } else {
          this.form.reset({
            razonSocial: '',
            contacto: '',
            telefono: '',
            email: '',
            leadTimeDias: null,
          });
        }
      }
    });
  }

  isInvalid(controlName: keyof typeof this.form.controls): boolean {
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

    const raw = this.form.getRawValue();
    const request: ProveedorRequest = {
      razonSocial: raw.razonSocial.trim(),
      contacto: raw.contacto.trim() || null,
      telefono: raw.telefono.trim() || null,
      email: raw.email.trim() || null,
      leadTimeDias: raw.leadTimeDias,
    };

    const actual = this.proveedor();
    this.saving.set(true);
    this.generalError.set(null);
    this.razonSocialConflictError.set(null);

    const peticion = actual
      ? this.proveedoresService.actualizarProveedor(actual.id, request)
      : this.proveedoresService.crearProveedor(request);

    peticion.subscribe({
      next: (resp) => {
        this.saving.set(false);
        this.messageService.add({
          severity: 'success',
          summary: 'Éxito',
          detail: actual ? 'Proveedor actualizado' : 'Proveedor creado',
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
        err.error?.message ?? err.error?.detail ?? 'Ya existe un proveedor con esta razón social.';
      this.razonSocialConflictError.set(msg);
      this.messageService.add({ severity: 'warn', summary: 'Razón social duplicada', detail: msg });
      return;
    }

    if (err.status === 400) {
      const msg = err.error?.message ?? err.error?.detail ?? 'Datos del proveedor inválidos.';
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

    this.generalError.set('Error inesperado al guardar el proveedor.');
  }
}

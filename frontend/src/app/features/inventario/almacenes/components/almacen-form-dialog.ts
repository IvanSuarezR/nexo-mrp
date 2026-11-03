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
  FormBuilder,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { DialogModule } from 'primeng/dialog';
import { ToggleSwitchModule } from 'primeng/toggleswitch';
import { Almacen } from '@shared/models/almacen.model';
import { AlmacenesService } from '../services/almacenes.service';

@Component({
  selector: 'app-almacen-form-dialog',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, DialogModule, ToggleSwitchModule],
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
      styleClass="w-full max-w-md mx-4 !rounded-2xl overflow-hidden shadow-2xl"
      [header]="isEditing() ? 'Editar almacén' : 'Nuevo almacén'"
    >
      <form [formGroup]="form" (ngSubmit)="guardar()" class="space-y-4 pt-1">
        
        <!-- Campo Nombre -->
        <div class="space-y-1">
          <label for="almacen-form-dialog-nombre" class="block text-xs font-semibold text-ink">
            Nombre del almacén <span class="text-red-500">*</span>
          </label>
          <input id="almacen-form-dialog-nombre"
            type="text"
            formControlName="nombre"
            maxlength="100"
            placeholder="Ej. Almacén Central de Materia Prima"
            class="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs text-ink placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-brand/20 focus:border-brand focus:bg-white transition-all"
          />
          @if (errorNombre()) {
            <p class="text-meta text-red-600 font-medium flex items-center gap-1">
              <i class="pi pi-exclamation-circle text-meta"></i>
              <span>{{ errorNombre() }}</span>
            </p>
          } @else if (form.get('nombre')?.touched && form.get('nombre')?.invalid) {
            <p class="text-meta text-red-600">
              El nombre es obligatorio (máximo 100 caracteres).
            </p>
          }
        </div>

        <!-- Toggle Activo (Solo en modo edición) -->
        @if (isEditing()) {
          <div class="p-3 bg-slate-50 border border-slate-200/80 rounded-xl space-y-2">
            <div class="flex items-center justify-between">
              <div>
                <span class="text-xs font-semibold text-ink block">
                  Estado del almacén
                </span>
                <span class="text-meta text-muted">
                  {{ form.get('activo')?.value ? 'El almacén está activo y disponible' : 'Almacén inactivo' }}
                </span>
              </div>
              <p-toggleswitch
                formControlName="activo"
                [disabled]="!canDesactivar()"
              />
            </div>

            <!-- Aviso bajo el toggle -->
            <p class="text-meta text-muted flex items-center gap-1.5 pt-1 border-t border-slate-200/60">
              <i class="pi pi-info-circle text-muted text-xs shrink-0"></i>
              <span>No se puede desactivar un almacén con stock disponible.</span>
            </p>

            @if (!canDesactivar()) {
              <p class="text-meta text-amber-600 font-medium">
                No tienes permiso para desactivar almacenes (ALMACENES_DESACTIVAR).
              </p>
            }
          </div>
        }

        <!-- Error 409 del Servidor -->
        @if (serverError()) {
          <div class="p-2.5 bg-red-50 border border-red-200 text-red-700 rounded-lg text-xs flex items-center gap-2">
            <i class="pi pi-exclamation-triangle text-red-600 shrink-0"></i>
            <span>{{ serverError() }}</span>
          </div>
        }

        <!-- Botones de Acción -->
        <div class="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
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
            [disabled]="form.invalid || guardando()"
            class="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold text-brand-contrast bg-brand hover:bg-brand-strong disabled:opacity-50 disabled:cursor-not-allowed rounded-lg shadow-xs transition-all cursor-pointer"
          >
            @if (guardando()) {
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
export class AlmacenFormDialog {
  private readonly fb = inject(FormBuilder);
  private readonly almacenesService = inject(AlmacenesService);

  readonly visible = input<boolean>(false);
  readonly almacen = input<Almacen | null>(null);
  readonly canDesactivar = input<boolean>(false);

  readonly visibleChange = output<boolean>();
  readonly guardadoExitoso = output<{ almacen: Almacen; esNuevo: boolean }>();

  readonly form: FormGroup = this.fb.group({
    nombre: ['', [Validators.required, Validators.maxLength(100)]],
    activo: [true],
  });

  readonly isEditing = signal<boolean>(false);
  readonly guardando = signal<boolean>(false);
  readonly serverError = signal<string | null>(null);
  readonly errorNombre = signal<string | null>(null);

  constructor() {
    effect(() => {
      const isVis = this.visible();
      const alm = this.almacen();

      if (isVis) {
        this.serverError.set(null);
        this.errorNombre.set(null);
        if (alm) {
          this.isEditing.set(true);
          this.form.reset({
            nombre: alm.nombre,
            activo: alm.activo,
          });
        } else {
          this.isEditing.set(false);
          this.form.reset({
            nombre: '',
            activo: true,
          });
        }
      }
    });
  }

  guardar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const nombreRaw = this.form.get('nombre')?.value || '';
    const nombreTrimmed = nombreRaw.trim();
    if (!nombreTrimmed) {
      this.errorNombre.set('El nombre no puede consistir únicamente de espacios.');
      return;
    }

    this.guardando.set(true);
    this.serverError.set(null);
    this.errorNombre.set(null);

    const alm = this.almacen();

    if (alm) {
      // MODO EDICIÓN
      const activo = Boolean(this.form.get('activo')?.value);
      this.almacenesService.updateAlmacen(alm.id, { nombre: nombreTrimmed, activo }).subscribe({
        next: (actualizado) => {
          this.guardando.set(false);
          this.guardadoExitoso.emit({ almacen: actualizado, esNuevo: false });
          this.cerrar();
        },
        error: (err) => {
          this.guardando.set(false);
          console.error('Error al actualizar almacén:', err);
          const msg = err.error?.message || err.error?.error || 'No se pudo actualizar el almacén.';
          this.serverError.set(msg);
        },
      });
    } else {
      // MODO CREACIÓN
      this.almacenesService.createAlmacen({ nombre: nombreTrimmed }).subscribe({
        next: (creado) => {
          this.guardando.set(false);
          this.guardadoExitoso.emit({ almacen: creado, esNuevo: true });
          this.cerrar();
        },
        error: (err) => {
          this.guardando.set(false);
          console.error('Error al crear almacén:', err);
          const msg = err.error?.message || err.error?.error || 'No se pudo registrar el almacén.';
          this.serverError.set(msg);
        },
      });
    }
  }

  cerrar(): void {
    this.visibleChange.emit(false);
    this.form.reset();
    this.serverError.set(null);
    this.errorNombre.set(null);
  }

  onVisibleChange(val: boolean): void {
    if (!val) {
      this.cerrar();
    } else {
      this.visibleChange.emit(true);
    }
  }
}

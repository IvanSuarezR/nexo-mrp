/* ===================================================================
   Página /registro-empresa  –  registro-empresa.ts
   Formulario reactivo en 3 pasos:
     1. Selección de plan
     2. Datos empresa + administrador
     3. Pago simulado + resumen
   =================================================================== */
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import {
  AbstractControl,
  FormBuilder,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { DecimalPipe, NgClass } from '@angular/common';
import { ButtonModule } from 'primeng/button';
import { CardModule } from 'primeng/card';
import { InputTextModule } from 'primeng/inputtext';
import { SelectModule } from 'primeng/select';
import { StepsModule } from 'primeng/steps';
import { MessageModule } from 'primeng/message';
import { ProgressSpinner } from 'primeng/progressspinner';
import { TagModule } from 'primeng/tag';

import { SaasApiService } from '../data/saas-api.service';
import { METODOS_PAGO, PlanSuscripcionResponse } from '../data/saas.models';
import { AuthService } from '@core/auth/auth.service';

/** Validador: contraseña y confirmación deben coincidir */
const passwordMatchValidator: ValidatorFn = (group: AbstractControl): ValidationErrors | null => {
  const pass = group.get('adminPassword')?.value as string;
  const confirm = group.get('adminPasswordConfirm')?.value as string;
  return pass && confirm && pass !== confirm ? { passwordMismatch: true } : null;
};

@Component({
  selector: 'app-registro-empresa',
  standalone: true,
  imports: [
    DecimalPipe,
    NgClass,
    ReactiveFormsModule,
    RouterLink,
    ButtonModule,
    CardModule,
    InputTextModule,
    SelectModule,
    StepsModule,
    MessageModule,
    ProgressSpinner,
    TagModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex-1 flex items-center justify-center px-4 py-12">
      <div class="w-full max-w-2xl">
        <!-- Cabecera -->
        <div class="text-center mb-8">
          <h1 class="text-3xl font-bold text-surface-800 dark:text-surface-100">Crear cuenta empresarial</h1>
          <p class="text-surface-500 mt-1">Configura tu empresa en minutos.</p>
        </div>

        <!-- Pasos visuales -->
        <p-steps
          [model]="stepItems"
          [activeIndex]="paso()"
          [readonly]="true"
          styleClass="mb-8"
        />

        <!-- Formulario en tarjeta -->
        <div class="bg-white dark:bg-surface-800 rounded-2xl shadow-lg border border-surface-200 dark:border-surface-700 p-8">

          <!-- ─── PASO 1: Selección de plan ─── -->
          @if (paso() === 0) {
            <h2 class="text-xl font-semibold text-surface-700 dark:text-surface-200 mb-6">Selecciona tu plan</h2>
            @if (planesLoading()) {
              <div class="flex justify-center py-10"><p-progress-spinner strokeWidth="4"/></div>
            }
            @if (!planesLoading()) {
              <div role="radiogroup" aria-label="Planes de suscripción" class="grid gap-3">
                @for (plan of planes(); track plan.id; let i = $index) {
                  <div
                    role="radio"
                    [attr.aria-checked]="planSeleccionado()?.id === plan.id"
                    [attr.tabindex]="isPlanFocused(plan, i)"
                    [attr.aria-label]="plan.nombre + ', ' + (plan.precioMensual | number:'1.0-0') + ' dólares al mes'"
                    data-radio-plan
                    class="border-2 rounded-xl p-4 cursor-pointer transition-all flex items-center justify-between focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 focus-visible:ring-offset-2"
                    [ngClass]="planSeleccionado()?.id === plan.id
                      ? 'border-blue-600 bg-blue-50/70 shadow-sm ring-1 ring-blue-500/30'
                      : 'border-slate-200 hover:border-blue-300 bg-white'"
                    (click)="seleccionarPlan(plan)"
                    (keydown)="onKeydownPlanes($event, i)"
                  >
                    <div class="flex items-center gap-3">
                      <div class="w-5 h-5 rounded-full border-2 flex items-center justify-center shrink-0 transition-colors"
                           [ngClass]="planSeleccionado()?.id === plan.id
                             ? 'border-blue-600 bg-blue-600' : 'border-slate-300'">
                        @if (planSeleccionado()?.id === plan.id) {
                          <div class="w-2 h-2 rounded-full bg-white"></div>
                        }
                      </div>
                      <div>
                        <p class="font-semibold text-slate-800" [class.text-blue-700]="planSeleccionado()?.id === plan.id">
                          {{ plan.nombre }}
                        </p>
                        <p class="text-sm text-slate-500">
                          {{ plan.maxUsuarios ?? '∞' }} usuarios ·
                          {{ plan.maxArticulos ?? '∞' }} artículos ·
                          {{ plan.maxAlmacenes ?? '∞' }} almacenes
                        </p>
                      </div>
                    </div>
                    <span class="font-bold text-blue-600 text-lg">&#36;{{ plan.precioMensual | number:'1.0-0' }}/mes</span>
                  </div>
                }
              </div>
              <div class="mt-6 flex justify-end">
                <p-button
                  label="Continuar"
                  [disabled]="!planSeleccionado()"
                  (onClick)="siguientePaso()"
                />
              </div>
            }
          }

          <!-- ─── PASO 2: Datos empresa + admin ─── -->
          @if (paso() === 1) {
            <form [formGroup]="empresaForm">
              <h2 class="text-xl font-semibold text-slate-800 dark:text-surface-200 mb-4">Datos de la empresa</h2>
              <div class="grid grid-cols-1 sm:grid-cols-2 gap-4 mb-6">
                <div class="sm:col-span-2 flex flex-col gap-1">
                  <label for="razonSocial" class="text-sm font-medium text-slate-600 dark:text-surface-300">Razón social *</label>
                  <input id="razonSocial" pInputText formControlName="razonSocial" placeholder="Ej. Industrias Alfa S.R.L." class="w-full"/>
                  @if (f['razonSocial'].invalid && f['razonSocial'].touched) {
                    <small class="text-red-500">La razón social es obligatoria.</small>
                  }
                </div>
                <div class="flex flex-col gap-1">
                  <label for="nit" class="text-sm font-medium text-slate-600 dark:text-surface-300">NIT *</label>
                  <input id="nit" pInputText formControlName="nit" placeholder="Ej. 1234567890" class="w-full"/>
                  @if (f['nit'].invalid && f['nit'].touched) {
                    <small class="text-red-500">El NIT es obligatorio.</small>
                  }
                </div>
                <div class="flex flex-col gap-1">
                  <label for="tipoRubro" class="text-sm font-medium text-slate-600 dark:text-surface-300">Tipo de rubro</label>
                  <input id="tipoRubro" pInputText formControlName="tipoRubro" placeholder="Ej. MANUFACTURA" class="w-full"/>
                </div>
              </div>

              <h2 class="text-xl font-semibold text-slate-800 dark:text-surface-200 mb-4">Administrador de la cuenta</h2>
              <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div class="flex flex-col gap-1">
                  <label for="adminNombre" class="text-sm font-medium text-slate-600 dark:text-surface-300">Nombre *</label>
                  <input id="adminNombre" pInputText formControlName="adminNombre" placeholder="Nombre" class="w-full"/>
                  @if (f['adminNombre'].invalid && f['adminNombre'].touched) {
                    <small class="text-red-500">El nombre es obligatorio.</small>
                  }
                </div>
                <div class="flex flex-col gap-1">
                  <label for="adminApellido" class="text-sm font-medium text-slate-600 dark:text-surface-300">Apellido *</label>
                  <input id="adminApellido" pInputText formControlName="adminApellido" placeholder="Apellido" class="w-full"/>
                  @if (f['adminApellido'].invalid && f['adminApellido'].touched) {
                    <small class="text-red-500">El apellido es obligatorio.</small>
                  }
                </div>
                <div class="sm:col-span-2 flex flex-col gap-1">
                  <label for="adminEmail" class="text-sm font-medium text-slate-600 dark:text-surface-300">Correo electrónico *</label>
                  <input id="adminEmail" pInputText formControlName="adminEmail" type="email" placeholder="admin@empresa.com" class="w-full"/>
                  @if (f['adminEmail'].invalid && f['adminEmail'].touched) {
                    <small class="text-red-500">Ingresa un correo válido.</small>
                  }
                </div>
                <div class="flex flex-col gap-1">
                  <label for="adminPassword" class="text-sm font-medium text-slate-600 dark:text-surface-300">Contraseña * (mín. 8 caracteres)</label>
                  <input id="adminPassword" pInputText formControlName="adminPassword" type="password" placeholder="••••••••" class="w-full"/>
                  @if (f['adminPassword'].invalid && f['adminPassword'].touched) {
                    <small class="text-red-500">Mínimo 8 caracteres.</small>
                  }
                </div>
                <div class="flex flex-col gap-1">
                  <label for="adminPasswordConfirm" class="text-sm font-medium text-slate-600 dark:text-surface-300">Confirmar contraseña *</label>
                  <input id="adminPasswordConfirm" pInputText formControlName="adminPasswordConfirm" type="password" placeholder="••••••••" class="w-full"/>
                  @if (empresaForm.errors?.['passwordMismatch'] && f['adminPasswordConfirm'].touched) {
                    <small class="text-red-500">Las contraseñas no coinciden.</small>
                  }
                </div>
                <div class="sm:col-span-2 flex flex-col gap-1">
                  <label for="adminTelefono" class="text-sm font-medium text-slate-600 dark:text-surface-300">Teléfono (opcional)</label>
                  <input id="adminTelefono" pInputText formControlName="adminTelefono" placeholder="+591 7XXXXXXX" class="w-full"/>
                </div>
              </div>
            </form>
            <div class="mt-6 flex justify-between">
              <p-button label="Atrás" severity="secondary" outlined (onClick)="pasoAnterior()"/>
              <p-button
                label="Continuar"
                [disabled]="empresaForm.invalid"
                (onClick)="siguientePasoEmpresa()"
              />
            </div>
          }

          <!-- ─── PASO 3: Pago simulado ─── -->
          @if (paso() === 2) {
            <!-- Resumen del plan elegido -->
            @if (planSeleccionado(); as plan) {
              <div class="bg-blue-50/70 border border-blue-200 rounded-xl p-4 mb-6 flex items-center justify-between">
                <div>
                  <p class="text-sm text-slate-500">Plan seleccionado</p>
                  <p class="font-semibold text-slate-800 text-lg">{{ plan.nombre }}</p>
                </div>
                <span class="text-2xl font-bold text-blue-600">&#36;{{ plan.precioMensual | number:'1.0-0' }}/mes</span>
              </div>
            }

            <form [formGroup]="pagoForm">
              <h2 class="text-xl font-semibold text-surface-700 dark:text-surface-200 mb-4">Método de pago</h2>
              <div role="radiogroup" aria-label="Métodos de pago" class="grid gap-3 mb-6">
                @for (metodo of metodosPago; track metodo.value; let i = $index) {
                  <div
                    role="radio"
                    [attr.aria-checked]="pf['metodoPago'].value === metodo.value"
                    [attr.tabindex]="isMetodoFocused(metodo.value, i)"
                    [attr.aria-label]="metodo.label"
                    data-radio-metodo
                    class="border-2 rounded-xl p-4 cursor-pointer transition-all flex items-center gap-3 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 focus-visible:ring-offset-2"
                    [ngClass]="pf['metodoPago'].value === metodo.value
                      ? 'border-blue-600 bg-blue-50/70 shadow-sm ring-1 ring-blue-500/30'
                      : 'border-slate-200 hover:border-blue-300 bg-white'"
                    (click)="seleccionarMetodoPago(metodo.value)"
                    (keydown)="onKeydownMetodos($event, i)"
                  >
                    <div class="w-4 h-4 rounded-full border-2 flex items-center justify-center"
                         [ngClass]="pf['metodoPago'].value === metodo.value
                           ? 'border-blue-600' : 'border-slate-300'">
                      @if (pf['metodoPago'].value === metodo.value) {
                        <div class="w-2 h-2 rounded-full bg-blue-600"></div>
                      }
                    </div>
                    <span class="font-medium text-slate-700 dark:text-surface-200">{{ metodo.label }}</span>
                  </div>
                }
              </div>

              <div class="flex flex-col gap-1 mb-4">
                <label for="referenciaPago" class="text-sm font-medium text-surface-600 dark:text-surface-300">
                  Referencia de pago *
                  <span class="text-surface-400 ml-1">(código de transacción o voucher)</span>
                </label>
                <input
                  id="referenciaPago"
                  pInputText
                  formControlName="referenciaPago"
                  placeholder="Ej. TX-98765432"
                  class="w-full"
                />
                @if (pf['referenciaPago'].invalid && pf['referenciaPago'].touched) {
                  <small class="text-red-500">La referencia es obligatoria.</small>
                }
                <small class="text-surface-400 text-xs">
                  💡 Demo: una referencia con "RECHAZAR" simula pago rechazado.
                </small>
              </div>
            </form>

            <!-- Error del backend -->
            @if (errorMsg()) {
              <div class="bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 rounded-xl p-4 mb-4">
                <p class="text-red-600 dark:text-red-400 font-medium text-sm">{{ errorMsg() }}</p>
              </div>
            }

            <div class="flex justify-between mt-6">
              <p-button label="Atrás" severity="secondary" outlined (onClick)="pasoAnterior()" [disabled]="enviando()"/>
              <p-button
                label="Crear empresa y pagar"
                [loading]="enviando()"
                [disabled]="pagoForm.invalid || enviando()"
                (onClick)="enviar()"
              />
            </div>
          }
        </div>

        <p class="text-center text-surface-400 text-sm mt-6">
          ¿Ya tienes cuenta? <a routerLink="/login" class="text-primary-600 hover:underline">Inicia sesión</a>
        </p>
      </div>
    </div>
  `,
})
export class RegistroEmpresaPage implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly fb = inject(FormBuilder);

  readonly paso = signal(0);
  readonly enviando = signal(false);
  readonly errorMsg = signal<string | null>(null);
  readonly planes = signal<PlanSuscripcionResponse[]>([]);
  readonly planesLoading = signal(true);
  readonly planSeleccionado = signal<PlanSuscripcionResponse | null>(null);

  readonly metodosPago = METODOS_PAGO;

  readonly stepItems = [
    { label: 'Plan' },
    { label: 'Empresa' },
    { label: 'Pago' },
  ];

  readonly empresaForm: FormGroup = this.fb.group(
    {
      razonSocial: ['', [Validators.required, Validators.maxLength(150)]],
      nit: ['', Validators.required],
      tipoRubro: [''],
      adminNombre: ['', [Validators.required, Validators.maxLength(100)]],
      adminApellido: ['', [Validators.required, Validators.maxLength(100)]],
      adminEmail: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
      adminPassword: ['', [Validators.required, Validators.minLength(8)]],
      adminPasswordConfirm: ['', Validators.required],
      adminTelefono: [''],
    },
    { validators: passwordMatchValidator }
  );

  readonly pagoForm: FormGroup = this.fb.group({
    metodoPago: ['TARJETA', Validators.required],
    referenciaPago: ['', Validators.required],
  });

  get f() { return this.empresaForm.controls; }
  get pf() { return this.pagoForm.controls; }

  ngOnInit(): void {
    this.api.getPlanes().subscribe({
      next: (data) => {
        this.planes.set(data);
        this.planesLoading.set(false);
        // Preseleccionar plan desde ?plan=<id> y reaccionar a cambios
        this.route.queryParamMap.subscribe((params) => {
          const planIdParam = params.get('plan');
          if (planIdParam) {
            const planPrev = data.find((p) => p.id === Number(planIdParam));
            if (planPrev) this.planSeleccionado.set(planPrev);
          }
        });
      },
      error: () => this.planesLoading.set(false),
    });
  }

  seleccionarPlan(plan: PlanSuscripcionResponse): void {
    this.planSeleccionado.set(plan);
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { plan: plan.id },
      queryParamsHandling: 'merge',
    });
  }

  isPlanFocused(plan: PlanSuscripcionResponse, index: number): number {
    const sel = this.planSeleccionado();
    if (sel) {
      return sel.id === plan.id ? 0 : -1;
    }
    return index === 0 ? 0 : -1;
  }

  onKeydownPlanes(event: KeyboardEvent, index: number): void {
    const list = this.planes();
    if (!list.length) return;

    if (event.key === 'ArrowDown' || event.key === 'ArrowRight') {
      event.preventDefault();
      const nextIndex = (index + 1) % list.length;
      this.seleccionarPlan(list[nextIndex]);
      setTimeout(() => {
        const radios = document.querySelectorAll<HTMLElement>('[data-radio-plan]');
        radios[nextIndex]?.focus();
      });
    } else if (event.key === 'ArrowUp' || event.key === 'ArrowLeft') {
      event.preventDefault();
      const prevIndex = (index - 1 + list.length) % list.length;
      this.seleccionarPlan(list[prevIndex]);
      setTimeout(() => {
        const radios = document.querySelectorAll<HTMLElement>('[data-radio-plan]');
        radios[prevIndex]?.focus();
      });
    } else if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      this.seleccionarPlan(list[index]);
    }
  }

  isMetodoFocused(metodoValue: string, index: number): number {
    const actual = this.pf['metodoPago']?.value;
    if (actual) {
      return actual === metodoValue ? 0 : -1;
    }
    return index === 0 ? 0 : -1;
  }

  seleccionarMetodoPago(metodoValue: string): void {
    this.pagoForm.get('metodoPago')?.setValue(metodoValue);
  }

  onKeydownMetodos(event: KeyboardEvent, index: number): void {
    const list = this.metodosPago;
    if (!list.length) return;

    if (event.key === 'ArrowDown' || event.key === 'ArrowRight') {
      event.preventDefault();
      const nextIndex = (index + 1) % list.length;
      this.seleccionarMetodoPago(list[nextIndex].value);
      setTimeout(() => {
        const radios = document.querySelectorAll<HTMLElement>('[data-radio-metodo]');
        radios[nextIndex]?.focus();
      });
    } else if (event.key === 'ArrowUp' || event.key === 'ArrowLeft') {
      event.preventDefault();
      const prevIndex = (index - 1 + list.length) % list.length;
      this.seleccionarMetodoPago(list[prevIndex].value);
      setTimeout(() => {
        const radios = document.querySelectorAll<HTMLElement>('[data-radio-metodo]');
        radios[prevIndex]?.focus();
      });
    } else if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      this.seleccionarMetodoPago(list[index].value);
    }
  }

  siguientePaso(): void {
    if (this.planSeleccionado()) this.paso.set(1);
  }

  siguientePasoEmpresa(): void {
    this.empresaForm.markAllAsTouched();
    if (this.empresaForm.valid) this.paso.set(2);
  }

  pasoAnterior(): void {
    this.paso.update((p) => Math.max(0, p - 1));
    this.errorMsg.set(null);
  }

  enviar(): void {
    this.pagoForm.markAllAsTouched();
    const plan = this.planSeleccionado();
    if (!plan || this.pagoForm.invalid || this.empresaForm.invalid) return;

    this.enviando.set(true);
    this.errorMsg.set(null);

    const f = this.empresaForm.value as {
      razonSocial: string; nit: string; tipoRubro: string;
      adminNombre: string; adminApellido: string; adminEmail: string;
      adminPassword: string; adminTelefono: string;
    };
    const pf = this.pagoForm.value as { metodoPago: string; referenciaPago: string };

    this.api.registrarEmpresa({
      nit: f.nit,
      razonSocial: f.razonSocial,
      tipoRubro: f.tipoRubro || undefined,
      planId: plan.id,
      metodoPago: pf.metodoPago,
      referenciaPago: pf.referenciaPago,
      adminNombre: f.adminNombre,
      adminApellido: f.adminApellido,
      adminEmail: f.adminEmail,
      adminPassword: f.adminPassword,
      adminTelefono: f.adminTelefono || undefined,
    }).subscribe({
      next: (loginRes) => {
        // Reutiliza el mismo mecanismo que AuthService.login() vía setSession()
        this.auth.setSession(loginRes);
        this.enviando.set(false);
        void this.router.navigate(['/dashboard']);
      },
      error: (err) => {
        this.enviando.set(false);
        const detail = err?.error?.detail as string | undefined;
        const status = err?.status as number | undefined;
        if (status === 409) {
          this.errorMsg.set(detail ?? 'El NIT o el correo ya están registrados.');
        } else if (status === 400) {
          this.errorMsg.set(detail ?? 'Error de validación o pago rechazado.');
        } else {
          this.errorMsg.set('Error inesperado. Intenta de nuevo.');
        }
      },
    });
  }
}

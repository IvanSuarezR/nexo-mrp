import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../../../core/auth/auth.service';
import { LoginResponse } from '../../../core/auth/auth.models';
import { SaasApiService } from '../data/saas-api.service';

interface RegistroEmpresaPayload {
  nit: string;
  razonSocial: string;
  tipoRubro: string;
  moneda: string;
  adminNombre: string;
  adminApellido: string;
  adminEmail: string;
  adminPassword: string;
  planId: number;
  periodicidad: 'MENSUAL' | 'ANUAL';
  metodoPago: string;
  referenciaPago: string;
  comprobantePago: string;
}

@Component({
  selector: 'app-registro-empresa',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="min-h-screen w-full flex items-center justify-center bg-slate-50 text-slate-800 font-sans selection:bg-emerald-400 selection:text-slate-950 p-4 sm:p-6"
    >
      <!-- Contenedor Centrado -->
      <div class="w-full max-w-md mx-auto flex flex-col items-center">
        <!-- Tarjeta del Formulario -->
        <div
          class="w-full bg-white border border-slate-200/80 rounded-3xl p-8 sm:p-10 shadow-xl shadow-slate-200/50"
        >
          <!-- Indicador de Pasos Katana MRP -->
          <div class="flex items-center justify-center gap-2 mb-6">
            <span
              class="w-8 h-1.5 rounded-full transition-all duration-300"
              [class]="pasoActual() === 1 ? 'bg-emerald-500 w-10' : 'bg-slate-200'"
            ></span>
            <span
              class="w-8 h-1.5 rounded-full transition-all duration-300"
              [class]="pasoActual() === 2 ? 'bg-emerald-500 w-10' : 'bg-slate-200'"
            ></span>
          </div>

          <div class="text-center mb-6">
            @if (pasoActual() === 1) {
              <h1 class="text-2xl sm:text-3xl font-black text-slate-900 tracking-tight">
                Crea tu cuenta
              </h1>
              <p class="text-xs text-slate-500 mt-1">Paso 1 de 2: Información del administrador</p>
            } @else {
              <h1 class="text-2xl sm:text-3xl font-black text-slate-900 tracking-tight">
                Tu empresa
              </h1>
              <p class="text-xs text-slate-500 mt-1">
                Paso 2 de 2: Configura tu espacio de trabajo MRP
              </p>
            }
          </div>

          @if (errorMensaje()) {
            <div
              class="mb-5 p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs font-medium flex items-center gap-2"
            >
              <i class="pi pi-exclamation-circle text-rose-600"></i>
              <span>{{ errorMensaje() }}</span>
            </div>
          }

          <form [formGroup]="form" class="space-y-4">
            <!-- ===================== PASO 1: USUARIO ===================== -->
            @if (pasoActual() === 1) {
              <div class="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
                <div>
                  <label for="adminNombre" class="block text-xs font-bold text-slate-700 mb-1">
                    Nombre *
                  </label>
                  <input
                    id="adminNombre"
                    type="text"
                    formControlName="adminNombre"
                    placeholder="Ej. Carlos"
                    class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 transition-all"
                  />
                </div>
                <div>
                  <label for="adminApellido" class="block text-xs font-bold text-slate-700 mb-1">
                    Apellidos *
                  </label>
                  <input
                    id="adminApellido"
                    type="text"
                    formControlName="adminApellido"
                    placeholder="Ej. Méndez"
                    class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 transition-all"
                  />
                </div>
              </div>

              <div>
                <label for="adminEmail" class="block text-xs font-bold text-slate-700 mb-1">
                  Correo de trabajo *
                </label>
                <input
                  id="adminEmail"
                  type="email"
                  formControlName="adminEmail"
                  placeholder="carlos@tuempresa.com"
                  class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 transition-all"
                />
              </div>

              <div>
                <label for="adminPassword" class="block text-xs font-bold text-slate-700 mb-1">
                  Contraseña *
                </label>
                <input
                  id="adminPassword"
                  type="password"
                  formControlName="adminPassword"
                  placeholder="Mínimo 8 caracteres"
                  class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 transition-all"
                />
              </div>

              <div class="pt-2">
                <button
                  type="button"
                  (click)="avanzarPaso2()"
                  [disabled]="isPaso1Invalido()"
                  class="w-full py-3.5 rounded-xl bg-[#27e3ab] hover:bg-[#20cf9b] text-slate-950 font-black text-xs sm:text-sm shadow-lg shadow-emerald-500/20 transition-all disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer flex items-center justify-center gap-2"
                >
                  <span>Continuar a datos de empresa</span>
                  <i class="pi pi-arrow-right text-xs"></i>
                </button>
              </div>
            }

            <!-- ===================== PASO 2: EMPRESA ===================== -->
            @if (pasoActual() === 2) {
              <div>
                <label for="razonSocial" class="block text-xs font-bold text-slate-700 mb-1">
                  Nombre de la empresa *
                </label>
                <input
                  id="razonSocial"
                  type="text"
                  formControlName="razonSocial"
                  placeholder="Ej. Industrias META"
                  class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 transition-all"
                />
              </div>

              <div>
                <label for="tipoRubro" class="block text-xs font-bold text-slate-700 mb-1">
                  Rubro de manufactura *
                </label>
                <select
                  id="tipoRubro"
                  formControlName="tipoRubro"
                  class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 transition-all"
                >
                  <option value="MANUFACTURA">Manufactura general</option>
                  <option value="ALIMENTOS_BEBIDAS">Alimentos y Bebidas</option>
                  <option value="CARPINTERIA_MUEBLES">Madera y Muebles</option>
                  <option value="TEXTIL_CONFECCION">Textil y Confección</option>
                  <option value="METALMECANICA">Metalmecánica</option>
                  <option value="QUIMICA_FARMACEUTICA">Química y Cosmética</option>
                  <option value="ELECTRONICA">Electrónica y Ensamblaje</option>
                </select>
              </div>

              <div class="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
                <div>
                  <label for="nit" class="block text-xs font-bold text-slate-700 mb-1">
                    NIT / Tax ID (Opcional)
                  </label>
                  <input
                    id="nit"
                    type="text"
                    formControlName="nit"
                    placeholder="Ej. 1023456701"
                    class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 transition-all"
                  />
                </div>
                <div>
                  <label for="moneda" class="block text-xs font-bold text-slate-700 mb-1">
                    Moneda base *
                  </label>
                  <select
                    id="moneda"
                    formControlName="moneda"
                    class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 transition-all"
                  >
                    <option value="BOB">BOB - Boliviano</option>
                    <option value="USD">USD - Dólar ($)</option>
                    <option value="EUR">EUR - Euro (€)</option>
                  </select>
                </div>
              </div>

              <div class="pt-2 flex flex-col gap-2.5">
                <button
                  type="button"
                  (click)="enviarRegistro()"
                  [disabled]="form.invalid || cargando()"
                  class="w-full py-3.5 rounded-xl bg-[#27e3ab] hover:bg-[#20cf9b] text-slate-950 font-black text-xs sm:text-sm shadow-lg shadow-emerald-500/20 transition-all disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer flex items-center justify-center gap-2"
                >
                  @if (cargando()) {
                    <i class="pi pi-spin pi-spinner text-xs"></i>
                    <span>Configurando tu empresa...</span>
                  } @else {
                    <span>Comenzar prueba gratis de 14 días</span>
                    <i class="pi pi-arrow-right text-xs"></i>
                  }
                </button>

                <button
                  type="button"
                  (click)="volverPaso1()"
                  [disabled]="cargando()"
                  class="w-full py-2 text-xs font-semibold text-slate-500 hover:text-slate-700 transition cursor-pointer"
                >
                  ← Volver a datos personales
                </button>
              </div>
            }

            <p class="text-[11px] text-slate-400 text-center pt-1 leading-normal">
              Al registrarte aceptas nuestros Términos de Servicio y Privacidad.
            </p>
          </form>

          <div class="mt-6 pt-5 border-t border-slate-100 text-center text-xs text-slate-500">
            <span>¿Ya tienes cuenta? </span>
            <a routerLink="/login" class="font-bold text-emerald-600 hover:text-emerald-700">
              Iniciar sesión →
            </a>
          </div>
        </div>

        <!-- Footer discreto inferior -->
        <div class="mt-6 text-center text-[11px] text-slate-400">
          &copy; 2026 NexoMRP. Todos los derechos reservados.
        </div>
      </div>
    </div>
  `,
})
export class RegistroEmpresaPage implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(SaasApiService);
  private readonly auth = inject(AuthService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  readonly pasoActual = signal<1 | 2>(1);
  readonly cargando = signal(false);
  readonly errorMensaje = signal<string | null>(null);

  readonly form: FormGroup = this.fb.group({
    // Paso 1: Usuario
    adminNombre: ['', [Validators.required, Validators.minLength(2)]],
    adminApellido: ['', [Validators.required, Validators.minLength(2)]],
    adminEmail: ['', [Validators.required, Validators.email]],
    adminPassword: ['', [Validators.required, Validators.minLength(8)]],

    // Paso 2: Empresa
    razonSocial: ['', [Validators.required, Validators.minLength(3)]],
    tipoRubro: ['MANUFACTURA', [Validators.required]],
    nit: [''],
    moneda: ['BOB', [Validators.required]],
  });

  ngOnInit(): void {
    this.route.queryParams.subscribe((params) => {
      if (params['email']) {
        this.form.patchValue({ adminEmail: params['email'] });
      }
    });
  }

  isPaso1Invalido(): boolean {
    const f = this.form;
    return (
      (f.get('adminNombre')?.invalid ||
        f.get('adminApellido')?.invalid ||
        f.get('adminEmail')?.invalid ||
        f.get('adminPassword')?.invalid) ??
      true
    );
  }

  avanzarPaso2(): void {
    if (this.isPaso1Invalido()) {
      this.form.markAllAsTouched();
      return;
    }
    this.errorMensaje.set(null);
    this.pasoActual.set(2);
  }

  volverPaso1(): void {
    this.errorMensaje.set(null);
    this.pasoActual.set(1);
  }

  enviarRegistro(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.cargando.set(true);
    this.errorMensaje.set(null);

    const val = this.form.value;

    const request: RegistroEmpresaPayload = {
      nit: val.nit && typeof val.nit === 'string' && val.nit.trim() ? val.nit.trim() : '0',
      razonSocial: val.razonSocial ? val.razonSocial.trim() : '',
      tipoRubro: val.tipoRubro,
      moneda: val.moneda,
      adminNombre: val.adminNombre ? val.adminNombre.trim() : '',
      adminApellido: val.adminApellido ? val.adminApellido.trim() : '',
      adminEmail: val.adminEmail ? val.adminEmail.trim().toLowerCase() : '',
      adminPassword: val.adminPassword,
      planId: 4,
      periodicidad: 'MENSUAL',
      metodoPago: 'TRIAL_14_DIAS',
      referenciaPago: 'NEXO_MRP_TRIAL_14_DIAS',
      comprobantePago: 'NEXO_MRP_TRIAL_14_DIAS',
    };

    this.api.registrarEmpresa(request).subscribe({
      next: (res: LoginResponse) => {
        this.cargando.set(false);
        if (res?.accessToken) {
          this.auth.setSession(res);
          this.router.navigate(['/dashboard']);
        } else {
          this.router.navigate(['/login'], { queryParams: { registrado: 'ok' } });
        }
      },
      error: (err: HttpErrorResponse) => {
        this.cargando.set(false);
        this.errorMensaje.set(
          err?.error?.message || 'Error al registrar la empresa. Verifica los datos ingresados.',
        );
      },
    });
  }
}

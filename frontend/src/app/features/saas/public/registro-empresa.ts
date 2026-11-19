import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { LoginResponse } from '../../../core/auth/auth.models';
import { SaasApiService } from '../data/saas-api.service';
import { PeriodicidadSaas, PlanSuscripcionResponse, RegistroEmpresaRequest } from '../data/saas.models';

@Component({
  selector: 'app-registro-empresa',
  standalone: true,
  imports: [DecimalPipe, ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main
      class="relative min-h-screen w-full flex items-center justify-center overflow-hidden bg-slate-50 px-4 py-10 text-slate-800 font-sans selection:bg-blue-400 selection:text-slate-950"
    >
      <div
        class="pointer-events-none absolute inset-0 bg-[radial-gradient(ellipse_at_top,rgba(37,99,235,0.14),transparent_55%)]"
      ></div>
      <div
        class="pointer-events-none absolute inset-0 bg-[linear-gradient(to_right,rgba(148,163,184,0.12)_1px,transparent_1px),linear-gradient(to_bottom,rgba(148,163,184,0.12)_1px,transparent_1px)] [background-size:48px_48px] [mask-image:radial-gradient(ellipse_at_center,black,transparent_75%)]"
      ></div>

      <div class="relative z-10 w-full max-w-lg mx-auto flex flex-col items-center">
        <a routerLink="/" class="mb-6 inline-flex items-center">
          <img src="logo-nexo.png" alt="NexoMRP" class="h-10 w-auto object-contain" />
        </a>

        <section
          class="w-full rounded-2xl border border-slate-100 bg-white p-7 shadow-xl shadow-slate-200/50 sm:p-10"
        >
          @if (paso() === 1) {
            <header class="mb-8">
              <h1 class="text-3xl font-bold tracking-tight text-slate-900">Crea tu cuenta</h1>
              <p class="mt-2 text-sm text-slate-500">
                Comienza a planificar tu manufactura hoy mismo.
              </p>
            </header>
            @if (planElegido(); as plan) {
              <div class="mb-6 rounded-2xl border border-blue-200 bg-blue-50 p-4 text-sm text-blue-900">
                <p class="font-bold">Plan elegido: {{ plan.nombre }} · USD {{ precioElegido() | number: '1.2-2' }} / {{ periodoElegido() === 'ANUAL' ? 'año' : 'mes' }}</p>
                <p class="mt-1 text-xs text-blue-800">
                  Primero creas tu cuenta con 14 días gratis; al terminar te llevamos a confirmar el pago con tarjeta o QR.
                </p>
              </div>
            }

            <form [formGroup]="form" (ngSubmit)="avanzar()" class="space-y-5">
              <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <label class="space-y-1.5 text-sm font-medium text-slate-700">
                  <span>Nombre *</span>
                  <input class="campo" formControlName="adminNombre" placeholder="Ej. Carlos" autocomplete="given-name" />
                  @if (f.adminNombre.touched && f.adminNombre.invalid) {
                    <small class="error">Ingresa tu nombre.</small>
                  }
                </label>
                <label class="space-y-1.5 text-sm font-medium text-slate-700">
                  <span>Apellidos *</span>
                  <input class="campo" formControlName="adminApellido" placeholder="Ej. Méndez" autocomplete="family-name" />
                  @if (f.adminApellido.touched && f.adminApellido.invalid) {
                    <small class="error">Ingresa tus apellidos.</small>
                  }
                </label>
              </div>
              <label class="block space-y-1.5 text-sm font-medium text-slate-700">
                <span>Correo de trabajo *</span>
                <input class="campo" type="email" formControlName="adminEmail" placeholder="tu-correo@empresa.com" autocomplete="email" />
                @if (f.adminEmail.touched && f.adminEmail.invalid) {
                  <small class="error">Ingresa un correo válido.</small>
                }
              </label>
              <label class="block space-y-1.5 text-sm font-medium text-slate-700">
                <span>Contraseña *</span>
                <input class="campo" type="password" formControlName="adminPassword" autocomplete="new-password" />
                @if (f.adminPassword.touched && f.adminPassword.invalid) {
                  <small class="error">Usa al menos 8 caracteres.</small>
                }
              </label>

              @if (errorMensaje()) {
                <p role="alert" class="rounded-xl bg-rose-50 p-3 text-sm text-rose-700">{{ errorMensaje() }}</p>
              }

              <button class="w-full rounded-xl bg-gradient-to-r from-blue-600 to-cyan-600 px-5 py-3.5 font-semibold text-white shadow-md shadow-blue-500/20 transition hover:from-blue-500 hover:to-cyan-500 disabled:cursor-not-allowed disabled:opacity-50" type="submit">
                {{ planElegido() ? 'Continuar con los datos de la empresa →' : 'Comenzar prueba gratis de 14 días →' }}
              </button>
            </form>
            <p class="mt-4 text-center text-xs text-slate-500">
              Al registrarte aceptas los términos de uso y la política de privacidad del servicio.
            </p>
          } @else {
            <div class="mb-7 flex gap-2" aria-label="Paso 2 de 2">
              <span class="h-1.5 flex-1 rounded-full bg-blue-600"></span>
              <span class="h-1.5 flex-1 rounded-full bg-blue-600"></span>
            </div>
            <header class="mb-8">
              <h1 class="text-3xl font-bold tracking-tight text-slate-900">Tu fábrica o empresa</h1>
              <p class="mt-2 text-sm text-slate-500">Paso 2 de 2: Configura tu espacio de trabajo MRP</p>
            </header>
            @if (planElegido(); as plan) {
              <div class="mb-6 rounded-2xl border border-blue-200 bg-blue-50 p-4 text-sm text-blue-900">
                <p class="font-bold">Plan elegido: {{ plan.nombre }} · USD {{ precioElegido() | number: '1.2-2' }} / {{ periodoElegido() === 'ANUAL' ? 'año' : 'mes' }}</p>
                <p class="mt-1 text-xs text-blue-800">
                  Primero creas tu cuenta con 14 días gratis; al terminar te llevamos a confirmar el pago con tarjeta o QR.
                </p>
              </div>
            }

            <form [formGroup]="form" (ngSubmit)="enviarRegistro()" class="space-y-5">
              <label class="block space-y-1.5 text-sm font-medium text-slate-700">
                <span class="whitespace-nowrap">Nombre de la empresa o fábrica *</span>
                <input class="campo" formControlName="razonSocial" placeholder="Ej. Industrias META" autocomplete="organization" />
                @if (f.razonSocial.touched && f.razonSocial.invalid) {
                  <small class="error">Ingresa al menos 3 caracteres.</small>
                }
              </label>
              <label class="block space-y-1.5 text-sm font-medium text-slate-700">
                <span class="whitespace-nowrap">NIT *</span>
                <input class="campo" type="text" inputmode="numeric" maxlength="12" formControlName="nit" placeholder="Ej. 1234567890" autocomplete="off" (input)="limpiarErrorNit()" />
                @if (f.nit.touched && f.nit.hasError('required')) {
                  <small class="error">El NIT es obligatorio.</small>
                } @else if (f.nit.touched && f.nit.hasError('pattern')) {
                  <small class="error">Ingresa solo dígitos, entre 7 y 12 caracteres.</small>
                }
                @if (nitErrorMensaje()) {
                  <small class="error">{{ nitErrorMensaje() }}</small>
                }
              </label>
              <label class="block space-y-1.5 text-sm font-medium text-slate-700">
                <span class="whitespace-nowrap">Ciudad *</span>
                <input class="campo" formControlName="ciudad" list="ciudades-registro" placeholder="Ej. Santa Cruz de la Sierra" autocomplete="address-level2" />
                <datalist id="ciudades-registro">
                  @for (ciudad of ciudades; track ciudad) {
                    <option [value]="ciudad"></option>
                  }
                </datalist>
                @if (f.ciudad.touched && f.ciudad.invalid) {
                  <small class="error">Indica la ciudad de la empresa.</small>
                }
              </label>
              <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <label class="space-y-1.5 text-sm font-medium text-slate-700">
                  <span>Correo de la empresa *</span>
                  <input class="campo" type="email" formControlName="correoEmpresa" placeholder="contacto@empresa.com" autocomplete="email" />
                  @if (f.correoEmpresa.touched && f.correoEmpresa.invalid) {
                    <small class="error">Ingresa un correo válido.</small>
                  }
                </label>
                <label class="space-y-1.5 text-sm font-medium text-slate-700">
                  <span>Teléfono de la empresa *</span>
                  <input class="campo" type="tel" formControlName="telefonoEmpresa" placeholder="Ej. +591 3 3456789" autocomplete="tel" />
                  @if (f.telefonoEmpresa.touched && f.telefonoEmpresa.invalid) {
                    <small class="error">Usa dígitos, espacios, +, - o paréntesis (mínimo 6).</small>
                  }
                </label>
              </div>
              <label class="block space-y-1.5 text-sm font-medium text-slate-700">
                <span class="whitespace-nowrap">Rubro / Tipo de manufactura *</span>
                <select class="campo" formControlName="rubro">
                  <option value="MANUFACTURA_GENERAL">Manufactura general</option>
                  <option value="ALIMENTOS_BEBIDAS">Alimentos y Bebidas</option>
                  <option value="MADERA_MUEBLES">Madera y Muebles</option>
                  <option value="TEXTIL_CONFECCION">Textil y Confección</option>
                  <option value="METALMECANICA">Metalmecánica</option>
                  <option value="QUIMICA_COSMETICA">Química y Cosmética</option>
                  <option value="ELECTRONICA_ENSAMBLAGE">Electrónica y Ensamblaje</option>
                </select>
                @if (f.rubro.touched && f.rubro.invalid) {
                  <small class="error">Selecciona un rubro.</small>
                }
              </label>

              @if (errorMensaje()) {
                <p role="alert" class="rounded-xl bg-rose-50 p-3 text-sm text-rose-700">{{ errorMensaje() }}</p>
              }

              <div class="flex flex-col gap-3 sm:flex-row">
                <button class="w-full rounded-xl border border-slate-200 px-4 py-3 font-semibold text-slate-600 hover:bg-slate-50 sm:w-1/3" type="button" (click)="paso.set(1)" [disabled]="cargando()">Atrás</button>
                <button class="w-full rounded-xl bg-gradient-to-r from-blue-600 to-cyan-600 px-5 py-3.5 font-semibold text-white shadow-md shadow-blue-500/20 transition hover:from-blue-500 hover:to-cyan-500 disabled:cursor-wait disabled:opacity-50 sm:flex-1" type="submit" [disabled]="cargando()">
                  {{ cargando() ? 'Creando tu espacio…' : (planElegido() ? 'Crear mi espacio y pagar →' : 'Crear mi espacio de trabajo →') }}
                </button>
              </div>
            </form>
            <p class="mt-4 text-center text-xs text-slate-500">
              Al registrarte aceptas los términos de uso y la política de privacidad del servicio.
            </p>
          }

          <p class="mt-7 border-t border-slate-100 pt-5 text-center text-sm text-slate-500">
            ¿Ya tienes cuenta?
            <a routerLink="/login" class="font-semibold text-blue-600 hover:text-blue-700 hover:underline">Iniciar sesión →</a>
          </p>
        </section>

        <p class="mt-6 text-center text-[11px] text-slate-500">
          © NexoMRP. Todos los derechos reservados.
        </p>
      </div>
    </main>
  `,
  styles: [`
    .campo {
      box-sizing: border-box;
      width: 100%;
      height: 3rem;
      border: 1px solid #e2e8f0;
      border-radius: 0.75rem;
      background: #fff;
      padding: 0.75rem 0.875rem;
      color: #0f172a;
      outline: none;
      transition:
        border-color 0.15s ease,
        box-shadow 0.15s ease;
    }
    .campo:focus {
      border-color: #3b82f6;
      box-shadow: 0 0 0 3px rgb(59 130 246 / 18%);
    }
    .error { display: block; color: #e11d48; font-weight: 400; }
  `],
})
export class RegistroEmpresaPage implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(SaasApiService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  /** Plan de pago elegido en la página de inicio (?planId=&periodo=); null para la prueba gratis. */
  readonly planElegido = signal<PlanSuscripcionResponse | null>(null);
  readonly periodoElegido = signal<PeriodicidadSaas>('MENSUAL');
  readonly precioElegido = computed(() => {
    const plan = this.planElegido();
    if (!plan) return 0;
    return this.periodoElegido() === 'ANUAL' ? (plan.precioAnual ?? plan.precioMensual * 12) : plan.precioMensual;
  });

  readonly paso = signal<1 | 2>(1);
  readonly cargando = signal(false);
  readonly errorMensaje = signal<string | null>(null);
  readonly nitErrorMensaje = signal<string | null>(null);
  private planGratis: PlanSuscripcionResponse | null = null;
  readonly ciudades = [
    'Santa Cruz de la Sierra', 'La Paz', 'El Alto', 'Cochabamba', 'Sucre',
    'Oruro', 'Potosí', 'Tarija', 'Trinidad', 'Cobija',
  ];

  readonly form = this.fb.nonNullable.group({
    adminNombre: ['', [Validators.required, Validators.minLength(2)]],
    adminApellido: ['', [Validators.required, Validators.minLength(2)]],
    adminEmail: ['', [Validators.required, Validators.email]],
    adminPassword: ['', [Validators.required, Validators.minLength(8)]],
    razonSocial: ['', [Validators.required, Validators.minLength(3)]],
    nit: ['', [Validators.required, Validators.pattern(/^\d{7,12}$/)]],
    ciudad: ['', [Validators.required, Validators.maxLength(100)]],
    correoEmpresa: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    telefonoEmpresa: ['', [Validators.required, Validators.pattern(/^[0-9+()\s-]{6,30}$/)]],
    rubro: ['MANUFACTURA_GENERAL', Validators.required],
  });

  get f() {
    return this.form.controls;
  }

  ngOnInit(): void {
    const parametros = this.route.snapshot.queryParamMap;
    const planId = Number(parametros.get('planId'));
    this.periodoElegido.set(parametros.get('periodo') === 'ANUAL' ? 'ANUAL' : 'MENSUAL');
    const email = parametros.get('email');
    if (email) this.form.controls.adminEmail.setValue(email);
    if (!planId) return;
    this.api.getPlanes().subscribe({
      next: (planes) => {
        const plan = planes.find((p) => p.id === planId);
        if (plan && plan.nombre.toUpperCase() !== 'GRATIS' && plan.precioMensual > 0) {
          this.planElegido.set(plan);
        }
      },
      error: () => this.planElegido.set(null),
    });
  }

  avanzar(): void {
    this.errorMensaje.set(null);
    this.f.adminNombre.markAsTouched();
    this.f.adminApellido.markAsTouched();
    this.f.adminEmail.markAsTouched();
    this.f.adminPassword.markAsTouched();
    if (this.f.adminNombre.invalid || this.f.adminApellido.invalid || this.f.adminEmail.invalid || this.f.adminPassword.invalid) return;
    this.paso.set(2);
  }

  limpiarErrorNit(): void {
    this.nitErrorMensaje.set(null);
  }

  enviarRegistro(): void {
    this.errorMensaje.set(null);
    this.nitErrorMensaje.set(null);
    this.f.razonSocial.markAsTouched();
    const datosEmpresa = [
      this.f.razonSocial, this.f.nit, this.f.ciudad, this.f.correoEmpresa, this.f.telefonoEmpresa, this.f.rubro,
    ];
    datosEmpresa.forEach((control) => control.markAsTouched());
    if (datosEmpresa.some((control) => control.invalid)) return;

    this.cargando.set(true);
    this.api.getPlanes().subscribe({
      next: (planes: PlanSuscripcionResponse[]) => {
        const plan = this.planGratis ?? planes.find((p) => p.nombre.toUpperCase() === 'GRATIS');
        if (!plan) {
          this.cargando.set(false);
          this.errorMensaje.set('No se encontró el plan de prueba gratuita. Intenta nuevamente.');
          return;
        }
        this.planGratis = plan;

        const value = this.form.getRawValue();
        const payload: RegistroEmpresaRequest = {
          razonSocial: value.razonSocial.trim(),
          nit: value.nit.trim(),
          ciudad: value.ciudad.trim(),
          correoEmpresa: value.correoEmpresa.trim().toLowerCase(),
          telefonoEmpresa: value.telefonoEmpresa.trim(),
          tipoRubro: value.rubro,
          rubro: value.rubro,
          planId: plan.id,
          periodicidad: 'MENSUAL',
          metodoPago: 'TRIAL_14_DIAS',
          comprobantePago: 'NEXO_MRP_TRIAL_14_DIAS',
          adminNombre: value.adminNombre.trim(),
          adminApellido: value.adminApellido.trim(),
          adminEmail: value.adminEmail.trim().toLowerCase(),
          adminPassword: value.adminPassword,
        };

        this.api.registrarEmpresa(payload).subscribe({
          next: (response: LoginResponse) => {
            this.cargando.set(false);
            this.auth.setSession(response);
            const elegido = this.planElegido();
            // La cuenta nace con la prueba gratis; si eligió un plan de pago, se confirma ahora.
            void (elegido
              ? this.router.navigate(['/administracion/suscripcion'], {
                  queryParams: { plan: elegido.id, periodo: this.periodoElegido() },
                })
              : this.router.navigate(['/dashboard']));
          },
          error: (error: HttpErrorResponse) => this.mostrarError(error),
        });
      },
      error: () => {
        this.cargando.set(false);
        this.errorMensaje.set('No se pudo conectar con el servicio. Intenta más tarde.');
      },
    });
  }

  private mostrarError(error: HttpErrorResponse): void {
    this.cargando.set(false);
    const message = error.error?.message || error.error?.detalle || '';
    const details: unknown[] = Array.isArray(error.error?.details) ? error.error.details : [];
    const invalidNit = details.some((detail) => typeof detail === 'string' && /^nit\s*:/i.test(detail))
      || /nit es obligatorio/i.test(message);
    if (error.status === 400 && invalidNit) {
      this.nitErrorMensaje.set('El NIT debe contener solo dígitos, entre 7 y 12 caracteres.');
      return;
    }
    if (error.status === 409) {
      this.nitErrorMensaje.set(message || 'El NIT o el correo ya están registrados');
      return;
    }
    this.errorMensaje.set(message || 'Error al crear la cuenta. Revisa los datos ingresados.');
  }
}

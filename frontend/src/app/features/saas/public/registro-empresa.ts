import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import {
  FormBuilder,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { LoginResponse } from '../../../core/auth/auth.models';
import { SaasApiService } from '../data/saas-api.service';

@Component({
  selector: 'app-registro-empresa',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-screen w-full flex items-center justify-center bg-slate-50 text-slate-800 font-sans selection:bg-emerald-400 selection:text-slate-950 p-4 sm:p-6">
      
      <!-- Contenedor Centrado -->
      <div class="w-full max-w-md mx-auto flex flex-col items-center">

        <!-- Tarjeta del Formulario -->
        <div class="w-full bg-white border border-slate-200/80 rounded-3xl p-8 sm:p-10 shadow-xl shadow-slate-200/50">
          
          <div class="text-center mb-6">
            <h1 class="text-2xl sm:text-3xl font-black text-slate-900 tracking-tight">
              Crea tu cuenta
            </h1>
            <p class="text-xs text-slate-500 mt-1">
              Comienza a planificar tu manufactura hoy mismo.
            </p>
          </div>

          @if (errorMensaje()) {
            <div class="mb-5 p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs font-medium flex items-center gap-2">
              <i class="pi pi-exclamation-circle text-rose-600"></i>
              <span>{{ errorMensaje() }}</span>
            </div>
          }

          <form [formGroup]="form" (ngSubmit)="enviarRegistro()" class="space-y-4">
            
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
              <div>
                <label class="block text-xs font-bold text-slate-700 mb-1">Nombre *</label>
                <input
                  type="text"
                  formControlName="adminNombre"
                  placeholder="Ej. Carlos"
                  class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 transition-all"
                />
              </div>
              <div>
                <label class="block text-xs font-bold text-slate-700 mb-1">Apellidos *</label>
                <input
                  type="text"
                  formControlName="adminApellido"
                  placeholder="Ej. Méndez"
                  class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 transition-all"
                />
              </div>
            </div>

            <div>
              <label class="block text-xs font-bold text-slate-700 mb-1">Correo de trabajo *</label>
              <input
                type="email"
                formControlName="adminEmail"
                placeholder="carlos@tuempresa.com"
                class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 transition-all"
              />
            </div>

            <div>
              <label class="block text-xs font-bold text-slate-700 mb-1">Contraseña *</label>
              <input
                type="password"
                formControlName="adminPassword"
                placeholder="Mínimo 8 caracteres"
                class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 transition-all"
              />
            </div>

            <div class="pt-2">
              <button
                type="submit"
                [disabled]="form.invalid || cargando()"
                class="w-full py-3.5 rounded-xl bg-[#27e3ab] hover:bg-[#20cf9b] text-slate-950 font-black text-xs sm:text-sm shadow-lg shadow-emerald-500/20 transition-all disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer flex items-center justify-center gap-2"
              >
                @if (cargando()) {
                  <i class="pi pi-spin pi-spinner text-xs"></i>
                  <span>Creando tu espacio...</span>
                } @else {
                  <span>Comenzar prueba gratis de 14 días</span>
                  <i class="pi pi-arrow-right text-xs"></i>
                }
              </button>
            </div>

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

  readonly cargando = signal(false);
  readonly errorMensaje = signal<string | null>(null);

  readonly form: FormGroup = this.fb.group({
    adminNombre: ['', [Validators.required, Validators.minLength(2)]],
    adminApellido: ['', [Validators.required, Validators.minLength(2)]],
    adminEmail: ['', [Validators.required, Validators.email]],
    adminPassword: ['', [Validators.required, Validators.minLength(8)]],
  });

  ngOnInit(): void {
    this.route.queryParams.subscribe((params) => {
      if (params['email']) {
        this.form.patchValue({ adminEmail: params['email'] });
      }
    });
  }

  enviarRegistro(): void {
    if (this.form.invalid) return;

    this.cargando.set(true);
    this.errorMensaje.set(null);

    const val = this.form.value;
    const nombreEmpresaInicial = `Taller de ${val.adminNombre}`;

    const request: any = {
      nit: '0',
      razonSocial: nombreEmpresaInicial,
      adminNombre: val.adminNombre,
      adminApellido: val.adminApellido,
      adminEmail: val.adminEmail,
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
      error: (err: any) => {
        this.cargando.set(false);
        this.errorMensaje.set(
          err?.error?.message || 'Error al crear la cuenta. Verifica que el correo no esté ya registrado.'
        );
      },
    });
  }
}

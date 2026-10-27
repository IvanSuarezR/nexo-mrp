import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';

@Component({
  selector: 'app-recuperar-password',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-screen w-full flex items-center justify-center bg-slate-50 text-slate-800 font-sans selection:bg-emerald-400 selection:text-slate-950 p-4 sm:p-6">
      <div class="w-full max-w-md mx-auto flex flex-col items-center">
        <!-- Logo -->
        <div class="flex items-center gap-2.5 mb-6">
          <div class="w-10 h-10 rounded-xl bg-gradient-to-tr from-emerald-600 to-teal-400 flex items-center justify-center text-white shadow-lg shadow-emerald-500/20 font-black text-xl">
            N
          </div>
          <span class="text-xl font-bold tracking-tight text-slate-900">
            Nexo<span class="text-emerald-600">MRP</span>
          </span>
        </div>

        <!-- Tarjeta -->
        <div class="w-full bg-white rounded-2xl border border-slate-200/80 p-6 sm:p-8 shadow-xl shadow-slate-200/40">
          <div class="mb-6 text-center">
            <h1 class="text-xl font-bold text-slate-900">Recuperar Contraseña</h1>
            <p class="text-xs text-slate-500 mt-1.5">
              Ingresa tu correo y define tu nueva contraseña para acceder.
            </p>
          </div>

          @if (errorMensaje()) {
            <div class="mb-5 p-3 rounded-lg bg-red-50 border border-red-200 text-xs text-red-600 flex items-start gap-2">
              <i class="pi pi-exclamation-circle mt-0.5 text-sm"></i>
              <span>{{ errorMensaje() }}</span>
            </div>
          }

          @if (exito()) {
            <div class="mb-5 p-4 rounded-lg bg-emerald-50 border border-emerald-200 text-center">
              <i class="pi pi-check-circle text-2xl text-emerald-600 mb-2"></i>
              <p class="text-xs font-semibold text-emerald-800">¡Contraseña restablecida con éxito!</p>
              <p class="text-[11px] text-emerald-600 mt-1">Ya puedes iniciar sesión con tu nueva credencial.</p>
              <a
                routerLink="/login"
                class="mt-4 inline-block w-full py-2.5 px-4 rounded-lg bg-emerald-600 text-white text-xs font-bold hover:bg-emerald-700 transition"
              >
                Ir a Iniciar Sesión
              </a>
            </div>
          } @else {
            <form [formGroup]="form" (ngSubmit)="enviar()" class="space-y-4">
              <div>
                <label class="block text-xs font-semibold text-slate-700 mb-1">Correo Electrónico</label>
                <input
                  type="email"
                  formControlName="email"
                  placeholder="admin@empresa.com"
                  class="w-full px-3.5 py-2.5 rounded-lg border border-slate-300 text-xs sm:text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500/20 focus:border-emerald-500"
                />
              </div>

              <div>
                <label class="block text-xs font-semibold text-slate-700 mb-1">Nueva Contraseña</label>
                <input
                  type="password"
                  formControlName="nuevaPassword"
                  placeholder="Mínimo 8 caracteres"
                  class="w-full px-3.5 py-2.5 rounded-lg border border-slate-300 text-xs sm:text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500/20 focus:border-emerald-500"
                />
              </div>

              <div>
                <label class="block text-xs font-semibold text-slate-700 mb-1">Confirmar Contraseña</label>
                <input
                  type="password"
                  formControlName="confirmarPassword"
                  placeholder="Repite la contraseña"
                  class="w-full px-3.5 py-2.5 rounded-lg border border-slate-300 text-xs sm:text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500/20 focus:border-emerald-500"
                />
              </div>

              <button
                type="submit"
                [disabled]="form.invalid || cargando()"
                class="w-full py-2.5 px-4 rounded-lg bg-emerald-600 hover:bg-emerald-700 disabled:opacity-50 text-white text-xs font-bold transition flex items-center justify-center gap-2 cursor-pointer shadow-md shadow-emerald-600/20"
              >
                @if (cargando()) {
                  <span>Actualizando...</span>
                } @else {
                  <span>Restablecer Contraseña</span>
                }
              </button>
            </form>
          }

          <div class="mt-6 pt-5 border-t border-slate-100 text-center text-xs text-slate-500">
            <span>¿Te acordaste de tu contraseña? </span>
            <a routerLink="/login" class="font-bold text-emerald-600 hover:text-emerald-700">
              Inicia sesión
            </a>
          </div>
        </div>
      </div>
    </div>
  `,
})
export class RecuperarPasswordPage {
  private readonly fb = inject(FormBuilder);
  private readonly http = inject(HttpClient);

  readonly cargando = signal(false);
  readonly errorMensaje = signal<string | null>(null);
  readonly exito = signal(false);

  readonly form: FormGroup = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
    nuevaPassword: ['', [Validators.required, Validators.minLength(8)]],
    confirmarPassword: ['', [Validators.required]],
  });

  enviar(): void {
    if (this.form.invalid) return;

    const { email, nuevaPassword, confirmarPassword } = this.form.value;

    if (nuevaPassword !== confirmarPassword) {
      this.errorMensaje.set('Las contraseñas no coinciden.');
      return;
    }

    this.cargando.set(true);
    this.errorMensaje.set(null);

    this.http.post('/api/auth/recuperar-password', { email, nuevaPassword }).subscribe({
      next: () => {
        this.cargando.set(false);
        this.exito.set(true);
      },
      error: (err: any) => {
        this.cargando.set(false);
        this.errorMensaje.set(
          err?.error?.message || 'No se pudo restablecer la contraseña. Verifica el correo.'
        );
      },
    });
  }
}

import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { Location } from '@angular/common';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-recuperar-password',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="relative min-h-screen w-full flex items-center justify-center overflow-hidden bg-slate-50 text-slate-800 font-sans selection:bg-blue-400 selection:text-slate-950 p-4 sm:p-6"
    >
      <div
        class="pointer-events-none absolute inset-0 bg-[radial-gradient(ellipse_at_top,rgba(37,99,235,0.14),transparent_55%)]"
      ></div>
      <div
        class="pointer-events-none absolute inset-0 bg-[linear-gradient(to_right,rgba(148,163,184,0.12)_1px,transparent_1px),linear-gradient(to_bottom,rgba(148,163,184,0.12)_1px,transparent_1px)] [background-size:48px_48px] [mask-image:radial-gradient(ellipse_at_center,black,transparent_75%)]"
      ></div>

      <div class="relative z-10 w-full max-w-md mx-auto flex flex-col items-center">
        <a routerLink="/" class="mb-6 inline-flex items-center">
          <img src="logo-nexo.png" alt="NexoMRP" class="h-10 w-auto object-contain" />
        </a>

        <div
          class="w-full bg-white rounded-2xl border border-slate-100 p-6 sm:p-8 shadow-xl shadow-slate-200/50"
        >
          <div class="mb-6 text-center">
            <h1 class="text-xl font-bold text-slate-900">Recuperar contraseña</h1>
            <p class="text-xs text-slate-500 mt-1.5">
              @if (token()) {
                Define una nueva contraseña para tu cuenta.
              } @else {
                Ingresa tu correo y te enviaremos instrucciones si la cuenta existe.
              }
            </p>
          </div>

          @if (errorMensaje()) {
            <div
              class="mb-5 p-3 rounded-lg bg-red-50 border border-red-200 text-xs text-red-600"
              role="alert"
            >
              {{ errorMensaje() }}
            </div>
          }

          @if (cambioCompletado()) {
            <div
              class="mb-5 p-4 rounded-lg bg-blue-50 border border-blue-200 text-center"
              role="status"
            >
              <p class="text-xs font-semibold text-blue-800">Tu contraseña fue actualizada.</p>
              <a
                routerLink="/login"
                class="mt-4 inline-block w-full py-2.5 px-4 rounded-lg bg-blue-600 text-white text-xs font-bold hover:bg-blue-700 transition"
              >
                Ir a iniciar sesión
              </a>
            </div>
          } @else if (solicitudCompletada()) {
            <div
              class="mb-5 p-4 rounded-lg bg-blue-50 border border-blue-200 text-center"
              role="status"
            >
              <p class="text-xs font-semibold text-blue-800">
                Si la cuenta existe, recibirás un correo con instrucciones.
              </p>
              <p class="text-[11px] text-blue-700 mt-1">
                Revisa tu bandeja de entrada y correo no deseado.
              </p>
            </div>
          } @else if (token()) {
            <form [formGroup]="passwordForm" (ngSubmit)="confirmar()" class="space-y-4">
              <div>
                <label class="block text-xs font-semibold text-slate-700 mb-1" for="new-password"
                  >Nueva contraseña</label
                >
                <input
                  id="new-password"
                  type="password"
                  formControlName="nuevaPassword"
                  autocomplete="new-password"
                  placeholder="Mínimo 8 caracteres"
                  class="w-full px-3.5 py-2.5 rounded-lg border border-slate-300 text-xs sm:text-sm focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                />
              </div>
              <div>
                <label
                  class="block text-xs font-semibold text-slate-700 mb-1"
                  for="confirm-password"
                  >Confirmar contraseña</label
                >
                <input
                  id="confirm-password"
                  type="password"
                  formControlName="confirmarPassword"
                  autocomplete="new-password"
                  placeholder="Repite la contraseña"
                  class="w-full px-3.5 py-2.5 rounded-lg border border-slate-300 text-xs sm:text-sm focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                />
              </div>
              <button
                type="submit"
                [disabled]="passwordForm.invalid || cargando()"
                class="w-full py-2.5 px-4 rounded-lg bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-xs font-bold transition"
              >
                {{ cargando() ? 'Actualizando…' : 'Cambiar contraseña' }}
              </button>
            </form>
          } @else {
            <form [formGroup]="emailForm" (ngSubmit)="solicitar()" class="space-y-4">
              <div>
                <label class="block text-xs font-semibold text-slate-700 mb-1" for="email"
                  >Correo electrónico</label
                >
                <input
                  id="email"
                  type="email"
                  formControlName="email"
                  autocomplete="email"
                  placeholder="tu-correo@empresa.com"
                  class="w-full px-3.5 py-2.5 rounded-lg border border-slate-300 text-xs sm:text-sm focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                />
              </div>
              <button
                type="submit"
                [disabled]="emailForm.invalid || cargando()"
                class="w-full py-2.5 px-4 rounded-lg bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-xs font-bold transition"
              >
                {{ cargando() ? 'Enviando…' : 'Enviar instrucciones' }}
              </button>
            </form>
          }

          <div class="mt-6 pt-5 border-t border-slate-100 text-center text-xs text-slate-500">
            <span>¿Te acordaste de tu contraseña? </span>
            <a routerLink="/login" class="font-bold text-blue-600 hover:text-blue-700"
              >Inicia sesión</a
            >
          </div>
        </div>
      </div>
    </div>
  `,
})
export class RecuperarPasswordPage {
  private readonly fb = inject(FormBuilder);
  private readonly http = inject(HttpClient);
  private readonly location = inject(Location);

  readonly token = signal(this.leerTokenDesdeFragmento());
  readonly cargando = signal(false);
  readonly errorMensaje = signal<string | null>(null);
  readonly solicitudCompletada = signal(false);
  readonly cambioCompletado = signal(false);

  readonly emailForm = this.fb.group({
    email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
  });

  readonly passwordForm = this.fb.group({
    nuevaPassword: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(100)]],
    confirmarPassword: [
      '',
      [Validators.required, Validators.minLength(8), Validators.maxLength(100)],
    ],
  });

  constructor() {
    if (this.token()) {
      this.location.replaceState('/recuperar-password');
    }
  }

  solicitar(): void {
    if (this.emailForm.invalid) return;

    this.cargando.set(true);
    this.errorMensaje.set(null);
    this.http.post('/api/auth/recuperar-password', this.emailForm.getRawValue()).subscribe({
      next: () => {
        this.cargando.set(false);
        this.solicitudCompletada.set(true);
      },
      error: () => {
        this.cargando.set(false);
        this.errorMensaje.set('No se pudo procesar la solicitud. Inténtalo nuevamente más tarde.');
      },
    });
  }

  confirmar(): void {
    if (this.passwordForm.invalid || !this.token()) return;

    const { nuevaPassword, confirmarPassword } = this.passwordForm.getRawValue();
    if (nuevaPassword !== confirmarPassword) {
      this.errorMensaje.set('Las contraseñas no coinciden.');
      return;
    }

    this.cargando.set(true);
    this.errorMensaje.set(null);
    this.http
      .post('/api/auth/confirmar-recuperacion', {
        token: this.token(),
        nuevaPassword,
      })
      .subscribe({
        next: () => {
          this.cargando.set(false);
          this.cambioCompletado.set(true);
          this.token.set(null);
          this.location.replaceState('/recuperar-password');
        },
        error: (err: unknown) => {
          this.cargando.set(false);
          const mensaje = (err as { error?: { message?: string } })?.error?.message;
          this.errorMensaje.set(mensaje || 'El enlace no es válido o expiró. Solicita uno nuevo.');
        },
      });
  }

  private leerTokenDesdeFragmento(): string | null {
    const fragmento = globalThis.location?.hash ?? '';
    return new URLSearchParams(fragmento.replace(/^#/, '')).get('token');
  }
}

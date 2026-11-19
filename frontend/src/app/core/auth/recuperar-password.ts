import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { environment } from '@env/environment';

const SEGUNDOS_REENVIO = 60;

/** Debe coincidir con la regla del backend: al menos una letra y un número. */
function passwordConLetraYNumero(control: AbstractControl): ValidationErrors | null {
  const valor = String(control.value ?? '');
  return /\p{L}/u.test(valor) && /\d/.test(valor) ? null : { letraYNumero: true };
}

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
              @if (cambioCompletado()) {
                Todo listo.
              } @else if (paso() === 'codigo') {
                Ingresa el código de 6 dígitos que recibiste y define tu nueva contraseña.
              } @else {
                Ingresa tu correo y te enviaremos un código de 6 dígitos si la cuenta existe.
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

          @if (infoMensaje() && !cambioCompletado()) {
            <div
              class="mb-5 p-3 rounded-lg bg-blue-50 border border-blue-200 text-xs text-blue-800"
              role="status"
            >
              {{ infoMensaje() }}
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
                class="mt-4 inline-block w-full py-2.5 px-4 rounded-lg bg-gradient-to-r from-blue-600 to-cyan-600 text-white text-xs font-bold hover:from-blue-500 hover:to-cyan-500 transition"
              >
                Ir a iniciar sesión
              </a>
            </div>
          } @else if (paso() === 'codigo') {
            <form [formGroup]="codigoForm" (ngSubmit)="confirmar()" class="space-y-4">
              <p class="text-[11px] text-slate-500 text-center">
                Código enviado a
                <span class="font-semibold text-slate-700">{{ correoSolicitado() }}</span>
                <button
                  type="button"
                  (click)="cambiarCorreo()"
                  class="ml-1 font-bold text-blue-600 hover:text-blue-700"
                >
                  Cambiar
                </button>
              </p>

              <div>
                <label class="block text-xs font-semibold text-slate-700 mb-1" for="codigo"
                  >Código de verificación</label
                >
                <input
                  id="codigo"
                  type="text"
                  formControlName="codigo"
                  inputmode="numeric"
                  maxlength="6"
                  autocomplete="one-time-code"
                  placeholder="000000"
                  (input)="soloDigitos($event)"
                  class="w-full px-3.5 py-2.5 rounded-lg border border-slate-200 text-lg font-mono text-center tracking-[0.5em] focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                />
              </div>

              <div>
                <label class="block text-xs font-semibold text-slate-700 mb-1" for="new-password"
                  >Nueva contraseña</label
                >
                <input
                  id="new-password"
                  type="password"
                  formControlName="nuevaPassword"
                  autocomplete="new-password"
                  placeholder="Mínimo 8 caracteres, con letra y número"
                  class="w-full px-3.5 py-2.5 rounded-lg border border-slate-200 text-xs sm:text-sm focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                />
                @if (
                  codigoForm.controls.nuevaPassword.touched &&
                  codigoForm.controls.nuevaPassword.invalid
                ) {
                  <p class="mt-1 text-[11px] text-red-600">
                    Usa entre 8 y 100 caracteres, con al menos una letra y un número.
                  </p>
                }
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
                  class="w-full px-3.5 py-2.5 rounded-lg border border-slate-200 text-xs sm:text-sm focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                />
              </div>

              <button
                type="submit"
                [disabled]="codigoForm.invalid || cargando()"
                class="w-full py-3 px-4 rounded-lg bg-gradient-to-r from-blue-600 to-cyan-600 hover:from-blue-500 hover:to-cyan-500 disabled:opacity-50 text-white text-xs font-semibold shadow-md shadow-blue-500/20 transition"
              >
                {{ cargando() ? 'Actualizando…' : 'Cambiar contraseña' }}
              </button>

              <button
                type="button"
                (click)="reenviar()"
                [disabled]="segundosRestantes() > 0 || cargando()"
                class="w-full py-2 px-4 rounded-lg border border-slate-200 text-xs font-semibold text-slate-600 hover:bg-slate-50 disabled:opacity-50 disabled:cursor-not-allowed transition"
              >
                {{
                  segundosRestantes() > 0
                    ? 'Reenviar código en ' + segundosRestantes() + ' s'
                    : 'Reenviar código'
                }}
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
                  class="w-full px-3.5 py-2.5 rounded-lg border border-slate-200 text-xs sm:text-sm focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                />
              </div>
              <button
                type="submit"
                [disabled]="emailForm.invalid || cargando()"
                class="w-full py-3 px-4 rounded-lg bg-gradient-to-r from-blue-600 to-cyan-600 hover:from-blue-500 hover:to-cyan-500 disabled:opacity-50 text-white text-xs font-semibold shadow-md shadow-blue-500/20 transition"
              >
                {{ cargando() ? 'Enviando…' : 'Enviar código' }}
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
  private readonly destroyRef = inject(DestroyRef);

  readonly paso = signal<'correo' | 'codigo'>('correo');
  readonly correoSolicitado = signal('');
  readonly cargando = signal(false);
  readonly errorMensaje = signal<string | null>(null);
  readonly infoMensaje = signal<string | null>(null);
  readonly cambioCompletado = signal(false);
  readonly segundosRestantes = signal(0);

  private temporizador: ReturnType<typeof setInterval> | null = null;

  readonly emailForm = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
  });

  readonly codigoForm = this.fb.nonNullable.group({
    codigo: ['', [Validators.required, Validators.pattern(/^\d{6}$/)]],
    nuevaPassword: [
      '',
      [
        Validators.required,
        Validators.minLength(8),
        Validators.maxLength(100),
        passwordConLetraYNumero,
      ],
    ],
    confirmarPassword: ['', [Validators.required]],
  });

  constructor() {
    this.destroyRef.onDestroy(() => this.detenerTemporizador());
  }

  solicitar(): void {
    if (this.emailForm.invalid || this.cargando()) return;
    this.enviarSolicitud(this.emailForm.controls.email.value.trim(), false);
  }

  reenviar(): void {
    if (this.segundosRestantes() > 0 || this.cargando()) return;
    this.enviarSolicitud(this.correoSolicitado(), true);
  }

  confirmar(): void {
    if (this.codigoForm.invalid || this.cargando()) return;

    const { codigo, nuevaPassword, confirmarPassword } = this.codigoForm.getRawValue();
    if (nuevaPassword !== confirmarPassword) {
      this.errorMensaje.set('Las contraseñas no coinciden.');
      return;
    }

    this.cargando.set(true);
    this.errorMensaje.set(null);
    this.infoMensaje.set(null);
    this.http
      .post(`${environment.apiUrl}/api/auth/confirmar-recuperacion`, {
        email: this.correoSolicitado(),
        codigo,
        nuevaPassword,
      })
      .subscribe({
        next: () => {
          this.cargando.set(false);
          this.detenerTemporizador();
          this.cambioCompletado.set(true);
        },
        error: (err: HttpErrorResponse) => {
          this.cargando.set(false);
          if (err.status === 429) {
            this.errorMensaje.set('Demasiados intentos. Espera unos minutos e inténtalo de nuevo.');
          } else if (err.status === 400) {
            const mensaje = err.error?.message;
            this.errorMensaje.set(
              typeof mensaje === 'string' && mensaje ? mensaje : 'Código inválido o expirado.',
            );
          } else {
            this.errorMensaje.set(
              'No se pudo cambiar la contraseña. Inténtalo nuevamente más tarde.',
            );
          }
        },
      });
  }

  cambiarCorreo(): void {
    this.detenerTemporizador();
    this.segundosRestantes.set(0);
    this.codigoForm.reset();
    this.errorMensaje.set(null);
    this.infoMensaje.set(null);
    this.paso.set('correo');
  }

  /** Deja solo dígitos (también al pegar) y limita el largo a 6. */
  soloDigitos(evento: Event): void {
    const input = evento.target as HTMLInputElement;
    const limpio = input.value.replace(/\D/g, '').slice(0, 6);
    if (input.value !== limpio) input.value = limpio;
    this.codigoForm.controls.codigo.setValue(limpio);
  }

  private enviarSolicitud(email: string, esReenvio: boolean): void {
    this.cargando.set(true);
    this.errorMensaje.set(null);
    this.http.post(`${environment.apiUrl}/api/auth/recuperar-password`, { email }).subscribe({
      next: () => {
        this.cargando.set(false);
        this.correoSolicitado.set(email);
        this.paso.set('codigo');
        this.iniciarCooldown();
        this.infoMensaje.set(
          esReenvio
            ? 'Si la cuenta existe, enviamos un nuevo código. Revisa también el correo no deseado.'
            : 'Si la cuenta existe, te enviamos un código de 6 dígitos. Vence en 10 minutos.',
        );
      },
      error: (err: HttpErrorResponse) => {
        this.cargando.set(false);
        this.errorMensaje.set(
          err.status === 429
            ? 'Demasiadas solicitudes. Espera unos minutos e inténtalo de nuevo.'
            : 'No se pudo procesar la solicitud. Inténtalo nuevamente más tarde.',
        );
      },
    });
  }

  private iniciarCooldown(): void {
    this.detenerTemporizador();
    this.segundosRestantes.set(SEGUNDOS_REENVIO);
    this.temporizador = setInterval(() => {
      const restantes = this.segundosRestantes() - 1;
      this.segundosRestantes.set(Math.max(restantes, 0));
      if (restantes <= 0) this.detenerTemporizador();
    }, 1000);
  }

  private detenerTemporizador(): void {
    if (this.temporizador !== null) {
      clearInterval(this.temporizador);
      this.temporizador = null;
    }
  }
}

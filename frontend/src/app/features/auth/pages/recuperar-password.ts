import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { Location } from '@angular/common';
import { RouterLink } from '@angular/router';
import { environment } from '@env/environment';
import { TenantThemeService } from '@core/theme/tenant-theme.service';

@Component({
  selector: 'app-recuperar-password',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="flex min-h-screen w-full items-center justify-center bg-app-bg px-4 py-8 font-sans text-ink sm:px-6">
      <div class="w-full max-w-md">
        <a routerLink="/login" class="mb-6 flex items-center justify-center gap-2.5 no-underline">
          <img [src]="logoSrc() || '/logo-nexo2.png'" alt="" class="h-10 w-10 object-contain" />
          <span class="text-xl font-bold tracking-tight text-ink">NexoMRP</span>
        </a>

        <div class="rounded-2xl border border-line bg-card p-6 shadow-xl shadow-slate-900/5 sm:p-8">
          <div class="mb-6">
            <h1 class="text-xl font-black tracking-tight text-ink">
              {{ token() ? 'Define tu contraseña nueva' : 'Recuperar contraseña' }}
            </h1>
            <p class="mt-1.5 text-sm text-muted">
              @if (token()) {
                Escríbela dos veces. Tiene que tener al menos 8 caracteres.
              } @else if (correoHabilitado() === false) {
                Escribe tu correo. Como el envío de correos no está activo, el Admin de tu empresa te dará un enlace.
              } @else {
                Escribe el correo de tu cuenta y te enviaremos un enlace para crear una contraseña nueva.
              }
            </p>
          </div>

          @if (errorMensaje()) {
            <div class="mb-5 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 p-3 text-meta text-rose-700" role="alert">
              <i class="pi pi-exclamation-circle mt-0.5" aria-hidden="true"></i><span>{{ errorMensaje() }}</span>
            </div>
          }

          @if (cambioCompletado()) {
            <div class="space-y-4 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-center" role="status">
              <p class="text-sm font-semibold text-emerald-800">Tu contraseña fue actualizada.</p>
              <a routerLink="/login"
                class="inline-flex h-10 w-full items-center justify-center rounded-xl bg-brand text-sm font-bold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong">
                Ir a iniciar sesión
              </a>
            </div>
          } @else if (solicitudCompletada()) {
            <div class="space-y-2 rounded-xl border border-emerald-200 bg-emerald-50 p-4" role="status">
              @if (correoHabilitado() === false) {
                <p class="text-sm font-semibold text-emerald-800">Listo. Ahora pide el enlace a tu administrador.</p>
                <p class="text-meta text-emerald-800">
                  El envío de correos no está activo en este servidor. El Admin de tu empresa genera tu enlace en
                  <strong>Administración › Usuarios</strong> (botón de enlace en tu fila) y te lo envía. Vence en 30 minutos.
                </p>
              } @else {
                <p class="text-sm font-semibold text-emerald-800">Si la cuenta existe, te enviamos un correo con el enlace.</p>
                <p class="text-meta text-emerald-800">Revisa la bandeja de entrada y el correo no deseado. El enlace vence en 30 minutos.</p>
              }
            </div>
          } @else if (token()) {
            <form [formGroup]="passwordForm" (ngSubmit)="confirmar()" class="space-y-4" novalidate>
              <div>
                <label class="mb-1.5 block text-meta font-semibold text-ink" for="new-password">Nueva contraseña</label>
                <input id="new-password" type="password" formControlName="nuevaPassword" autocomplete="new-password"
                  class="h-11 w-full rounded-xl border border-line bg-card px-3.5 text-sm text-ink outline-none focus:border-brand focus:ring-4 focus:ring-brand/15" />
              </div>
              <div>
                <label class="mb-1.5 block text-meta font-semibold text-ink" for="confirm-password">Confirmar contraseña</label>
                <input id="confirm-password" type="password" formControlName="confirmarPassword" autocomplete="new-password"
                  class="h-11 w-full rounded-xl border border-line bg-card px-3.5 text-sm text-ink outline-none focus:border-brand focus:ring-4 focus:ring-brand/15" />
              </div>
              <button type="submit" [disabled]="cargando()"
                class="flex h-11 w-full items-center justify-center gap-2 rounded-xl bg-brand text-sm font-bold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong disabled:opacity-50">
                {{ cargando() ? 'Actualizando…' : 'Cambiar contraseña' }}
              </button>
            </form>
          } @else {
            <form [formGroup]="emailForm" (ngSubmit)="solicitar()" class="space-y-4" novalidate>
              <div>
                <label class="mb-1.5 block text-meta font-semibold text-ink" for="email">Correo electrónico</label>
                <input id="email" type="email" formControlName="email" autocomplete="email" placeholder="tu@empresa.com"
                  class="h-11 w-full rounded-xl border border-line bg-card px-3.5 text-sm text-ink outline-none placeholder:text-muted focus:border-brand focus:ring-4 focus:ring-brand/15" />
              </div>
              <button type="submit" [disabled]="cargando()"
                class="flex h-11 w-full items-center justify-center gap-2 rounded-xl bg-brand text-sm font-bold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong disabled:opacity-50">
                {{ cargando() ? 'Enviando…' : (correoHabilitado() === false ? 'Ver cómo recuperarla' : 'Enviar instrucciones') }}
              </button>
            </form>
          }

          <div class="mt-6 border-t border-line pt-5 text-center text-meta text-muted">
            <span>¿Te acordaste de tu contraseña? </span>
            <a routerLink="/login" class="font-bold text-brand hover:underline">Inicia sesión</a>
          </div>
        </div>
      </div>
    </main>
  `,
})
export class RecuperarPasswordPage implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly http = inject(HttpClient);
  private readonly location = inject(Location);
  private readonly theme = inject(TenantThemeService);

  readonly logoSrc = this.theme.logoSrc;
  /** null mientras se consulta; false si el servidor no envía correos (el enlace lo da el Admin). */
  readonly correoHabilitado = signal<boolean | null>(null);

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
    confirmarPassword: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(100)]],
  });

  constructor() {
    if (this.token()) {
      this.location.replaceState('/recuperar-password');
    }
  }

  ngOnInit(): void {
    this.theme.loadPublic().subscribe();
    this.http.get<{ correoHabilitado: boolean }>(`${environment.apiUrl}/api/auth/recuperacion`).subscribe({
      next: (estado) => this.correoHabilitado.set(estado.correoHabilitado),
      error: () => this.correoHabilitado.set(null),
    });
  }

  solicitar(): void {
    if (this.emailForm.invalid) {
      this.emailForm.markAllAsTouched();
      this.errorMensaje.set('Escribe un correo válido, por ejemplo carla@empresa.com.');
      return;
    }

    this.cargando.set(true);
    this.errorMensaje.set(null);
    this.http.post(`${environment.apiUrl}/api/auth/recuperar-password`, this.emailForm.getRawValue()).subscribe({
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
    if (!this.token()) return;
    if (this.passwordForm.invalid) {
      this.passwordForm.markAllAsTouched();
      this.errorMensaje.set('La contraseña tiene que tener al menos 8 caracteres.');
      return;
    }

    const { nuevaPassword, confirmarPassword } = this.passwordForm.getRawValue();
    if (nuevaPassword !== confirmarPassword) {
      this.errorMensaje.set('Las contraseñas no coinciden.');
      return;
    }

    this.cargando.set(true);
    this.errorMensaje.set(null);
    this.http.post(`${environment.apiUrl}/api/auth/confirmar-recuperacion`, {
      token: this.token(),
      nuevaPassword,
    }).subscribe({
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

  /** El enlace trae el token en el fragmento: "#token=..." (o, en enlaces anteriores, "#..."). */
  private leerTokenDesdeFragmento(): string | null {
    const fragmento = (globalThis.location?.hash ?? '').replace(/^#/, '');
    if (!fragmento) return null;
    const conNombre = new URLSearchParams(fragmento).get('token');
    if (conNombre) return conNombre;
    return fragmento.includes('=') ? null : decodeURIComponent(fragmento);
  }
}

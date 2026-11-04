import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MessageService } from 'primeng/api';
import { TemaPreferido } from '@core/auth/auth.models';
import { AuthService } from '@core/auth/auth.service';
import { AsistenteAyudaService } from '@core/ayuda/asistente-ayuda.service';
import { Permissions } from '@core/permissions/permission.constants';
import { rolLabel } from '@core/permissions/role.model';
import { TenantThemeService } from '@core/theme/tenant-theme.service';
import { VozAsistente } from '../components/voz-asistente';

interface OpcionApariencia {
  valor: TemaPreferido;
  titulo: string;
  ayuda: string;
  icono: string;
}

/**
 * Configuración de cada persona: su apariencia (la guarda en su cuenta, así vale también en el
 * celular), su cuenta y, si su rol lo permite, la entrada a la personalización de la empresa.
 */
@Component({
  selector: 'app-configuracion',
  standalone: true,
  imports: [RouterLink, VozAsistente],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="mx-auto max-w-3xl space-y-5" aria-labelledby="configuracion-titulo">
      <header>
        <h1 id="configuracion-titulo" class="text-lg font-bold tracking-tight text-ink sm:text-xl">Configuración</h1>
        <p class="mt-1 text-meta text-muted">
          Tus preferencias en NexoMRP. Se guardan en tu cuenta y valen también en la app del celular.
        </p>
      </header>

      <!-- Apariencia -->
      <section class="space-y-4 rounded-xl border border-line bg-card p-5 shadow-xs" aria-labelledby="apariencia-titulo">
        <div class="flex items-start gap-3">
          <span class="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-brand-soft text-brand">
            <i class="pi pi-moon" aria-hidden="true"></i>
          </span>
          <div>
            <h2 id="apariencia-titulo" class="text-base font-bold text-ink">Apariencia</h2>
            <p class="text-sm text-muted">Elige cómo ves NexoMRP. Solo cambia tu pantalla, no la de tu equipo.</p>
          </div>
        </div>
        <div class="grid gap-3 sm:grid-cols-2" role="radiogroup" aria-labelledby="apariencia-titulo">
          @for (opcion of opciones(); track opcion.valor) {
            <button
              type="button"
              role="radio"
              [attr.aria-checked]="theme.tema() === opcion.valor"
              (click)="elegir(opcion.valor)"
              [disabled]="guardando()"
              class="flex items-center gap-3 rounded-lg border p-3 text-left disabled:opacity-60"
              [class]="theme.tema() === opcion.valor ? 'border-brand bg-brand-soft' : 'border-line hover:bg-subtle'"
            >
              <span class="flex h-12 w-16 shrink-0 overflow-hidden rounded-md border border-line" aria-hidden="true">
                @switch (opcion.valor) {
                  @case ('CLARO') { <span class="flex-1 bg-slate-100 tema-fijo-claro"></span> }
                  @case ('OSCURO') { <span class="flex-1 bg-slate-900"></span> }
                  @case ('SISTEMA') {
                    <span class="flex-1 bg-slate-100 tema-fijo-claro"></span><span class="flex-1 bg-slate-900"></span>
                  }
                  @default { <span class="flex-1 bg-sidebar"></span><span class="w-1/3 bg-brand"></span> }
                }
              </span>
              <span class="min-w-0 flex-1">
                <span class="flex items-center gap-1.5 text-sm font-semibold text-ink">
                  <i class="pi {{ opcion.icono }} text-meta" aria-hidden="true"></i>{{ opcion.titulo }}
                </span>
                <span class="block text-meta text-muted">{{ opcion.ayuda }}</span>
              </span>
              @if (theme.tema() === opcion.valor) {
                <i class="pi pi-check-circle text-brand" aria-hidden="true"></i>
              }
            </button>
          }
        </div>
        <p class="text-meta text-muted" aria-live="polite">
          Ahora ves NexoMRP en modo {{ theme.modoEfectivo() === 'OSCURO' ? 'oscuro' : 'claro' }}.
          También puedes cambiarlo con el interruptor <span class="font-semibold text-ink">Modo oscuro</span> del menú de tu nombre.
        </p>
      </section>

      <app-voz-asistente />

      <!-- Cuenta -->
      @if (auth.currentUser(); as usuario) {
        <section class="space-y-4 rounded-xl border border-line bg-card p-5 shadow-xs" aria-labelledby="cuenta-titulo">
          <div class="flex items-start gap-3">
            <span class="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-brand-soft text-brand">
              <i class="pi pi-user" aria-hidden="true"></i>
            </span>
            <div>
              <h2 id="cuenta-titulo" class="text-base font-bold text-ink">Tu cuenta</h2>
              <p class="text-sm text-muted">Tus datos, tu nivel y tus roles.</p>
            </div>
          </div>
          <dl class="grid gap-3 text-sm sm:grid-cols-2">
            <div>
              <dt class="text-meta text-muted">Nombre</dt>
              <dd class="font-semibold text-ink">{{ usuario.fullName }}</dd>
            </div>
            <div class="min-w-0">
              <dt class="text-meta text-muted">Correo</dt>
              <dd class="truncate font-semibold text-ink">{{ usuario.email }}</dd>
            </div>
            <div>
              <dt class="text-meta text-muted">Nivel</dt>
              <dd class="font-semibold text-ink">{{ nivel() }}</dd>
            </div>
            @if (!auth.esSuperAdmin()) {
              <div>
                <dt class="text-meta text-muted">Roles</dt>
                <dd class="font-semibold text-ink">{{ roles() || 'Sin roles' }}</dd>
              </div>
            }
          </dl>
          <a routerLink="/perfil"
            class="inline-flex h-9 items-center gap-1.5 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">
            <i class="pi pi-pencil text-meta" aria-hidden="true"></i>Editar mi perfil y contraseña
          </a>
        </section>
      }

      <!-- Personalización de la empresa -->
      @if (!auth.esSuperAdmin()) {
        <section class="space-y-3 rounded-xl border border-line bg-card p-5 shadow-xs" aria-labelledby="empresa-titulo">
          <div class="flex items-start gap-3">
            <span class="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-brand-soft text-brand">
              <i class="pi pi-palette" aria-hidden="true"></i>
            </span>
            <div>
              <h2 id="empresa-titulo" class="text-base font-bold text-ink">Personalización de la empresa</h2>
              <p class="text-sm text-muted">
                Colores, logotipo, idioma, apariencia predeterminada y orden del menú para todo tu equipo.
              </p>
            </div>
          </div>
          @if (puedePersonalizar()) {
            <a routerLink="/personalizacion"
              class="inline-flex h-9 items-center gap-1.5 rounded-lg bg-brand px-3.5 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong">
              <i class="pi pi-arrow-right text-meta" aria-hidden="true"></i>Abrir personalización
            </a>
          } @else {
            <p class="rounded-lg bg-subtle px-3 py-2 text-meta text-muted">
              La define el Admin de tu empresa o un rol con permiso de personalización.
            </p>
          }
        </section>
      }

      <!-- Ayuda -->
      <section class="flex flex-col gap-3 rounded-xl border border-line bg-card p-5 shadow-xs sm:flex-row sm:items-center">
        <div class="flex flex-1 items-start gap-3">
          <span class="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-brand-soft text-brand">
            <i class="pi pi-question-circle" aria-hidden="true"></i>
          </span>
          <div>
            <h2 class="text-base font-bold text-ink">¿Dudas sobre cómo hacer algo?</h2>
            <p class="text-sm text-muted">El asistente te da los pasos del manual según tu rol y tu plan.</p>
          </div>
        </div>
        <button type="button" (click)="asistente.abierto.set(true)"
          class="inline-flex h-9 items-center justify-center gap-1.5 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">
          <i class="pi pi-comments text-meta" aria-hidden="true"></i>Abrir el asistente
        </button>
      </section>
    </section>
  `,
})
export class ConfiguracionPage {
  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(TenantThemeService);
  protected readonly asistente = inject(AsistenteAyudaService);
  private readonly messages = inject(MessageService);

  protected readonly guardando = signal(false);

  protected readonly opciones = computed<OpcionApariencia[]>(() => [
    {
      valor: 'EMPRESA',
      titulo: this.auth.esSuperAdmin() ? 'Predeterminado' : 'Como la empresa',
      ayuda: this.auth.esSuperAdmin()
        ? 'El modo claro de la plataforma.'
        : `El modo que eligió tu empresa (hoy, ${this.theme.config().modoTema === 'OSCURO' ? 'oscuro' : 'claro'}).`,
      icono: 'pi-building',
    },
    { valor: 'CLARO', titulo: 'Claro', ayuda: 'Fondo claro, ideal con mucha luz.', icono: 'pi-sun' },
    { valor: 'OSCURO', titulo: 'Oscuro', ayuda: 'Fondo oscuro, descansa la vista de noche.', icono: 'pi-moon' },
    {
      valor: 'SISTEMA',
      titulo: 'Según el dispositivo',
      ayuda: 'Sigue el modo claro u oscuro de tu computadora o teléfono.',
      icono: 'pi-desktop',
    },
  ]);

  protected readonly nivel = computed(() => {
    switch (this.auth.nivel()) {
      case 'SUPER_ADMIN':
        return 'Super Admin de la plataforma';
      case 'ADMIN':
        return 'Admin de la empresa';
      default:
        return 'Usuario';
    }
  });

  protected readonly roles = computed(() => (this.auth.currentUser()?.roles ?? []).map(rolLabel).join(', '));

  protected readonly puedePersonalizar = computed(() => {
    this.auth.userPermissions();
    return this.auth.hasPermission(Permissions.PERSONALIZACION_EDITAR);
  });

  protected elegir(tema: TemaPreferido): void {
    if (this.guardando() || this.theme.tema() === tema) return;
    const anterior = this.theme.tema();
    this.theme.establecerTema(tema);
    this.guardando.set(true);
    this.auth.guardarTema(tema).subscribe({
      next: () => {
        this.guardando.set(false);
        this.messages.add({ severity: 'success', summary: 'Apariencia guardada', life: 2500 });
      },
      error: () => {
        this.guardando.set(false);
        this.theme.establecerTema(anterior);
        this.messages.add({
          severity: 'error',
          summary: 'No se pudo guardar la apariencia',
          detail: 'Revisa tu conexión e inténtalo de nuevo.',
        });
      },
    });
  }
}

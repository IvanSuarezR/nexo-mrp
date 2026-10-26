/* ===================================================================
   layout público SaaS  –  public-layout.ts
   Cabecera simple con logo, enlace a /planes y botón "Iniciar sesión"
   =================================================================== */
import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterOutlet } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { filter, map } from 'rxjs';
import { PublicFooter } from './public-footer';

@Component({
  selector: 'app-public-layout',
  standalone: true,
  imports: [RouterOutlet, RouterLink, PublicFooter],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="h-screen h-[100dvh] overflow-y-auto flex flex-col bg-slate-50 dark:bg-surface-900">
      <!-- Cabecera -->
      <header
        class="sticky top-0 z-50 bg-white/95 dark:bg-surface-800/95 backdrop-blur-md border-b border-slate-100 dark:border-surface-700 shrink-0"
      >
        <div class="page-container h-20 flex items-center justify-between">
          <!-- Logo: sin ml-*, pegado al margen izquierdo de la cuadrícula -->
          <a routerLink="/" class="flex items-center no-underline group py-1">
            <img
              src="logo-nexo.png"
              alt="Nexo MRP"
              class="h-12 w-auto object-contain transition-transform group-hover:scale-105"
            />
          </a>

          <!-- Menú central -->
          <nav class="hidden md:flex items-center gap-8 text-sm">
            <a
              routerLink="/"
              class="text-slate-900 font-semibold border-b-2 border-blue-600 pb-1 no-underline"
              >Inicio</a
            >
            <a
              routerLink="/"
              fragment="caracteristicas"
              class="text-slate-600 hover:text-slate-900 font-medium transition-colors no-underline"
              >Características</a
            >
            <a
              routerLink="/planes"
              class="text-slate-600 hover:text-slate-900 font-medium transition-colors no-underline"
              >Planes</a
            >
            <a
              routerLink="/"
              fragment="caracteristicas"
              class="text-slate-600 hover:text-slate-900 font-medium transition-colors no-underline"
              >Recursos</a
            >
            <a
              routerLink="/"
              fragment="multitenant"
              class="text-slate-600 hover:text-slate-900 font-medium transition-colors no-underline"
              >Contacto</a
            >
          </nav>

          <!-- Botones: pegados al margen derecho de la cuadrícula -->
          <div class="flex items-center gap-3">
            <i class="pi pi-user text-blue-600 text-sm hidden sm:inline-block"></i>
            <a
              routerLink="/login"
              class="inline-flex items-center px-4 py-2 text-xs font-semibold text-blue-600 hover:text-blue-700 border border-blue-600 rounded-xl hover:bg-blue-50 transition-colors no-underline"
            >
              Iniciar sesión
            </a>
            <a
              routerLink="/registro-empresa"
              [queryParams]="{ plan: 'gratis' }"
              class="inline-flex items-center px-4 py-2 text-xs font-semibold text-white bg-blue-600 hover:bg-blue-700 rounded-xl shadow-md shadow-blue-500/25 transition-all no-underline"
            >
              Comenzar gratis
            </a>
          </div>
        </div>
      </header>

      <!-- Contenido de la ruta pública -->
      <main class="flex-1 flex flex-col">
        <router-outlet />
      </main>

      <!-- Pie de página corporativo completo para vistas secundarias (/registro-empresa, /planes, etc.) -->
      @if (!isLanding()) {
        <app-public-footer />
      }
    </div>
  `,
})
export class PublicLayout {
  private readonly router = inject(Router);
  readonly year = new Date().getFullYear();

  private readonly currentUrl = toSignal(
    this.router.events.pipe(
      filter((e) => e instanceof NavigationEnd),
      map((e) => (e as NavigationEnd).urlAfterRedirects),
    ),
    { initialValue: this.router.url },
  );

  readonly isLanding = computed(() => {
    const raw = this.currentUrl() ?? '';
    const clean = raw.split('?')[0].split('#')[0];
    return clean === '/' || clean === '';
  });
}

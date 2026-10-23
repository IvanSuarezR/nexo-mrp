/* ===================================================================
   layout público SaaS  –  public-layout.ts
   Cabecera simple con logo, enlace a /planes y botón "Iniciar sesión"
   =================================================================== */
import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';
import { ButtonModule } from 'primeng/button';

@Component({
  selector: 'app-public-layout',
  standalone: true,
  imports: [RouterOutlet, RouterLink, ButtonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="h-screen h-[100dvh] overflow-y-auto flex flex-col bg-slate-50 dark:bg-surface-900">
      <!-- Cabecera -->
      <header class="sticky top-0 z-50 bg-white dark:bg-surface-800 shadow-sm border-b border-surface-200 dark:border-surface-700 shrink-0">
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between">
          <!-- Logo -->
          <a routerLink="/planes" class="flex items-center gap-2 text-primary-600 font-bold text-xl no-underline">
            <svg class="w-8 h-8" viewBox="0 0 32 32" fill="none" xmlns="http://www.w3.org/2000/svg">
              <rect width="32" height="32" rx="8" fill="currentColor"/>
              <path d="M8 22L12 10L16 18L20 14L24 22" stroke="white" stroke-width="2.5"
                    stroke-linecap="round" stroke-linejoin="round"/>
            </svg>
            Nexo MRP
          </a>
          <!-- Navegación -->
          <nav class="flex items-center gap-4">
            <a routerLink="/planes"
               class="text-surface-600 hover:text-primary-600 font-medium transition-colors no-underline text-sm">
              Planes
            </a>
            <p-button
              label="Iniciar sesión"
              severity="primary"
              size="small"
              routerLink="/login"
            />
          </nav>
        </div>
      </header>

      <!-- Contenido de la ruta pública -->
      <main class="flex-1 flex flex-col">
        <router-outlet />
      </main>

      <!-- Pie de página mínimo -->
      <footer class="py-6 text-center text-slate-400 text-xs shrink-0">
        © {{ year }} Nexo MRP — Sistema de Planificación de Requerimientos de Materiales
      </footer>
    </div>
  `,
})
export class PublicLayout {
  readonly year = new Date().getFullYear();
}

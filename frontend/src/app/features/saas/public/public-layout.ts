import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-public-layout',
  standalone: true,
  imports: [RouterOutlet, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="h-screen w-full overflow-y-auto overflow-x-hidden flex flex-col bg-[#07111e] text-slate-100 font-sans selection:bg-blue-400 selection:text-slate-950"
    >
      <!-- Navbar integrado al fondo del Hero -->
      <header
        class="sticky top-0 z-50 bg-[#07111e]/90 backdrop-blur-md border-b border-slate-800/80 shrink-0"
      >
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-20 flex items-center justify-between">
          <!-- Logo NexoMRP con imagen (transparente) -->
          <a routerLink="/" class="flex items-center no-underline cursor-pointer group">
            <img
              src="logo-nexo.png"
              alt="NexoMRP"
              class="h-12 w-auto object-contain transition-transform group-hover:scale-105 drop-shadow-[0_2px_10px_rgba(59,130,246,0.25)]"
            />
          </a>
          <!-- Enlaces centrales -->
          <nav class="hidden md:flex items-center gap-8 text-sm font-medium text-slate-300">
            <a routerLink="/" class="text-cyan-400 border-b-2 border-cyan-400 pb-1 font-semibold"
              >Inicio</a
            >
            <a href="#caracteristicas" class="hover:text-cyan-400 transition-colors pb-1"
              >Características</a
            >
            <a href="#planes" class="hover:text-cyan-400 transition-colors pb-1">Planes</a>
            <a href="#clientes" class="hover:text-cyan-400 transition-colors pb-1">Clientes</a>
            <a href="#contacto" class="hover:text-cyan-400 transition-colors pb-1">Contacto</a>
          </nav>

          <!-- Botón de inicio de sesión y Solicitar Demo redondeado -->
          <div class="flex items-center gap-4">
            <a
              routerLink="/login"
              class="hidden sm:inline-flex items-center gap-1.5 text-xs font-semibold text-slate-300 hover:text-white transition-colors"
            >
              <i class="pi pi-user text-xs"></i>
              <span>Iniciar sesión</span>
            </a>
            <a
              routerLink="/registro-empresa"
              class="px-6 py-2.5 rounded-full bg-gradient-to-r from-blue-600 to-cyan-600 hover:from-blue-500 hover:to-cyan-500 text-white text-xs font-extrabold shadow-lg shadow-blue-500/25 transition-all flex items-center gap-2 cursor-pointer"
            >
              <span>Comenzar gratis</span>
              <i class="pi pi-arrow-right text-[10px]"></i>
            </a>
          </div>
        </div>
      </header>

      <!-- Outlet principal con scroll fluido -->
      <main class="w-full flex-1 shrink-0">
        <router-outlet />
      </main>
    </div>
  `,
})
export class PublicLayout {}

import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-public-layout',
  standalone: true,
  imports: [RouterOutlet, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="h-screen w-full overflow-y-auto overflow-x-hidden flex flex-col bg-[#07111e] text-slate-100 font-sans selection:bg-emerald-400 selection:text-slate-950">
      
      <!-- Navbar integrado al fondo del Hero -->
      <header class="sticky top-0 z-50 bg-[#07111e]/90 backdrop-blur-md border-b border-slate-800/80 shrink-0">
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-20 flex items-center justify-between">
          
          <!-- Logo NexoMRP idéntico a la imagen -->
          <a routerLink="/" class="flex items-center gap-2.5 no-underline cursor-pointer group">
            <div class="w-9 h-9 rounded-xl bg-gradient-to-tr from-emerald-500 to-teal-400 flex items-center justify-center text-slate-950 font-black text-xl shadow-lg shadow-emerald-500/20">
              N
            </div>
            <span class="text-2xl font-black tracking-tight text-white">
              Nexo<span class="text-white">MRP</span>
            </span>
          </a>

          <!-- Enlaces centrales -->
          <nav class="hidden md:flex items-center gap-8 text-sm font-medium text-slate-300">
            <a routerLink="/" class="text-emerald-400 border-b-2 border-emerald-400 pb-1 font-semibold">Inicio</a>
            <a href="#caracteristicas" class="hover:text-emerald-400 transition-colors pb-1">Características</a>
            <a href="#planes" class="hover:text-emerald-400 transition-colors pb-1">Planes</a>
            <a href="#clientes" class="hover:text-emerald-400 transition-colors pb-1">Clientes</a>
            <a href="#contacto" class="hover:text-emerald-400 transition-colors pb-1">Contacto</a>
          </nav>

          <!-- Botón de inicio de sesión y Solicitar Demo redondeado -->
          <div class="flex items-center gap-4">
            <a routerLink="/login" class="hidden sm:inline-flex items-center gap-1.5 text-xs font-semibold text-slate-300 hover:text-white transition-colors">
              <i class="pi pi-user text-xs"></i>
              <span>Iniciar sesión</span>
            </a>
            <a
              routerLink="/registro-empresa"
              class="px-6 py-2.5 rounded-full bg-[#27e3ab] hover:bg-[#20cf9b] text-slate-950 text-xs font-extrabold shadow-lg shadow-emerald-500/25 transition-all flex items-center gap-2 cursor-pointer"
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
  `
})
export class PublicLayout {}

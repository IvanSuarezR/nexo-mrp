import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';
import { SeccionesPublicas, SeccionPublica } from './secciones-publicas.service';

@Component({
  selector: 'app-public-layout',
  standalone: true,
  imports: [RouterOutlet, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div data-desplazamiento-publico class="h-screen w-full overflow-y-auto overflow-x-hidden flex flex-col bg-[#07111e] text-slate-100 font-sans selection:bg-blue-400 selection:text-slate-950">
      
      <!-- Navbar integrado al fondo del Hero -->
      <header class="sticky top-0 z-50 bg-[#07111e]/90 backdrop-blur-md border-b border-slate-800/80 shrink-0">
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-20 flex items-center justify-between">
          
          <!-- Logo NexoMRP con imagen (transparente) -->
          <a href="/" (click)="ir($event, 'inicio')" class="flex items-center no-underline cursor-pointer group">
            <img
              src="logo-nexo.png"
              alt="NexoMRP"
              class="h-12 w-auto object-contain transition-transform group-hover:scale-105 drop-shadow-[0_2px_10px_rgba(59,130,246,0.25)]"
            />
          </a>

          <!-- Enlaces centrales -->
          <nav class="hidden md:flex items-center gap-8 text-sm font-medium text-slate-300" aria-label="Secciones">
            @for (enlace of enlaces; track enlace.id) {
              <a [href]="enlace.id === 'inicio' ? '/' : '/#' + enlace.id" (click)="ir($event, enlace.id)"
                [attr.aria-current]="secciones.activa() === enlace.id ? 'location' : null"
                class="pb-1 border-b-2 transition-colors"
                [class]="secciones.activa() === enlace.id ? 'text-cyan-400 border-cyan-400 font-semibold' : 'border-transparent hover:text-cyan-400'">
                {{ enlace.texto }}
              </a>
            }
          </nav>

          <!-- Botón de inicio de sesión y Solicitar Demo redondeado -->
          <div class="flex items-center gap-3 sm:gap-4">
            <a routerLink="/login" class="hidden sm:inline-flex items-center gap-1.5 text-xs font-semibold text-slate-300 hover:text-white transition-colors">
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
            <button type="button" (click)="menuAbierto.set(!menuAbierto())" [attr.aria-expanded]="menuAbierto()"
              aria-controls="menu-publico-movil" aria-label="Abrir el menú"
              class="md:hidden w-10 h-10 rounded-lg border border-slate-700 text-slate-200 flex items-center justify-center hover:bg-slate-800">
              <i class="pi" [class.pi-bars]="!menuAbierto()" [class.pi-times]="menuAbierto()"></i>
            </button>
          </div>

        </div>
        @if (menuAbierto()) {
          <nav id="menu-publico-movil" class="md:hidden border-t border-slate-800/80 px-4 py-3 grid gap-1 text-sm font-medium" aria-label="Secciones">
            @for (enlace of enlaces; track enlace.id) {
              <a [href]="enlace.id === 'inicio' ? '/' : '/#' + enlace.id" (click)="ir($event, enlace.id)"
                class="rounded-lg px-3 py-2.5"
                [class]="secciones.activa() === enlace.id ? 'bg-slate-800 text-cyan-400' : 'text-slate-300 hover:bg-slate-800/60'">
                {{ enlace.texto }}
              </a>
            }
            <a routerLink="/login" (click)="menuAbierto.set(false)" class="sm:hidden rounded-lg px-3 py-2.5 text-slate-300 hover:bg-slate-800/60">
              Iniciar sesión
            </a>
          </nav>
        }
      </header>

      <!-- Outlet principal con scroll fluido -->
      <main class="w-full flex-1 shrink-0">
        <router-outlet />
      </main>

    </div>
  `
})
export class PublicLayout {
  protected readonly secciones = inject(SeccionesPublicas);
  protected readonly menuAbierto = signal(false);
  protected readonly enlaces: { id: SeccionPublica; texto: string }[] = [
    { id: 'inicio', texto: 'Inicio' },
    { id: 'caracteristicas', texto: 'Características' },
    { id: 'planes', texto: 'Planes' },
    { id: 'clientes', texto: 'Clientes' },
    { id: 'contacto', texto: 'Contacto' },
  ];

  protected ir(evento: Event, seccion: SeccionPublica): void {
    evento.preventDefault();
    this.menuAbierto.set(false);
    this.secciones.ir(seccion);
  }
}

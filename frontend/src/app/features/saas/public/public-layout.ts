import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';
import { SeccionesPublicas, SeccionPublica } from './secciones-publicas.service';

@Component({
  selector: 'app-public-layout',
  standalone: true,
  imports: [RouterOutlet, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div data-desplazamiento-publico class="h-screen w-full overflow-y-auto overflow-x-hidden flex flex-col bg-[#07111e] text-slate-100 font-sans selection:bg-emerald-400 selection:text-slate-950">
      
      <!-- Navbar integrado al fondo del Hero -->
      <header class="sticky top-0 z-50 bg-[#07111e]/90 backdrop-blur-md border-b border-slate-800/80 shrink-0">
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-20 flex items-center justify-between">
          
          <!-- Logo NexoMRP idéntico a la imagen -->
          <a href="/" (click)="ir($event, 'inicio')" class="flex items-center gap-2.5 no-underline cursor-pointer group">
            <div class="w-9 h-9 rounded-xl bg-gradient-to-tr from-emerald-500 to-teal-400 flex items-center justify-center text-slate-950 font-black text-xl shadow-lg shadow-emerald-500/20">
              N
            </div>
            <span class="text-xl sm:text-2xl font-black tracking-tight text-white">
              Nexo<span class="text-white">MRP</span>
            </span>
          </a>

          <!-- Enlaces centrales -->
          <nav class="hidden md:flex items-center gap-8 text-sm font-medium text-slate-300" aria-label="Secciones">
            @for (enlace of enlaces; track enlace.id) {
              <a [href]="enlace.id === 'inicio' ? '/' : '/#' + enlace.id" (click)="ir($event, enlace.id)"
                [attr.aria-current]="secciones.activa() === enlace.id ? 'location' : null"
                class="pb-1 border-b-2 transition-colors"
                [class]="secciones.activa() === enlace.id ? 'text-emerald-400 border-emerald-400 font-semibold' : 'border-transparent hover:text-emerald-400'">
                {{ enlace.texto }}
              </a>
            }
          </nav>

          <!-- Botón de inicio de sesión y Solicitar Demo redondeado -->
          <div class="flex items-center gap-2 sm:gap-4">
            <a routerLink="/login" class="hidden sm:inline-flex items-center gap-1.5 text-xs font-semibold text-slate-300 hover:text-white transition-colors">
              <i class="pi pi-user text-xs"></i>
              <span>Iniciar sesión</span>
            </a>
            <a
              routerLink="/registro-empresa"
              class="px-4 sm:px-6 py-2.5 rounded-full bg-[#27e3ab] hover:bg-[#20cf9b] text-slate-950 text-xs font-extrabold shadow-lg shadow-emerald-500/25 transition-all flex items-center gap-2 cursor-pointer"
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
                [class]="secciones.activa() === enlace.id ? 'bg-slate-800 text-emerald-400' : 'text-slate-300 hover:bg-slate-800/60'">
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

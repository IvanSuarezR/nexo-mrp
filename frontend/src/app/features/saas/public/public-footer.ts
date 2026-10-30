import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { SeccionesPublicas, SeccionPublica } from './secciones-publicas.service';

@Component({
  selector: 'app-public-footer',
  standalone: true,
  imports: [],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <footer class="bg-[#050c17] text-slate-400 text-xs border-t border-slate-800/90 py-12">
      <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 space-y-8">
        
        <div class="flex flex-col md:flex-row items-center justify-between gap-6">
          <!-- Logo Footer -->
          <div class="flex items-center gap-2.5">
            <div class="w-8 h-8 rounded-lg bg-gradient-to-tr from-emerald-500 to-teal-400 flex items-center justify-center text-slate-950 font-black text-sm">
              N
            </div>
            <span class="text-lg font-black text-white tracking-tight">
              Nexo<span class="text-[#27e3ab]">MRP</span>
            </span>
            <span class="text-slate-500 ml-2 hidden sm:inline">| Tu producción, nuestro propósito.</span>
          </div>

          <!-- Links Footer -->
          <nav class="flex items-center gap-6 font-medium text-slate-300">
            <a href="/" (click)="ir($event, 'inicio')" class="hover:text-[#27e3ab] transition-colors">Inicio</a>
            <a href="/#caracteristicas" (click)="ir($event, 'caracteristicas')" class="hover:text-[#27e3ab] transition-colors">Características</a>
            <a href="/#planes" (click)="ir($event, 'planes')" class="hover:text-[#27e3ab] transition-colors">Planes</a>
            <a href="/#contacto" (click)="ir($event, 'contacto')" class="hover:text-[#27e3ab] transition-colors">Contacto</a>
          </nav>
        </div>

        <div class="border-t border-slate-800/80 pt-6 flex flex-col sm:flex-row items-center justify-between gap-4 text-[11px] text-slate-500">
          <p>© 2026 NexoMRP. Todos los derechos reservados.</p>
        </div>

      </div>
    </footer>
  `
})
export class PublicFooter {
  private readonly secciones = inject(SeccionesPublicas);

  protected ir(evento: Event, seccion: SeccionPublica): void {
    evento.preventDefault();
    this.secciones.ir(seccion);
  }
}

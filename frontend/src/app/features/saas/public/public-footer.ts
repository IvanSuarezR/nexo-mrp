import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-public-footer',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <footer class="bg-[#050c17] text-slate-400 text-xs border-t border-slate-800/90 py-12">
      <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 space-y-8">
        <div class="flex flex-col md:flex-row items-center justify-between gap-6">
          <!-- Logo Footer -->
          <div class="flex items-center gap-3">
            <span
              class="flex items-center rounded-lg bg-white px-2.5 py-1.5 shadow-lg shadow-blue-950/30"
            >
              <img src="logo-nexo.png" alt="NexoMRP" class="h-9 w-auto object-contain" />
            </span>
            <span class="text-slate-500 hidden sm:inline">| Tu producción, nuestro propósito.</span>
          </div>

          <!-- Links Footer -->
          <nav class="flex items-center gap-6 font-medium text-slate-300">
            <a routerLink="/" class="hover:text-cyan-400 transition-colors">Inicio</a>
            <a href="#caracteristicas" class="hover:text-cyan-400 transition-colors"
              >Características</a
            >
            <a href="#planes" class="hover:text-cyan-400 transition-colors">Planes</a>
            <a href="#contacto" class="hover:text-cyan-400 transition-colors">Contacto</a>
          </nav>

          <!-- Redes Sociales -->
          <div class="flex items-center gap-4 text-slate-400">
            <a href="#" class="hover:text-white transition-colors"
              ><i class="pi pi-linkedin text-sm"></i
            ></a>
            <a href="#" class="hover:text-white transition-colors"
              ><i class="pi pi-github text-sm"></i
            ></a>
            <a href="#" class="hover:text-white transition-colors"
              ><i class="pi pi-youtube text-sm"></i
            ></a>
          </div>
        </div>

        <div
          class="border-t border-slate-800/80 pt-6 flex flex-col sm:flex-row items-center justify-between gap-4 text-[11px] text-slate-500"
        >
          <p>© 2026 NexoMRP. Todos los derechos reservados.</p>
          <div class="flex items-center gap-4">
            <a href="#" class="hover:text-slate-400 transition-colors">Términos de servicio</a>
            <span>•</span>
            <a href="#" class="hover:text-slate-400 transition-colors">Política de privacidad</a>
          </div>
        </div>
      </div>
    </footer>
  `,
})
export class PublicFooter {}

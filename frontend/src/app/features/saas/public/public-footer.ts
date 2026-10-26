/* ===================================================================
   Pie de página corporativo SaaS – public-footer.ts
   Componente standalone reutilizable con diseño azul marino #0a1a3a
   =================================================================== */
import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-public-footer',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <footer class="text-slate-400 text-sm pt-14 pb-10 relative overflow-hidden shrink-0"
            style="background-color: #0a1a3a;">
      
      <!-- Círculo azul decorativo semitransparente en la esquina inferior derecha -->
      <div class="absolute -bottom-24 -right-24 w-80 h-80 rounded-full pointer-events-none opacity-25"
           style="background: radial-gradient(circle, #2563eb 0%, #1d4ed8 50%, transparent 70%);"></div>

      <div class="page-container relative z-10">
        
        <div class="flex flex-col md:flex-row items-center justify-between gap-8 pb-10 border-b border-slate-800">
          
          <!-- Logo y Lema -->
          <div class="text-center md:text-left space-y-1">
            <a routerLink="/" class="flex items-center justify-center md:justify-start gap-2.5 text-white no-underline group">
              <img src="logo-nexo.png" alt="Nexo MRP" class="h-8 w-auto object-contain" />
            </a>
            <p class="text-slate-400 text-xs pt-1">Tu producción, nuestro propósito.</p>
          </div>

          <!-- Navegación central del Footer -->
          <div class="flex flex-wrap items-center justify-center gap-8 text-sm text-slate-300">
            <a routerLink="/" class="text-blue-400 font-semibold border-b border-blue-400 pb-0.5 no-underline">Inicio</a>
            <a routerLink="/" fragment="caracteristicas" class="hover:text-white transition-colors no-underline">Características</a>
            <a routerLink="/planes" class="hover:text-white transition-colors no-underline">Planes</a>
            <a routerLink="/" fragment="multitenant" class="hover:text-white transition-colors no-underline">Contacto</a>
          </div>

          <!-- Redes Sociales -->
          <div class="flex items-center gap-5 text-slate-300 text-sm">
            <a href="#" class="hover:text-white cursor-pointer transition-colors text-inherit no-underline" title="LinkedIn">
              <i class="pi pi-linkedin text-base"></i>
            </a>
            <a href="#" class="hover:text-white cursor-pointer transition-colors text-inherit no-underline" title="YouTube">
              <i class="pi pi-youtube text-base"></i>
            </a>
            <a href="#" class="hover:text-white cursor-pointer transition-colors text-inherit no-underline" title="X">
              <i class="pi pi-twitter text-base"></i>
            </a>
          </div>

        </div>

        <!-- Barra de Derechos y Legales -->
        <div class="pt-6 flex flex-col sm:flex-row items-center justify-between gap-4 text-xs text-slate-400">
          <p>© 2025 Nexo MRP. Todos los derechos reservados.</p>
          <div class="flex items-center gap-3">
            <span class="hover:underline cursor-pointer">Términos de servicio</span>
            <span>|</span>
            <span class="hover:underline cursor-pointer">Política de privacidad</span>
          </div>
        </div>

      </div>
    </footer>
  `,
})
export class PublicFooter {
  readonly year = new Date().getFullYear();
}

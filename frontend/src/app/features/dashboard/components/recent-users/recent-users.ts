import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { SkeletonModule } from 'primeng/skeleton';
import { BlockError } from '../block-error/block-error';
import { RouterLink } from '@angular/router';
import { UsuarioResponse } from '@shared/models/usuario.model';
import { rolLabel } from '@core/permissions/role.model';

@Component({
  selector: 'app-recent-users',
  standalone: true,
  imports: [CommonModule, RouterLink, SkeletonModule, BlockError],
  template: `
    <div class="bg-white border border-line rounded-lg p-5 shadow-card flex flex-col justify-between h-full">
      <!-- Header -->
      <div class="flex items-center justify-between gap-4 mb-4">
        <div>
          <h3 class="text-sm font-bold text-slate-900 tracking-tight">Usuarios recientes</h3>
          <p class="text-xs text-muted mt-0.5">Últimas cuentas gestionadas en el sistema</p>
        </div>
        <a
          routerLink="/users"
          class="text-xs font-semibold text-blue-600 hover:text-blue-700 transition-colors flex items-center gap-1 shrink-0"
        >
          <span>Ver usuarios</span>
          <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7" />
          </svg>
        </a>
      </div>

      <!-- Tabla / Lista -->
      @if (loading()) {
        <div class="space-y-3 py-2">
          @for (i of [1, 2, 3, 4]; track i) {
            <div class="flex items-center justify-between gap-3">
              <div class="flex items-center gap-3">
                <p-skeleton shape="circle" size="2rem" />
                <div class="space-y-1">
                  <p-skeleton width="7rem" height="0.75rem" />
                  <p-skeleton width="9rem" height="0.5rem" />
                </div>
              </div>
              <p-skeleton width="4rem" height="1.25rem" />
            </div>
          }
        </div>
      } @else if (error()) {
        <app-block-error [message]="error()!" (retry)="retry.emit()" />
      } @else if (recentUsers().length === 0) {
        <div class="h-44 flex items-center justify-center text-xs text-muted">
          No hay usuarios registrados.
        </div>
      } @else {
        <div class="overflow-x-auto">
          <table class="w-full text-left text-xs">
            <thead>
              <tr class="border-b border-slate-100 text-muted font-medium text-[10px] uppercase tracking-wider">
                <th class="pb-2.5 font-semibold">Usuario</th>
                <th class="pb-2.5 font-semibold">Rol</th>
                <th class="pb-2.5 font-semibold">Estado</th>
                <th class="pb-2.5 font-semibold text-right">Último acceso</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100/80">
              @for (u of recentUsers(); track u.id) {
                <tr class="hover:bg-slate-50/60 transition-colors">
                  <!-- Avatar + Nombre + Correo -->
                  <td class="py-3 pr-3">
                    <div class="flex items-center gap-2.5">
                      <div
                        class="w-7.5 h-7.5 rounded-full bg-slate-900 text-white flex items-center justify-center font-bold text-[11px] shrink-0 select-none"
                      >
                        {{ getInitial(u) }}
                      </div>
                      <div class="overflow-hidden">
                        <p class="font-semibold text-slate-800 truncate">
                          {{ u.nombre }} {{ u.apellido }}
                        </p>
                        <p class="text-[11px] text-muted truncate">{{ u.email }}</p>
                      </div>
                    </div>
                  </td>

                  <!-- Rol Badge oscuro -->
                  <td class="py-3 px-2">
                    <span
                      class="inline-block bg-slate-900 text-white text-[9px] font-bold uppercase tracking-wider px-2 py-0.5 rounded-md truncate max-w-[110px]"
                    >
                      {{ primaryRole(u) }}
                    </span>
                  </td>

                  <!-- Estado Badge -->
                  <td class="py-3 px-2">
                    @if (u.activo) {
                      <span
                        class="inline-flex items-center gap-1 text-[10px] font-semibold text-emerald-700 bg-emerald-50 border border-emerald-200/80 px-2 py-0.5 rounded-md"
                      >
                        <span class="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                        Activo
                      </span>
                    } @else {
                      <span
                        class="inline-flex items-center gap-1 text-[10px] font-semibold text-red-700 bg-red-50 border border-red-200/80 px-2 py-0.5 rounded-md"
                      >
                        <span class="w-1.5 h-1.5 rounded-full bg-red-500"></span>
                        Desactivado
                      </span>
                    }
                  </td>

                  <!-- Último acceso -->
                  <td class="py-3 pl-2 text-right text-muted text-[11px] whitespace-nowrap">
                    {{ formatAccess(u) }}
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RecentUsers {
  readonly usuarios = input<UsuarioResponse[]>([]);
  readonly loading = input<boolean>(false);
  readonly error = input<string | null>(null);
  readonly retry = output<void>();

  readonly recentUsers = computed(() => {
    const list = [...this.usuarios()];
    return list.slice(0, 5);
  });

  getInitial(u: UsuarioResponse): string {
    const n = u.nombre?.trim() || '';
    const a = u.apellido?.trim() || '';
    if (n && a) return (n[0] + a[0]).toUpperCase();
    if (n) return n[0].toUpperCase();
    return 'U';
  }

  primaryRole(u: UsuarioResponse): string {
    if (Array.isArray(u.roles) && u.roles.length > 0) {
      return rolLabel(u.roles[0]);
    }
    return 'Usuario';
  }

  formatAccess(u: UsuarioResponse): string {
    if (u.creadoEn) {
      const d = new Date(u.creadoEn);
      if (!isNaN(d.getTime())) {
        return d.toLocaleDateString('es-ES', { day: '2-digit', month: 'short' });
      }
    }
    return '—';
  }
}

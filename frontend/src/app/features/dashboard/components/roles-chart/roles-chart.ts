import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { UsuarioResponse } from '../../../usuarios/models/usuario.model';
import { ALL_ROLES, AppRole } from '../../../../core/permissions/role.model';

interface RoleCount {
  role: string;
  label: string;
  count: number;
  percentage: number;
}

@Component({
  selector: 'app-roles-chart',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="bg-white border border-slate-200/90 rounded-xl p-5 shadow-xs flex flex-col justify-between h-full">
      <!-- Header -->
      <div class="mb-4">
        <h3 class="text-sm font-bold text-slate-900 tracking-tight">Usuarios por rol</h3>
        <p class="text-xs text-slate-400 mt-0.5">Distribución de perfiles registrados</p>
      </div>

      <!-- Contenido -->
      @if (loading()) {
        <div class="space-y-3 animate-pulse py-2">
          @for (i of [1, 2, 3, 4, 5]; track i) {
            <div class="space-y-1">
              <div class="h-3 w-28 bg-slate-100 rounded"></div>
              <div class="h-4 bg-slate-100 rounded"></div>
            </div>
          }
        </div>
      } @else if (error()) {
        <div class="h-48 flex items-center justify-center text-xs text-red-500">
          No se pudieron cargar los datos de roles.
        </div>
      } @else {
        <div class="space-y-3.5 flex-1 flex flex-col justify-center">
          @for (item of roleCounts(); track item.role) {
            <div class="space-y-1">
              <div class="flex items-center justify-between text-xs font-medium">
                <span class="text-slate-700 font-semibold">{{ item.label }}</span>
                <span class="text-slate-900 font-bold">{{ item.count }}</span>
              </div>
              <div class="w-full bg-slate-100 rounded-full h-2 overflow-hidden">
                <div
                  class="bg-indigo-600 h-2 rounded-full transition-all duration-500"
                  [style.width.%]="item.percentage"
                ></div>
              </div>
            </div>
          }
        </div>
      }

      <div class="pt-3 mt-2 border-t border-slate-100 text-[11px] text-slate-400 text-right">
        Total: <span class="font-bold text-slate-700">{{ totalUsers() }} usuarios</span>
      </div>
    </div>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RolesChart {
  readonly usuarios = input<UsuarioResponse[]>([]);
  readonly loading = input<boolean>(false);
  readonly error = input<boolean>(false);

  readonly totalUsers = computed(() => this.usuarios().length);

  readonly roleCounts = computed<RoleCount[]>(() => {
    const list = this.usuarios();
    const map = new Map<string, number>();

    // Inicializar todos los roles conocidos
    ALL_ROLES.forEach((r) => map.set(r, 0));

    // Contar ocurrencias
    for (const u of list) {
      if (Array.isArray(u.roles)) {
        for (const r of u.roles) {
          map.set(r, (map.get(r) ?? 0) + 1);
        }
      }
    }

    const labels: Record<string, string> = {
      ADMINISTRADOR: 'Administrador',
      PLANIFICADOR: 'Planificador',
      COMPRADOR: 'Comprador',
      ALMACENERO: 'Almacenero',
      JEFE_PRODUCCION: 'Jefe de producción',
      OPERADOR_DE_PLANTA: 'Operador de planta',
    };

    let max = 1;
    map.forEach((count) => {
      if (count > max) max = count;
    });

    const result: RoleCount[] = [];
    map.forEach((count, role) => {
      result.push({
        role,
        label: labels[role] ?? role,
        count,
        percentage: Math.max(Math.round((count / max) * 100), count > 0 ? 6 : 0),
      });
    });

    // Ordenar de mayor a menor
    return result.sort((a, b) => b.count - a.count);
  });
}

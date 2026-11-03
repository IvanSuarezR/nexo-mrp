import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { SkeletonModule } from 'primeng/skeleton';
import { BlockError } from '../block-error/block-error';
import { RouterLink } from '@angular/router';
import { Movimiento } from '@shared/models/movimiento.model';

@Component({
  selector: 'app-recent-activity',
  standalone: true,
  imports: [CommonModule, RouterLink, SkeletonModule, BlockError],
  template: `
    <div class="bg-white border border-line rounded-lg p-5 shadow-card flex flex-col justify-between h-full">
      <!-- Header -->
      <div class="flex items-center justify-between gap-4 mb-4">
        <div>
          <h3 class="text-sm font-bold text-slate-900 tracking-tight">Actividad reciente del sistema</h3>
          <p class="text-xs text-muted mt-0.5">Últimas operaciones registradas</p>
        </div>
        <a
          routerLink="/inventario/saldos"
          class="text-xs font-semibold text-blue-600 hover:text-blue-700 transition-colors flex items-center gap-1 shrink-0"
        >
          <span>Ver todo</span>
          <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7" />
          </svg>
        </a>
      </div>

      <!-- Lista de Actividades -->
      @if (loading()) {
        <div class="space-y-3.5 py-2">
          @for (i of [1, 2, 3, 4]; track i) {
            <div class="flex items-start gap-3">
              <p-skeleton width="2rem" height="2rem" borderRadius="0.5rem" />
              <div class="flex-1 space-y-1.5">
                <p-skeleton width="12rem" height="0.75rem" />
                <p-skeleton width="8rem" height="0.625rem" />
              </div>
            </div>
          }
        </div>
      } @else if (error()) {
        <app-block-error [message]="error()!" (retry)="retry.emit()" />
      } @else if (recentMovimientos().length === 0) {
        <div class="h-44 flex items-center justify-center text-xs text-muted">
          No hay actividad registrada recientemente.
        </div>
      } @else {
        <div class="space-y-3 flex-1 flex flex-col justify-between">
          @for (m of recentMovimientos(); track m.id) {
            <div class="flex items-start gap-3 text-xs">
              <!-- Icono según tipo de movimiento -->
              <div
                class="w-7.5 h-7.5 rounded-lg flex items-center justify-center shrink-0 mt-0.5"
                [ngClass]="{
                  'bg-emerald-50 text-emerald-600': m.tipo === 'ENTRADA',
                  'bg-rose-50 text-rose-600': m.tipo === 'SALIDA',
                  'bg-amber-50 text-amber-600': m.tipo === 'AJUSTE_POSITIVO' || m.tipo === 'AJUSTE_NEGATIVO'
                }"
              >
                @if (m.tipo === 'ENTRADA') {
                  <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 14l-7 7m0 0l-7-7m7 7V3" />
                  </svg>
                } @else if (m.tipo === 'SALIDA') {
                  <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M5 10l7-7m0 0l7 7m-7-7v18" />
                  </svg>
                } @else {
                  <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 6V4m0 2a2 2 0 100 4m0-4a2 2 0 110 4m-6 8a2 2 0 100-4m0 4a2 2 0 110-4m0 4v2m0-6V4m6 6v10m6-2a2 2 0 100-4m0 4a2 2 0 110-4m0 4v2m0-6V4" />
                  </svg>
                }
              </div>

              <!-- Descripción y metadata -->
              <div class="flex-1 min-w-0">
                <p class="font-semibold text-slate-800 truncate">
                  {{ formatTitle(m) }}
                </p>
                <div class="flex items-center gap-2 text-[11px] text-muted mt-0.5">
                  <span class="truncate">{{ m.nombreAlmacen || 'Almacén' }}</span>
                  <span>•</span>
                  <span class="truncate">{{ m.motivo || 'Operación' }}</span>
                </div>
              </div>

              <!-- Tiempo relativo -->
              <span class="text-[11px] text-muted shrink-0 font-medium pt-0.5">
                {{ formatTime(m.fecha) }}
              </span>
            </div>
          }
        </div>
      }
    </div>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RecentActivity {
  readonly movimientos = input<Movimiento[]>([]);
  readonly loading = input<boolean>(false);
  readonly error = input<string | null>(null);
  readonly retry = output<void>();

  readonly recentMovimientos = computed(() => {
    // La API entrega el Kardex de cada almacén en orden cronológico: lo reciente es lo último.
    return [...this.movimientos()]
      .sort((a, b) => new Date(b.fecha ?? 0).getTime() - new Date(a.fecha ?? 0).getTime())
      .slice(0, 5);
  });

  formatTitle(m: Movimiento): string {
    const tipoLabel =
      m.tipo === 'ENTRADA'
        ? 'Entrada'
        : m.tipo === 'SALIDA'
        ? 'Salida'
        : 'Ajuste';
    const cant = Math.abs(Number(m.cantidad) || 0);
    const code = m.codigoArticulo || `Art. #${m.idArticulo}`;
    return `${tipoLabel} de ${cant} u. - ${code}`;
  }

  formatTime(fechaStr?: string): string {
    if (!fechaStr) return '—';
    const date = new Date(fechaStr);
    if (isNaN(date.getTime())) return '—';

    const now = new Date();
    const diffMs = now.getTime() - date.getTime();
    const diffHours = Math.floor(diffMs / (1000 * 60 * 60));
    const diffDays = Math.floor(diffHours / 24);

    if (diffHours < 1) return 'hace un momento';
    if (diffHours < 24) return `hace ${diffHours} h`;
    if (diffDays === 1) return 'ayer';
    if (diffDays < 7) return `hace ${diffDays} d`;
    return date.toLocaleDateString('es-ES', { day: '2-digit', month: 'short' });
  }
}

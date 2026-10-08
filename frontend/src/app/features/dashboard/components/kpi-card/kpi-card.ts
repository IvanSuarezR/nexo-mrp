import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, input } from '@angular/core';

export type KpiVariant = 'blue' | 'emerald' | 'amber' | 'purple';

@Component({
  selector: 'app-kpi-card',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div
      class="bg-white border border-slate-200/90 rounded-xl p-5 flex flex-col justify-between h-full shadow-xs hover:border-slate-300 transition-all duration-200"
    >
      @if (loading()) {
        <div class="animate-pulse space-y-4">
          <div class="flex items-center justify-between">
            <div class="w-10 h-10 bg-slate-100 rounded-lg"></div>
            <div class="h-3 w-24 bg-slate-100 rounded"></div>
          </div>
          <div class="h-8 w-20 bg-slate-100 rounded mt-2"></div>
          <div class="h-3 w-32 bg-slate-100 rounded"></div>
        </div>
      } @else if (error()) {
        <div class="flex flex-col justify-between h-full text-slate-400">
          <div class="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-slate-400">
            {{ label() }}
          </div>
          <div class="text-xs text-red-500 py-3">Error al cargar datos</div>
          <div class="text-[11px] text-slate-400">—</div>
        </div>
      } @else {
        <div>
          <!-- Header de la tarjeta con Icono y Etiqueta -->
          <div class="flex items-center justify-between gap-3">
            <span class="text-[10px] font-bold text-slate-500 uppercase tracking-wider truncate">
              {{ label() }}
            </span>
            <div
              class="w-9 h-9 rounded-lg flex items-center justify-center shrink-0"
              [ngClass]="{
                'bg-blue-50 text-blue-600': variant() === 'blue',
                'bg-emerald-50 text-emerald-600': variant() === 'emerald',
                'bg-amber-50 text-amber-600': variant() === 'amber',
                'bg-purple-50 text-purple-600': variant() === 'purple'
              }"
            >
              @switch (icon()) {
                @case ('users') {
                  <svg class="w-4.5 h-4.5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path
                      stroke-linecap="round"
                      stroke-linejoin="round"
                      stroke-width="2"
                      d="M12 4.354a4 4 0 110 5.292M15 21H3v-1a6 6 0 0112 0v1zm0 0h6v-1a6 6 0 00-9-5.197M13 7a4 4 0 11-8 0 4 4 0 018 0z"
                    />
                  </svg>
                }
                @case ('box') {
                  <svg class="w-4.5 h-4.5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path
                      stroke-linecap="round"
                      stroke-linejoin="round"
                      stroke-width="2"
                      d="M20 7l-8-4-8 4m16 0l-8 4m8-4v10l-8 4m0-10L4 7m8 4v10M4 7v10l8 4"
                    />
                  </svg>
                }
                @case ('alert') {
                  <svg class="w-4.5 h-4.5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path
                      stroke-linecap="round"
                      stroke-linejoin="round"
                      stroke-width="2"
                      d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z"
                    />
                  </svg>
                }
                @case ('arrows') {
                  <svg class="w-4.5 h-4.5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path
                      stroke-linecap="round"
                      stroke-linejoin="round"
                      stroke-width="2"
                      d="M8 7h12m0 0l-4-4m4 4l-4 4m0 6H4m0 0l4 4m-4-4l4-4"
                    />
                  </svg>
                }
              }
            </div>
          </div>

          <!-- Valor principal -->
          <div class="text-2xl sm:text-3xl font-extrabold text-slate-900 tracking-tight mt-2 mb-1">
            {{ value() }}
          </div>
        </div>

        <!-- Subtexto inferior -->
        <div class="text-xs font-medium pt-1" [ngClass]="subtextClass()">
          {{ subtext() }}
        </div>
      }
    </div>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class KpiCard {
  readonly label = input.required<string>();
  readonly value = input<string | number>('0');
  readonly subtext = input<string>('');
  readonly subtextClass = input<string>('text-slate-500');
  readonly icon = input<string>('box');
  readonly variant = input<KpiVariant>('blue');
  readonly loading = input<boolean>(false);
  readonly error = input<boolean>(false);
}

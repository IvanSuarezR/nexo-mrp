/* ===================================================================
   Página /planes  –  planes.ts
   Tarjetas de precios con planes BASICO / PROFESIONAL / ENTERPRISE
   =================================================================== */
import {
  ChangeDetectionStrategy,
  Component,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { DecimalPipe, NgClass } from '@angular/common';
import { ButtonModule } from 'primeng/button';
import { CardModule } from 'primeng/card';
import { TagModule } from 'primeng/tag';
import { ProgressSpinner } from 'primeng/progressspinner';
import { SaasApiService } from '../data/saas-api.service';
import { PlanSuscripcionResponse } from '../data/saas.models';

@Component({
  selector: 'app-planes',
  standalone: true,
  imports: [DecimalPipe, NgClass, RouterLink, ButtonModule, CardModule, TagModule, ProgressSpinner],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="py-16 px-4">
      <!-- Encabezado -->
      <div class="text-center mb-12">
        <h1 class="text-4xl font-bold text-surface-900 dark:text-surface-50 mb-4">
          Elige tu plan
        </h1>
        <p class="text-lg text-surface-500 dark:text-surface-400 max-w-xl mx-auto">
          Comienza gratis y escala cuando lo necesites. Sin sorpresas en la factura.
        </p>
      </div>

      <!-- Carga -->
      @if (loading()) {
        <div class="flex justify-center py-20">
          <p-progress-spinner strokeWidth="4" />
        </div>
      }

      <!-- Error -->
      @if (errorMsg()) {
        <div class="max-w-md mx-auto bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 rounded-xl p-6 text-center">
          <p class="text-red-600 dark:text-red-400 font-medium mb-4">{{ errorMsg() }}</p>
          <p-button label="Reintentar" severity="danger" outlined (onClick)="cargarPlanes()" />
        </div>
      }

      <!-- Tarjetas -->
      @if (!loading() && !errorMsg()) {
        <div class="max-w-6xl mx-auto grid grid-cols-1 md:grid-cols-3 gap-6 items-stretch">
          @for (plan of planes(); track plan.id) {
            <div
              [ngClass]="{
                'ring-2 ring-blue-500 shadow-2xl scale-105': esMasPopular(plan),
                'shadow-lg': !esMasPopular(plan)
              }"
              class="relative rounded-2xl bg-white dark:bg-surface-800 border border-surface-200 dark:border-surface-700 p-8 flex flex-col transition-all duration-200 cursor-pointer hover:border-blue-400 hover:shadow-xl hover:-translate-y-0.5 focus-visible:outline-none focus-visible:ring-4 focus-visible:ring-blue-500/50"
              tabindex="0"
              role="button"
              [attr.aria-label]="'Elegir plan ' + plan.nombre"
              (click)="elegirPlan(plan)"
              (keydown.enter)="elegirPlan(plan)"
              (keydown.space)="$event.preventDefault(); elegirPlan(plan)"
            >
              <!-- Etiqueta "Más popular" -->
              @if (esMasPopular(plan)) {
                <div class="absolute -top-4 left-1/2 -translate-x-1/2">
                  <p-tag value="Más popular" severity="success" class="text-xs font-bold px-3 py-1" />
                </div>
              }

              <!-- Nombre del plan -->
              <h2 class="text-2xl font-bold text-surface-800 dark:text-surface-100 mb-1">
                {{ plan.nombre }}
              </h2>

              <!-- Precio -->
              <div class="mt-2 mb-6">
                <span class="text-4xl font-extrabold text-blue-600 dark:text-blue-400">
                  &#36;{{ plan.precioMensual | number:'1.0-0' }}
                </span>
                <span class="text-surface-400 text-sm ml-1">/mes</span>
              </div>

              <!-- Límites -->
              <ul class="space-y-3 mb-8 flex-1">
                <li class="flex items-center gap-2 text-sm text-surface-600 dark:text-surface-300">
                  <svg class="w-5 h-5 text-green-500 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M5 13l4 4L19 7"/>
                  </svg>
                  <span><strong>{{ plan.maxUsuarios ?? '∞' }}</strong> usuario{{ plan.maxUsuarios === 1 ? '' : 's' }}</span>
                </li>
                <li class="flex items-center gap-2 text-sm text-surface-600 dark:text-surface-300">
                  <svg class="w-5 h-5 text-green-500 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M5 13l4 4L19 7"/>
                  </svg>
                  <span><strong>{{ plan.maxArticulos ?? 'Ilimitado' }}</strong> artículo{{ plan.maxArticulos === 1 ? '' : 's' }}</span>
                </li>
                <li class="flex items-center gap-2 text-sm text-surface-600 dark:text-surface-300">
                  <svg class="w-5 h-5 text-green-500 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M5 13l4 4L19 7"/>
                  </svg>
                  <span><strong>{{ plan.maxAlmacenes ?? 'Ilimitado' }}</strong> almacén{{ plan.maxAlmacenes === 1 ? '' : 'es' }}</span>
                </li>
                <!-- Backups -->
                <li class="flex items-center gap-2 text-sm"
                    [ngClass]="plan.backupsAutomaticos
                      ? 'text-surface-600 dark:text-surface-300'
                      : 'text-surface-400 dark:text-surface-500 line-through'">
                  <svg class="w-5 h-5 shrink-0"
                       [ngClass]="plan.backupsAutomaticos ? 'text-green-500' : 'text-surface-300'"
                       fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2"
                          [attr.d]="plan.backupsAutomaticos
                            ? 'M5 13l4 4L19 7'
                            : 'M6 18L18 6M6 6l12 12'"/>
                  </svg>
                  Backups automáticos
                </li>
                <!-- Reportes/IA -->
                <li class="flex items-center gap-2 text-sm"
                    [ngClass]="plan.reportesVozIa
                      ? 'text-surface-600 dark:text-surface-300'
                      : 'text-surface-400 dark:text-surface-500 line-through'">
                  <svg class="w-5 h-5 shrink-0"
                       [ngClass]="plan.reportesVozIa ? 'text-green-500' : 'text-surface-300'"
                       fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2"
                          [attr.d]="plan.reportesVozIa
                            ? 'M5 13l4 4L19 7'
                            : 'M6 18L18 6M6 6l12 12'"/>
                  </svg>
                  Reportes con IA / voz
                </li>
              </ul>

              <!-- CTA -->
              <p-button
                [label]="esMasPopular(plan) ? 'Comenzar ahora' : 'Elegir plan'"
                [severity]="esMasPopular(plan) ? 'primary' : 'secondary'"
                styleClass="w-full justify-center pointer-events-none"
                tabindex="-1"
              />
            </div>
          }
        </div>
      }

      <!-- Enlace al login -->
      <p class="text-center text-surface-400 text-sm mt-10">
        ¿Ya tienes cuenta?
        <a routerLink="/login" class="text-primary-600 hover:underline ml-1">Inicia sesión</a>
      </p>
    </section>
  `,
})
export class PlanesPage implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly router = inject(Router);

  readonly planes = signal<PlanSuscripcionResponse[]>([]);
  readonly loading = signal(true);
  readonly errorMsg = signal<string | null>(null);

  ngOnInit(): void {
    this.cargarPlanes();
  }

  cargarPlanes(): void {
    this.loading.set(true);
    this.errorMsg.set(null);
    this.api.getPlanes().subscribe({
      next: (data) => {
        this.planes.set(data);
        this.loading.set(false);
      },
      error: () => {
        this.errorMsg.set('No se pudieron cargar los planes. Intenta de nuevo.');
        this.loading.set(false);
      },
    });
  }

  esMasPopular(plan: PlanSuscripcionResponse): boolean {
    return plan.nombre.toUpperCase() === 'PROFESIONAL';
  }

  elegirPlan(plan: PlanSuscripcionResponse): void {
    void this.router.navigate(['/registro-empresa'], { queryParams: { plan: plan.id } });
  }
}

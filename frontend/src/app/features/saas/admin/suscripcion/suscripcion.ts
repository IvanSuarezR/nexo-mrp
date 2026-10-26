/* ===================================================================
   Página /administracion/suscripcion  –  suscripcion.ts
   Visible solo para ADMINISTRADOR. Muestra plan, estado, fechas,
   días restantes y barras de consumo (usuarios, artículos, almacenes).
   =================================================================== */
import {
  ChangeDetectionStrategy,
  Component,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { DatePipe, DecimalPipe, NgClass } from '@angular/common';

import { ButtonModule } from 'primeng/button';
import { CardModule } from 'primeng/card';
import { TagModule } from 'primeng/tag';
import { ProgressBar } from 'primeng/progressbar';
import { ProgressSpinner } from 'primeng/progressspinner';

import { SaasApiService } from '../../data/saas-api.service';
import { SaasStore } from '../../data/saas.store';
import { ConsumoRecursoDto, MiSuscripcionResponse } from '../../data/saas.models';
import { UpgradePlanDialog } from './upgrade-plan-dialog';

@Component({
  selector: 'app-suscripcion',
  standalone: true,
  imports: [
    NgClass,
    DecimalPipe,
    DatePipe,
    ButtonModule,
    CardModule,
    TagModule,
    ProgressBar,
    ProgressSpinner,
    UpgradePlanDialog,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="p-6 max-w-4xl mx-auto">
      <!-- Encabezado de página -->
      <div class="mb-8 flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 class="text-3xl font-bold text-surface-800 dark:text-surface-100">Mi suscripción</h1>
          <p class="text-surface-400 mt-1">Estado y consumo del plan empresarial</p>
        </div>
        <div class="flex gap-2">
          <p-button
            label="Mejorar plan"
            icon="pi pi-arrow-up"
            [disabled]="!datos() || !!datos()?.solicitudUpgradePendiente"
            (onClick)="upgradeVisible.set(true)"
          />
          <p-button
            label="Actualizar"
            icon="pi pi-refresh"
            severity="secondary"
            outlined
            (onClick)="cargar()"
            [loading]="loading()"
          />
        </div>
      </div>

      <!-- Spinner de carga inicial -->
      @if (loading() && !datos()) {
        <div class="flex justify-center py-20">
          <p-progress-spinner strokeWidth="4"/>
        </div>
      }

      <!-- Error -->
      @if (errorMsg()) {
        <div class="bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 rounded-xl p-6 text-center mb-6">
          <p class="text-red-600 dark:text-red-400 font-medium">{{ errorMsg() }}</p>
          <p-button label="Reintentar" severity="danger" outlined styleClass="mt-4" (onClick)="cargar()"/>
        </div>
      }

      @if (datos(); as d) {
        @if (d.estado === 'PENDIENTE_VERIFICACION') {
          <div
            class="mb-6 rounded-2xl border border-amber-300 bg-amber-50 p-6 dark:border-amber-700 dark:bg-amber-900/20"
            data-testid="suscripcion-pendiente-verificacion"
          >
            <div class="flex items-start gap-3">
              <i class="pi pi-clock mt-0.5 text-xl text-amber-600"></i>
              <div>
                <p class="text-sm font-bold text-amber-900 dark:text-amber-200">
                  Pago pendiente de verificación
                </p>
                <p class="mt-2 text-sm text-amber-800 dark:text-amber-300">
                  Registramos tu empresa con el plan <strong>{{ d.plan.nombre }}</strong> y el
                  comprobante enviado. Un SUPER_ADMIN debe verificarlo antes de que puedas operar.
                  Te avisaremos cuando la suscripción quede activa.
                </p>
              </div>
            </div>
          </div>
        }

        <!-- Tarjeta principal: Plan + Estado -->
        <div class="bg-white dark:bg-surface-800 rounded-2xl shadow border border-surface-200 dark:border-surface-700 p-6 mb-6">
          <div class="flex flex-wrap items-start justify-between gap-4">
            <div>
              <p class="text-sm text-surface-400 mb-1">Plan actual</p>
              <h2 class="text-2xl font-bold text-surface-800 dark:text-surface-100">{{ d.plan.nombre }}</h2>
              <p class="text-primary-600 dark:text-primary-400 font-semibold mt-1">
                &#36;{{ d.plan.precioMensual | number:'1.0-0' }}/mes
              </p>
            </div>
            <!-- Estado con p-tag según valor -->
            <div class="flex flex-col items-end gap-2">
              <p-tag
                [value]="d.estado"
                [severity]="
                  d.estado === 'ACTIVA'
                    ? 'success'
                    : d.estado === 'PENDIENTE_VERIFICACION'
                      ? 'warn'
                      : 'danger'
                "
              />
            </div>
          </div>

          <!-- Fechas y días -->
          <div class="mt-6 grid grid-cols-1 sm:grid-cols-3 gap-4">
            <div class="bg-surface-50 dark:bg-surface-700 rounded-xl p-4">
              <p class="text-xs text-surface-400 mb-1">Inicio</p>
              <p class="font-semibold text-surface-700 dark:text-surface-200">
                {{ d.fechaInicio | date:'dd/MM/yyyy' }}
              </p>
            </div>
            <div class="bg-surface-50 dark:bg-surface-700 rounded-xl p-4">
              <p class="text-xs text-surface-400 mb-1">Vencimiento</p>
              <p class="font-semibold text-surface-700 dark:text-surface-200">
                {{ d.fechaFin ? (d.fechaFin | date:'dd/MM/yyyy') : 'Permanente' }}
              </p>
            </div>
            <div
              class="rounded-xl p-4"
              [ngClass]="d.diasRestantes === null
                ? 'bg-green-50 dark:bg-green-900/20'
                : d.diasRestantes <= 7
                  ? 'bg-red-50 dark:bg-red-900/20'
                  : d.diasRestantes <= 30
                    ? 'bg-yellow-50 dark:bg-yellow-900/20'
                    : 'bg-green-50 dark:bg-green-900/20'"
            >
              <p class="text-xs text-surface-400 mb-1">Días restantes</p>
              <p class="font-bold text-lg"
                 [ngClass]="d.diasRestantes === null
                   ? 'text-green-600 dark:text-green-400'
                   : d.diasRestantes <= 7
                     ? 'text-red-600 dark:text-red-400'
                     : d.diasRestantes <= 30
                       ? 'text-yellow-600 dark:text-yellow-400'
                       : 'text-green-600 dark:text-green-400'">
                {{ d.diasRestantes === null ? 'Ilimitado' : d.diasRestantes }}
              </p>
            </div>
          </div>
        </div>

        @if (d.solicitudUpgradePendiente; as solicitud) {
          <div
            class="mb-6 rounded-2xl border border-amber-200 bg-amber-50 p-6 dark:border-amber-800 dark:bg-amber-900/20"
            data-testid="solicitud-upgrade-pendiente"
          >
            <p class="text-sm font-semibold text-amber-900 dark:text-amber-200">
              Solicitud de upgrade pendiente
            </p>
            <p class="mt-2 text-sm text-amber-800 dark:text-amber-300">
              Solicitaste el plan <strong>{{ solicitud.planSolicitadoNombre }}</strong>
              ({{ solicitud.periodicidad === 'ANUAL' ? 'anual' : 'mensual' }}). Tu plan actual sigue
              siendo <strong>{{ d.plan.nombre }}</strong> hasta que se verifique el comprobante.
            </p>
            <p class="mt-2 text-xs text-amber-700 dark:text-amber-400">
              Comprobante: <span class="font-mono">{{ solicitud.referenciaPago }}</span> · Enviada:
              {{ solicitud.fechaSolicitud | date:'dd/MM/yyyy' }}
            </p>
          </div>
        }

        <!-- Consumo de recursos -->
        <div class="bg-white dark:bg-surface-800 rounded-2xl shadow border border-surface-200 dark:border-surface-700 p-6">
          <h3 class="text-lg font-semibold text-surface-700 dark:text-surface-200 mb-6">Consumo de recursos</h3>
          <div class="space-y-6">
            <div class="space-y-2">
              <div class="flex justify-between text-sm">
                <span class="font-medium text-surface-600 dark:text-surface-300">Usuarios</span>
                <span class="text-surface-500">
                  {{ d.usuarios.usados }} /
                  {{ d.usuarios.ilimitado ? '∞' : d.usuarios.limite }}
                </span>
              </div>
              @if (!d.usuarios.ilimitado && d.usuarios.limite) {
                <p-progressbar
                  [value]="porcentaje(d.usuarios)"
                  [color]="progressColor(d.usuarios)"
                />
              } @else {
                <div class="h-2.5 bg-green-100 dark:bg-green-900/30 rounded-full flex items-center px-3">
                  <span class="text-green-500 text-xs font-medium">Ilimitado</span>
                </div>
              }
            </div>

            <div class="space-y-2">
              <div class="flex justify-between text-sm">
                <span class="font-medium text-surface-600 dark:text-surface-300">Artículos</span>
                <span class="text-surface-500">
                  {{ d.articulos.usados }} /
                  {{ d.articulos.ilimitado ? '∞' : d.articulos.limite }}
                </span>
              </div>
              @if (!d.articulos.ilimitado && d.articulos.limite) {
                <p-progressbar
                  [value]="porcentaje(d.articulos)"
                  [color]="progressColor(d.articulos)"
                />
              } @else {
                <div class="h-2.5 bg-green-100 dark:bg-green-900/30 rounded-full flex items-center px-3">
                  <span class="text-green-500 text-xs font-medium">Ilimitado</span>
                </div>
              }
            </div>

            <div class="space-y-2">
              <div class="flex justify-between text-sm">
                <span class="font-medium text-surface-600 dark:text-surface-300">Almacenes</span>
                <span class="text-surface-500">
                  {{ d.almacenes.usados }} /
                  {{ d.almacenes.ilimitado ? '∞' : d.almacenes.limite }}
                </span>
              </div>
              @if (!d.almacenes.ilimitado && d.almacenes.limite) {
                <p-progressbar
                  [value]="porcentaje(d.almacenes)"
                  [color]="progressColor(d.almacenes)"
                />
              } @else {
                <div class="h-2.5 bg-green-100 dark:bg-green-900/30 rounded-full flex items-center px-3">
                  <span class="text-green-500 text-xs font-medium">Ilimitado</span>
                </div>
              }
            </div>
          </div>
        </div>
      }

      <app-upgrade-plan-dialog
        [visible]="upgradeVisible()"
        [suscripcion]="datos()"
        (visibleChange)="upgradeVisible.set($event)"
        (actualizada)="actualizarStore($event)"
      />
    </div>
  `,
})
export class SuscripcionPage implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly store = inject(SaasStore);

  readonly loading = signal(false);
  readonly errorMsg = signal<string | null>(null);
  readonly upgradeVisible = signal(false);
  readonly datos = this.store.suscripcion;

  ngOnInit(): void {
    if (!this.store.suscripcion()) {
      this.cargar();
    }
  }

  cargar(): void {
    this.loading.set(true);
    this.errorMsg.set(null);
    this.api.getMiSuscripcion().subscribe({
      next: (data) => {
        this.store.setSuscripcion(data);
        this.loading.set(false);
      },
      error: () => {
        this.errorMsg.set('No se pudo cargar la información de la suscripción.');
        this.loading.set(false);
      },
    });
  }

  actualizarStore(suscripcion: MiSuscripcionResponse): void {
    this.store.setSuscripcion(suscripcion);
    this.errorMsg.set(null);
  }

  porcentaje(recurso: ConsumoRecursoDto): number {
    if (!recurso.limite || recurso.limite === 0) return 0;
    return Math.min(100, Math.round((recurso.usados / recurso.limite) * 100));
  }


  progressColor(recurso: ConsumoRecursoDto): string {
    const pct = this.porcentaje(recurso);
    if (pct >= 90) return '#ef4444'; // red-500
    if (pct >= 80) return '#f59e0b'; // amber-500
    return '#22c55e'; // green-500
  }
}

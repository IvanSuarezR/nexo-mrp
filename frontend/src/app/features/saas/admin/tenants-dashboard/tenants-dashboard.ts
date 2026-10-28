import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { MessageService } from 'primeng/api';
import { SaasApiService } from '../../data/saas-api.service';
import { TenantResumenDto } from '../../data/saas.models';
import { TenantAuditContextService } from '@core/tenant/tenant-audit-context.service';

@Component({
  selector: 'app-tenants-dashboard',
  standalone: true,
  imports: [DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="mx-auto max-w-7xl space-y-6 p-6">
      <header class="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p class="text-sm font-semibold uppercase tracking-wide text-primary-600">Plataforma SaaS</p>
          <h1 class="mt-1 text-3xl font-bold text-surface-900 dark:text-surface-100">
            Consola global de tenants
          </h1>
          <p class="mt-2 text-surface-500">Supervisa empresas, suscripciones y uso de recursos.</p>
        </div>
        <button
          type="button"
          class="rounded-lg border border-surface-300 px-4 py-2 font-medium text-surface-700 hover:bg-surface-100 disabled:opacity-50"
          [disabled]="loading()"
          (click)="cargar()"
        >
          {{ loading() ? 'Actualizando…' : 'Actualizar' }}
        </button>
      </header>

      @if (error()) {
        <div role="alert" class="rounded-xl border border-red-200 bg-red-50 p-4 text-red-800">
          <p>{{ error() }}</p>
          <button type="button" class="mt-2 font-semibold underline" (click)="cargar()">Reintentar</button>
        </div>
      }

      <section aria-label="Métricas globales" class="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <article class="rounded-xl border border-surface-200 bg-white p-5 shadow-sm dark:bg-surface-800">
          <p class="text-sm text-surface-500">Empresas registradas</p>
          <p class="mt-2 text-3xl font-bold">{{ totalEmpresas() }}</p>
        </article>
        <article class="rounded-xl border border-surface-200 bg-white p-5 shadow-sm dark:bg-surface-800">
          <p class="text-sm text-surface-500">Plan GRATIS</p>
          <p class="mt-2 text-3xl font-bold">{{ empresasGratis() }}</p>
        </article>
        <article class="rounded-xl border border-surface-200 bg-white p-5 shadow-sm dark:bg-surface-800">
          <p class="text-sm text-surface-500">Planes comerciales</p>
          <p class="mt-2 text-3xl font-bold">{{ empresasComerciales() }}</p>
        </article>
        <article class="rounded-xl border border-surface-200 bg-white p-5 shadow-sm dark:bg-surface-800">
          <p class="text-sm text-surface-500">Usuarios del sistema</p>
          <p class="mt-2 text-3xl font-bold">{{ totalUsuarios() }}</p>
        </article>
      </section>

      <section class="overflow-hidden rounded-xl border border-surface-200 bg-white shadow-sm dark:bg-surface-800">
        <div class="flex items-center justify-between border-b border-surface-200 px-5 py-4">
          <h2 class="text-lg font-semibold">Empresas</h2>
          <span class="text-sm text-surface-500">{{ tenants().length }} tenants activos</span>
        </div>

        @if (loading() && tenants().length === 0) {
          <div class="p-10 text-center text-surface-500">Cargando empresas…</div>
        } @else if (tenants().length === 0 && !error()) {
          <div class="p-10 text-center text-surface-500">No hay empresas activas registradas.</div>
        } @else {
          <div class="overflow-x-auto">
            <table class="w-full min-w-[950px] text-left text-sm">
              <thead class="bg-surface-50 text-xs uppercase text-surface-500 dark:bg-surface-700">
                <tr>
                  <th scope="col" class="px-5 py-3">Empresa / NIT</th>
                  <th scope="col" class="px-5 py-3">Administrador</th>
                  <th scope="col" class="px-5 py-3">Plan</th>
                  <th scope="col" class="px-5 py-3">Suscripción</th>
                  <th scope="col" class="px-5 py-3">Recursos usados</th>
                  <th scope="col" class="px-5 py-3">Acciones</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-surface-200">
                @for (tenant of tenants(); track tenant.idEmpresa) {
                  <tr>
                    <td class="px-5 py-4">
                      <p class="font-semibold text-surface-900 dark:text-surface-100">{{ tenant.razonSocial }}</p>
                      <p class="mt-1 text-xs text-surface-500">NIT: {{ tenant.nit || '—' }}</p>
                      <p class="mt-1 text-xs text-surface-400">
                        Registrada: {{ tenant.fechaRegistro ? (tenant.fechaRegistro | date:'dd/MM/yyyy') : '—' }}
                      </p>
                    </td>
                    <td class="px-5 py-4">
                      <p class="font-medium">{{ tenant.adminNombre || 'Sin administrador' }}</p>
                      <p class="mt-1 text-xs text-surface-500">{{ tenant.adminEmail || '—' }}</p>
                    </td>
                    <td class="px-5 py-4">
                      <p class="font-semibold">{{ tenant.planActual || 'Sin plan' }}</p>
                      <p class="mt-1 text-xs text-surface-500">{{ tenant.periodicidad || '—' }}</p>
                      @if (tenant.solicitudUpgradePendiente; as solicitud) {
                        <p class="mt-2 text-xs font-semibold text-amber-700">
                          Solicitud: {{ solicitud.planSolicitadoNombre }} ({{ solicitud.periodicidad }})
                        </p>
                        <p class="text-[11px] text-surface-500">Comprobante: {{ solicitud.referenciaPago }}</p>
                      }
                    </td>
                    <td class="px-5 py-4">
                      <span class="rounded-full px-2.5 py-1 text-xs font-semibold" [class]="claseEstado(tenant.estadoSuscripcion)">
                        {{ tenant.estadoSuscripcion }}
                      </span>
                      <p class="mt-2 text-xs text-surface-500">
                        Vence: {{ tenant.fechaVencimiento ? (tenant.fechaVencimiento | date:'dd/MM/yyyy') : 'Permanente' }}
                      </p>
                    </td>
                    <td class="px-5 py-4">
                      <p>{{ tenant.totalUsuarios }} usuarios</p>
                      <p class="mt-1 text-xs text-surface-500">{{ tenant.totalArticulos }} artículos</p>
                    </td>
                    <td class="px-5 py-4">
                      <div class="flex flex-wrap gap-2">
                        @if (tenant.estadoSuscripcion === 'PENDIENTE_VERIFICACION') {
                          <button
                            type="button"
                            class="rounded-md border border-emerald-300 bg-emerald-50 px-3 py-1.5 text-xs font-semibold text-emerald-700 hover:bg-emerald-100 disabled:opacity-50"
                            [disabled]="saving()"
                            (click)="aprobarComprobante(tenant)"
                          >
                            Aprobar comprobante
                          </button>
                          <button
                            type="button"
                            class="rounded-md border border-red-300 bg-red-50 px-3 py-1.5 text-xs font-semibold text-red-700 hover:bg-red-100 disabled:opacity-50"
                            [disabled]="saving()"
                            (click)="abrirRechazo(tenant)"
                          >
                            Rechazar comprobante
                          </button>
                        } @else if (tenant.solicitudUpgradePendiente) {
                          <button
                            type="button"
                            class="rounded-md border border-emerald-300 bg-emerald-50 px-3 py-1.5 text-xs font-semibold text-emerald-700 hover:bg-emerald-100 disabled:opacity-50"
                            [disabled]="saving()"
                            (click)="aprobarComprobante(tenant)"
                          >
                            Aprobar upgrade
                          </button>
                          <button
                            type="button"
                            class="rounded-md border border-red-300 bg-red-50 px-3 py-1.5 text-xs font-semibold text-red-700 hover:bg-red-100 disabled:opacity-50"
                            [disabled]="saving()"
                            (click)="abrirRechazo(tenant)"
                          >
                            Rechazar upgrade
                          </button>
                        }
                        <button
                          type="button"
                          class="rounded-md border border-surface-300 px-3 py-1.5 text-xs font-semibold hover:bg-surface-100"
                          (click)="auditar(tenant)"
                        >
                          Auditar
                        </button>
                        <button
                          type="button"
                          class="rounded-md border px-3 py-1.5 text-xs font-semibold disabled:cursor-not-allowed disabled:opacity-50"
                          [class.border-red-300]="!esReactivacion(tenant.estadoSuscripcion)"
                          [class.text-red-700]="!esReactivacion(tenant.estadoSuscripcion)"
                          [class.border-green-300]="esReactivacion(tenant.estadoSuscripcion)"
                          [class.text-green-700]="esReactivacion(tenant.estadoSuscripcion)"
                          [disabled]="tenant.estadoSuscripcion === 'SIN_SUSCRIPCION'"
                          (click)="abrirCambioEstado(tenant)"
                        >
                          {{ esReactivacion(tenant.estadoSuscripcion) ? 'Reactivar' : 'Suspender' }}
                        </button>
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>
    </main>

    @if (tenantRechazo(); as tenant) {
      <div class="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
        <section
          role="dialog"
          aria-modal="true"
          aria-labelledby="rechazo-pago-title"
          class="w-full max-w-lg space-y-4 rounded-xl bg-white p-6 shadow-xl dark:bg-surface-800"
        >
          <div>
            <h2 id="rechazo-pago-title" class="text-xl font-bold">
              {{ tenant.solicitudUpgradePendiente ? 'Rechazar solicitud de upgrade' : 'Rechazar comprobante' }}
            </h2>
            <p class="mt-1 text-sm text-surface-500">{{ tenant.razonSocial }}</p>
            <p class="mt-2 text-sm text-surface-500">
              {{
                tenant.solicitudUpgradePendiente
                  ? 'La suscripción actual no se modificará; solo se descarta la solicitud de upgrade.'
                  : 'La suscripción quedará CANCELADA y el pago se marcará como RECHAZADO.'
              }}
            </p>
          </div>
          <label for="motivo-rechazo-pago" class="block text-sm font-medium">
            Motivo del rechazo <span class="text-red-600">*</span>
          </label>
          <textarea
            id="motivo-rechazo-pago"
            rows="4"
            maxlength="500"
            class="w-full rounded-lg border border-surface-300 bg-white p-3 text-sm outline-none focus:border-primary-500 dark:bg-surface-900"
            [value]="motivoRechazo()"
            (input)="actualizarMotivoRechazo($event)"
          ></textarea>
          <div class="flex justify-end gap-2">
            <button
              type="button"
              class="rounded-lg border border-surface-300 px-4 py-2 text-sm"
              [disabled]="saving()"
              (click)="cerrarRechazo()"
            >
              Cancelar
            </button>
            <button
              type="button"
              class="rounded-lg bg-red-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
              [disabled]="saving() || !motivoRechazo().trim()"
              (click)="confirmarRechazo()"
            >
              {{ saving() ? 'Guardando…' : (tenant.solicitudUpgradePendiente ? 'Rechazar upgrade' : 'Rechazar pago') }}
            </button>
          </div>
        </section>
      </div>
    }

    @if (tenantSeleccionado(); as tenant) {
      <div class="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
        <section
          role="dialog"
          aria-modal="true"
          aria-labelledby="estado-tenant-title"
          class="w-full max-w-lg space-y-4 rounded-xl bg-white p-6 shadow-xl dark:bg-surface-800"
        >
          <div>
            <h2 id="estado-tenant-title" class="text-xl font-bold">
              {{ estadoDestino() === 'SUSPENDIDA' ? 'Suspender empresa' : 'Reactivar empresa' }}
            </h2>
            <p class="mt-1 text-sm text-surface-500">{{ tenant.razonSocial }}</p>
          </div>
          <label for="motivo-estado-tenant" class="block text-sm font-medium">
            Motivo <span class="text-red-600">*</span>
          </label>
          <textarea
            id="motivo-estado-tenant"
            rows="4"
            maxlength="500"
            class="w-full rounded-lg border border-surface-300 bg-white p-3 text-sm outline-none focus:border-primary-500 dark:bg-surface-900"
            [value]="motivo()"
            (input)="actualizarMotivo($event)"
          ></textarea>
          <div class="flex justify-end gap-2">
            <button
              type="button"
              class="rounded-lg border border-surface-300 px-4 py-2 text-sm"
              [disabled]="saving()"
              (click)="cerrarCambioEstado()"
            >
              Cancelar
            </button>
            <button
              type="button"
              class="rounded-lg bg-primary-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
              [disabled]="saving() || !motivo().trim()"
              (click)="confirmarCambioEstado()"
            >
              {{ saving() ? 'Guardando…' : 'Confirmar' }}
            </button>
          </div>
        </section>
      </div>
    }
  `,
})
export class TenantsDashboard implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly messages = inject(MessageService);
  private readonly router = inject(Router);
  private readonly auditContext = inject(TenantAuditContextService);
  private readonly destroyRef = inject(DestroyRef);

  readonly tenants = signal<TenantResumenDto[]>([]);
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly error = signal<string | null>(null);
  readonly tenantSeleccionado = signal<TenantResumenDto | null>(null);
  readonly tenantRechazo = signal<TenantResumenDto | null>(null);
  readonly estadoDestino = signal<'ACTIVA' | 'SUSPENDIDA'>('SUSPENDIDA');
  readonly motivo = signal('');
  readonly motivoRechazo = signal('');
  readonly totalEmpresas = computed(() => this.tenants().length);
  readonly empresasGratis = computed(
    () => this.tenants().filter((tenant) => tenant.planActual?.toUpperCase() === 'GRATIS').length,
  );
  readonly empresasComerciales = computed(() => this.totalEmpresas() - this.empresasGratis());
  readonly totalUsuarios = computed(
    () => this.tenants().reduce((total, tenant) => total + tenant.totalUsuarios, 0),
  );

  ngOnInit(): void {
    this.auditContext.clear();
    this.cargar();
  }

  cargar(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api
      .getTenantsSuperAdmin()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (tenants) => {
          this.tenants.set(tenants);
          this.loading.set(false);
        },
        error: (error: { error?: { detail?: string; message?: string } }) => {
          this.error.set(error.error?.detail ?? error.error?.message ?? 'No se pudieron cargar las empresas.');
          this.loading.set(false);
        },
      });
  }

  abrirCambioEstado(tenant: TenantResumenDto): void {
    this.estadoDestino.set(this.esReactivacion(tenant.estadoSuscripcion) ? 'ACTIVA' : 'SUSPENDIDA');
    this.motivo.set('');
    this.tenantSeleccionado.set(tenant);
  }

  esReactivacion(estado: string): boolean {
    return estado === 'SUSPENDIDA' || estado === 'CANCELADA' || estado === 'VENCIDA';
  }

  actualizarMotivo(event: Event): void {
    this.motivo.set((event.target as HTMLTextAreaElement).value);
  }

  cerrarCambioEstado(): void {
    if (!this.saving()) {
      this.tenantSeleccionado.set(null);
    }
  }

  confirmarCambioEstado(): void {
    const tenant = this.tenantSeleccionado();
    const motivo = this.motivo().trim();
    if (!tenant || !motivo) {
      return;
    }

    this.saving.set(true);
    this.api
      .cambiarEstadoTenant(tenant.idEmpresa, this.estadoDestino(), motivo)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.tenantSeleccionado.set(null);
          this.messages.add({
            severity: 'success',
            summary: 'Suscripción actualizada',
            detail: `La empresa ${tenant.razonSocial} ahora está ${this.estadoDestino()}.`,
          });
          this.cargar();
        },
        error: (error: { error?: { detail?: string; message?: string } }) => {
          this.saving.set(false);
          this.messages.add({
            severity: 'error',
            summary: 'No se pudo cambiar el estado',
            detail: error.error?.detail ?? error.error?.message ?? 'Inténtalo de nuevo.',
          });
        },
      });
  }

  aprobarComprobante(tenant: TenantResumenDto): void {
    if (this.saving()) {
      return;
    }
    const solicitud = tenant.solicitudUpgradePendiente;
    const confirmado = window.confirm(
      solicitud
        ? `¿Aprobar el upgrade de ${tenant.razonSocial} al plan ${solicitud.planSolicitadoNombre}? La suscripción renovará su vigencia.`
        : `¿Aprobar el comprobante de pago de ${tenant.razonSocial}? La suscripción quedará ACTIVA.`,
    );
    if (!confirmado) {
      return;
    }

    this.saving.set(true);
    this.api
      .aprobarPago(tenant.idEmpresa)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.messages.add({
            severity: 'success',
            summary: solicitud ? 'Upgrade aprobado' : 'Comprobante aprobado',
            detail: solicitud
              ? `La empresa ${tenant.razonSocial} ahora usa el plan ${solicitud.planSolicitadoNombre}.`
              : `La empresa ${tenant.razonSocial} ahora está ACTIVA.`,
          });
          this.cargar();
        },
        error: (error: { error?: { detail?: string; message?: string } }) => {
          this.saving.set(false);
          this.messages.add({
            severity: 'error',
            summary: solicitud ? 'No se pudo aprobar el upgrade' : 'No se pudo aprobar el comprobante',
            detail: error.error?.detail ?? error.error?.message ?? 'Inténtalo de nuevo.',
          });
        },
      });
  }

  abrirRechazo(tenant: TenantResumenDto): void {
    if (this.saving()) {
      return;
    }
    this.motivoRechazo.set('');
    this.tenantRechazo.set(tenant);
  }

  actualizarMotivoRechazo(event: Event): void {
    this.motivoRechazo.set((event.target as HTMLTextAreaElement).value);
  }

  cerrarRechazo(): void {
    if (!this.saving()) {
      this.tenantRechazo.set(null);
    }
  }

  confirmarRechazo(): void {
    const tenant = this.tenantRechazo();
    const motivo = this.motivoRechazo().trim();
    if (!tenant || !motivo || this.saving()) {
      return;
    }
    const esUpgrade = !!tenant.solicitudUpgradePendiente;

    this.saving.set(true);
    this.api
      .rechazarPago(tenant.idEmpresa, motivo)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.tenantRechazo.set(null);
          this.messages.add({
            severity: 'success',
            summary: esUpgrade ? 'Solicitud de upgrade rechazada' : 'Comprobante rechazado',
            detail: esUpgrade
              ? `La solicitud de ${tenant.razonSocial} se descartó; su plan actual no cambió.`
              : `La empresa ${tenant.razonSocial} quedó CANCELADA.`,
          });
          this.cargar();
        },
        error: (error: { error?: { detail?: string; message?: string } }) => {
          this.saving.set(false);
          this.messages.add({
            severity: 'error',
            summary: esUpgrade ? 'No se pudo rechazar el upgrade' : 'No se pudo rechazar el comprobante',
            detail: error.error?.detail ?? error.error?.message ?? 'Inténtalo de nuevo.',
          });
        },
      });
  }

  auditar(tenant: TenantResumenDto): void {
    this.auditContext.selectTenant(tenant.idEmpresa);
    void this.router.navigateByUrl('/dashboard');
  }

  claseEstado(estado: string): string {
    switch (estado) {
      case 'ACTIVA':
        return 'bg-green-100 text-green-800';
      case 'SUSPENDIDA':
      case 'CANCELADA':
        return 'bg-red-100 text-red-800';
      case 'VENCIDA':
        return 'bg-amber-100 text-amber-800';
      default:
        return 'bg-surface-100 text-surface-700';
    }
  }
}

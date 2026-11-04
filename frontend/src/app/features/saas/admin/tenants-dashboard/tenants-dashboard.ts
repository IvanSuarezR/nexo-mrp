import { DatePipe, DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  computed,
  inject,
  OnInit,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { FocoDeDialogo } from '@shared/utils/foco-dialogo';
import { NuevaEmpresaDialog } from './nueva-empresa-dialog';
import { SaasApiService } from '../../data/saas-api.service';
import {
  ConteoPlataforma,
  FiltroReportePlataforma,
  ReportePlataformaResponse,
  TenantResumenDto,
  estadoSuscripcion,
  nombrePlan,
} from '../../data/saas.models';

@Component({
  selector: 'app-tenants-dashboard',
  standalone: true,
  imports: [DatePipe, DecimalPipe, RouterLink, DialogModule, NuevaEmpresaDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="mx-auto max-w-7xl space-y-4">
      <header class="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <div class="flex items-center gap-2">
            <h1 class="text-lg font-bold tracking-tight text-ink sm:text-xl">Empresas y suscripciones</h1>
            <span class="text-sm font-semibold text-muted">
              {{ totalEmpresas() }}
            </span>
          </div>
          <p class="mt-0.5 text-meta text-muted">Supervisa a tus clientes: su plan, sus pagos, sus miembros y su bitácora.</p>
        </div>
        <div class="flex flex-wrap gap-2">
          <button type="button" (click)="nuevaEmpresa.set(true)"
            class="inline-flex h-8 items-center gap-1.5 rounded-lg bg-brand px-3 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong">
            <i class="pi pi-plus text-meta" aria-hidden="true"></i>Nueva empresa
          </button>
          <button type="button" (click)="exportar('xlsx')" [disabled]="exportando() !== null"
            class="inline-flex h-8 items-center gap-1.5 rounded-lg border border-line bg-card px-3 text-meta font-semibold text-ink hover:bg-subtle disabled:opacity-50">
            <i class="pi pi-file-excel text-meta" aria-hidden="true"></i>{{ exportando() === 'xlsx' ? 'Exportando…' : 'Exportar Excel' }}
          </button>
          <button type="button" (click)="exportar('pdf')" [disabled]="exportando() !== null"
            class="inline-flex h-8 items-center gap-1.5 rounded-lg border border-line bg-card px-3 text-meta font-semibold text-ink hover:bg-subtle disabled:opacity-50">
            <i class="pi pi-file-pdf text-meta" aria-hidden="true"></i>{{ exportando() === 'pdf' ? 'Exportando…' : 'Exportar PDF' }}
          </button>
          <button type="button" (click)="cargar()" [disabled]="loading()"
            class="inline-flex h-8 items-center gap-1.5 rounded-lg border border-line bg-card px-3 text-meta font-semibold text-ink hover:bg-subtle disabled:opacity-50">
            <i class="pi pi-refresh text-meta" [class.pi-spin]="loading()" aria-hidden="true"></i>{{ loading() ? 'Actualizando…' : 'Actualizar' }}
          </button>
        </div>
      </header>

      @if (error()) {
        <div role="alert" class="flex items-center justify-between gap-3 rounded-xl border border-rose-200 bg-rose-50 p-3 text-meta text-rose-800">
          <span>{{ error() }}</span>
          <button type="button" class="font-semibold underline" (click)="cargar()">Reintentar</button>
        </div>
      }

      <!-- Indicadores -->
      <section aria-label="Indicadores de la plataforma" class="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <article class="rounded-xl border border-line bg-card p-4 shadow-xs">
          <p class="text-meta font-semibold text-muted">Empresas registradas</p>
          <p class="mt-1 text-2xl font-bold text-ink">{{ totalEmpresas() }}</p>
          <p class="text-meta text-muted">{{ empresasGratis() }} en Gratis · {{ empresasComerciales() }} de pago · {{ totalUsuarios() }} usuarios</p>
        </article>
        <article class="rounded-xl border border-line bg-card p-4 shadow-xs">
          <p class="text-meta font-semibold text-muted">Suscripciones activas</p>
          <p class="mt-1 text-2xl font-bold text-ink">{{ reporte()?.empresasActivas ?? '—' }}</p>
          <p class="text-meta text-muted">{{ reporte()?.vencenEn30Dias ?? 0 }} vencen en 30 días</p>
        </article>
        <article class="rounded-xl border border-line bg-card p-4 shadow-xs">
          <p class="text-meta font-semibold text-muted">Ingreso mensual estimado</p>
          <p class="mt-1 text-2xl font-bold text-ink">USD {{ (reporte()?.ingresoMensualEstimado ?? 0) | number: '1.2-2' }}</p>
          <p class="text-meta text-muted">{{ reporte()?.nuevasEn30Dias ?? 0 }} empresas nuevas en 30 días</p>
        </article>
        <article class="rounded-xl border p-4 shadow-xs" [class]="pendientes().length ? 'border-amber-300 bg-amber-50' : 'border-line bg-card'">
          <p class="text-meta font-semibold" [class]="pendientes().length ? 'text-amber-800' : 'text-muted'">Pagos por verificar</p>
          <p class="mt-1 text-2xl font-bold" [class]="pendientes().length ? 'text-amber-800' : 'text-ink'">{{ pendientes().length }}</p>
          <p class="text-meta" [class]="pendientes().length ? 'text-amber-800' : 'text-muted'">{{ pendientes().length ? 'Altas o cambios de plan por aprobar' : 'Nada por revisar' }}</p>
        </article>
      </section>

      <!-- Pagos por verificar: lo que requiere acción -->
      @if (pendientes().length) {
        <section class="rounded-xl border border-amber-300 bg-card shadow-xs" aria-labelledby="pendientes-titulo">
          <div class="border-b border-line px-4 py-3">
            <h2 id="pendientes-titulo" class="flex items-center gap-2 text-sm font-bold text-ink">
              <i class="pi pi-clock text-amber-600" aria-hidden="true"></i>Pagos por verificar
            </h2>
            <p class="mt-0.5 text-meta text-muted">
              Comprobantes de QR o transferencia: el banco no avisa a NexoMRP. La tarjeta no pasa por aquí. Para que se aprueben solos, enciéndelo en
              <a routerLink="/saas-admin/ajustes" class="font-semibold text-brand hover:underline">Ajustes</a>.
            </p>
          </div>
          <ul class="divide-y divide-line">
            @for (tenant of pendientes(); track tenant.idEmpresa) {
              <li class="flex flex-col gap-2 px-4 py-3 md:flex-row md:items-center md:gap-4">
                <div class="min-w-0 flex-1">
                  <p class="truncate text-sm font-semibold text-ink">{{ tenant.razonSocial }}</p>
                  <p class="text-meta text-muted">
                    @if (tenant.solicitudUpgradePendiente; as sol) {
                      Cambio a {{ plan(sol.planSolicitadoNombre) }} · USD {{ sol.monto | number: '1.2-2' }} · comprobante {{ sol.referenciaPago || '—' }}
                    } @else {
                      Alta con plan {{ plan(tenant.planActual) }} · pago por QR o transferencia
                    }
                  </p>
                </div>
                <div class="flex flex-wrap gap-2">
                  <button type="button" (click)="aprobarComprobante(tenant)" [disabled]="saving()"
                    class="inline-flex h-8 items-center gap-1.5 rounded-lg bg-emerald-600 px-3 text-meta font-semibold text-white hover:bg-emerald-700 disabled:opacity-50">
                    <i class="pi pi-check text-meta" aria-hidden="true"></i>Aprobar
                  </button>
                  <button type="button" (click)="abrirRechazo(tenant)" [disabled]="saving()"
                    class="inline-flex h-8 items-center rounded-lg border border-rose-300 bg-card px-3 text-meta font-semibold text-danger hover:bg-rose-50 disabled:opacity-50">
                    Rechazar
                  </button>
                  <a [routerLink]="['/saas-admin/empresas', tenant.idEmpresa]"
                    class="inline-flex h-8 items-center rounded-lg border border-line bg-card px-3 text-meta font-semibold text-ink hover:bg-subtle">
                    Ver empresa
                  </a>
                </div>
              </li>
            }
          </ul>
        </section>
      }

      <!-- Filtros y gráficos -->
      <section aria-label="Filtros y distribución" class="space-y-4 rounded-xl border border-line bg-card p-4 shadow-xs">
        <div class="grid grid-cols-1 items-end gap-3 sm:grid-cols-[minmax(0,1fr)_10rem_12rem]">
          <label class="flex flex-col gap-1 text-meta font-semibold text-muted">
            Buscar
            <input type="search" placeholder="Empresa, NIT o ciudad" [value]="filtroTexto()" (input)="buscar($event)"
              class="h-9 rounded-lg border border-line bg-card px-3 text-meta text-ink outline-none focus:border-brand" />
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-muted">
            Plan
            <select [value]="filtroPlan()" (change)="filtrarPlan($event)"
              class="h-9 rounded-lg border border-line bg-card px-2 text-meta text-ink outline-none focus:border-brand">
              <option value="">Todos</option>
              @for (p of planes(); track p) {
                <option [value]="p">{{ plan(p) }}</option>
              }
            </select>
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-muted">
            Estado
            <select [value]="filtroEstado()" (change)="filtrarEstado($event)"
              class="h-9 rounded-lg border border-line bg-card px-2 text-meta text-ink outline-none focus:border-brand">
              <option value="">Todos</option>
              @for (e of estados(); track e) {
                <option [value]="e">{{ estado(e) }}</option>
              }
            </select>
          </label>
        </div>
        @if (reporte(); as r) {
          <div class="grid gap-5 border-t border-line pt-4 lg:grid-cols-2">
            <div>
              <h2 class="mb-2 text-meta font-bold text-ink">Empresas por plan</h2>
              @for (conteo of r.porPlan; track conteo.clave) {
                <div class="mb-2">
                  <div class="flex justify-between text-meta"><span class="text-ink">{{ plan(conteo.clave) }}</span><span class="font-semibold text-ink">{{ conteo.empresas }}</span></div>
                  <div class="mt-1 h-2 rounded-full bg-subtle"><div class="h-2 rounded-full bg-brand" [style.width.%]="porcentaje(conteo, r.porPlan)"></div></div>
                </div>
              } @empty {
                <p class="text-meta text-muted">Sin empresas para este filtro.</p>
              }
            </div>
            <div>
              <h2 class="mb-2 text-meta font-bold text-ink">Suscripciones por estado</h2>
              @for (conteo of r.porEstado; track conteo.clave) {
                <div class="mb-2">
                  <div class="flex justify-between text-meta"><span class="text-ink">{{ estado(conteo.clave) }}</span><span class="font-semibold text-ink">{{ conteo.empresas }}</span></div>
                  <div class="mt-1 h-2 rounded-full bg-subtle"><div class="h-2 rounded-full bg-emerald-500" [style.width.%]="porcentaje(conteo, r.porEstado)"></div></div>
                </div>
              } @empty {
                <p class="text-meta text-muted">Sin empresas para este filtro.</p>
              }
            </div>
          </div>
        }
      </section>

      <!-- Empresas -->
      <section class="overflow-hidden rounded-xl border border-line bg-card shadow-xs" aria-labelledby="empresas-titulo">
        <div class="flex items-center justify-between border-b border-line px-4 py-3">
          <h2 id="empresas-titulo" class="text-sm font-bold text-ink">Empresas</h2>
          <span class="text-meta text-muted">{{ tenantsFiltrados().length }} de {{ tenants().length }}</span>
        </div>
        @if (loading() && tenants().length === 0) {
          <p class="p-10 text-center text-meta text-muted">Cargando empresas…</p>
        } @else if (tenants().length === 0 && !error()) {
          <p class="p-10 text-center text-meta text-muted">Todavía no hay empresas registradas.</p>
        } @else if (tenantsFiltrados().length === 0) {
          <div class="flex flex-col items-center gap-3 p-10 text-center">
            <p class="text-sm font-semibold text-ink">Ninguna empresa coincide con los filtros</p>
            <p class="text-meta text-muted">Prueba con otro nombre, NIT o ciudad, o quita los filtros para ver todas.</p>
            <button type="button" (click)="quitarFiltros()"
              class="h-9 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">
              Quitar filtros
            </button>
          </div>
        } @else {
          <ul class="divide-y divide-line">
            @for (tenant of tenantsFiltrados(); track tenant.idEmpresa) {
              <li class="grid gap-2 px-4 py-3 md:grid-cols-[minmax(0,2fr)_minmax(0,1.4fr)_8rem_9rem_auto] md:items-center md:gap-4">
                <div class="min-w-0">
                  <a [routerLink]="['/saas-admin/empresas', tenant.idEmpresa]" class="block truncate text-sm font-semibold text-ink hover:text-brand">
                    {{ tenant.razonSocial }}
                  </a>
                  <p class="truncate text-meta text-muted">NIT {{ tenant.nit || '—' }}@if (tenant.ciudad) { · {{ tenant.ciudad }} }</p>
                </div>
                <div class="min-w-0">
                  <p class="truncate text-meta font-semibold text-ink">{{ tenant.adminNombre || 'Sin administrador' }}</p>
                  <p class="truncate text-meta text-muted">{{ tenant.adminEmail || '—' }}</p>
                </div>
                <div>
                  <p class="text-meta font-semibold text-ink">{{ plan(tenant.planActual) }}</p>
                  <p class="text-meta text-muted">{{ tenant.totalUsuarios }} usuarios · {{ tenant.totalArticulos }} artículos</p>
                </div>
                <div>
                  <span class="inline-block rounded-full border px-2 py-0.5 text-meta font-semibold" [class]="claseEstado(tenant.estadoSuscripcion)">
                    {{ estado(tenant.estadoSuscripcion) }}
                  </span>
                  <p class="mt-0.5 text-meta text-muted">{{ tenant.fechaVencimiento ? 'Vence ' + (tenant.fechaVencimiento | date: 'dd/MM/yyyy') : 'No vence' }}</p>
                </div>
                <div class="flex flex-wrap gap-2 md:justify-end">
                  <a [routerLink]="['/saas-admin/empresas', tenant.idEmpresa]"
                    class="inline-flex h-8 items-center gap-1.5 rounded-lg bg-brand px-3 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong">
                    Ver empresa
                  </a>
                  <button type="button" (click)="abrirCambioEstado(tenant)" [disabled]="tenant.estadoSuscripcion === 'SIN_SUSCRIPCION'"
                    class="inline-flex h-8 items-center rounded-lg border border-line bg-card px-3 text-meta font-semibold hover:bg-subtle disabled:opacity-40"
                    [class.text-danger]="!esReactivacion(tenant.estadoSuscripcion)"
                    [class.text-ink]="esReactivacion(tenant.estadoSuscripcion)">
                    {{ esReactivacion(tenant.estadoSuscripcion) ? 'Reactivar' : 'Suspender' }}
                  </button>
                </div>
              </li>
            }
          </ul>
        }
      </section>
    </div>

    <app-nueva-empresa-dialog [visible]="nuevaEmpresa()" (cerrado)="nuevaEmpresa.set(false)" />

    <!-- Rechazo de un pago -->
    <!-- Confirmación con nombre: el foco empieza en Cancelar y Rechazar avisa si falta el motivo. -->
    <p-dialog [visible]="!!tenantRechazo()" (visibleChange)="!$event && cerrarRechazo()" (onHide)="foco.devolver()" [modal]="true" [draggable]="false"
      [style]="{ width: '30rem', maxWidth: '95vw' }" [focusOnShow]="false" (onShow)="botonCancelarRechazo()?.nativeElement?.focus()"
      [header]="(tenantRechazo()?.solicitudUpgradePendiente ? 'Rechazar el cambio de plan de ' : 'Rechazar el pago de ') + (tenantRechazo()?.razonSocial ?? '')">
      @if (tenantRechazo(); as tenant) {
        <div class="space-y-3">
          <p class="text-sm text-muted">
            {{ tenant.razonSocial }}:
            {{ tenant.solicitudUpgradePendiente ? 'sigue con su plan actual; solo se descarta la solicitud.' : 'la suscripción quedará cancelada y el pago rechazado.' }}
          </p>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">
            Motivo del rechazo
            <textarea rows="3" maxlength="500" [value]="motivoRechazo()" (input)="actualizarMotivoRechazo($event)"
              (blur)="faltaMotivoRechazo.set(!motivoRechazo().trim())"
              [attr.aria-invalid]="faltaMotivoRechazo() || null" [attr.aria-describedby]="faltaMotivoRechazo() ? 'rechazo-error' : null"
              class="rounded-lg border bg-card p-2.5 text-sm text-ink outline-none focus:border-brand"
              [class]="faltaMotivoRechazo() ? 'border-danger' : 'border-line'"></textarea>
          </label>
          @if (faltaMotivoRechazo()) {
            <p id="rechazo-error" class="text-meta text-danger">Escribe el motivo: la empresa lo verá en su suscripción.</p>
          }
        </div>
      }
      <ng-template #footer>
        <button #cancelarRechazo type="button" (click)="cerrarRechazo()" [disabled]="saving()"
          class="h-9 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">Cancelar</button>
        <button type="button" (click)="confirmarRechazo()" [disabled]="saving()"
          class="h-9 rounded-lg bg-danger px-3.5 text-meta font-semibold text-white hover:opacity-90 disabled:opacity-50">
          {{ saving() ? 'Guardando…' : 'Rechazar' }}
        </button>
      </ng-template>
    </p-dialog>

    <!-- Suspender o reactivar -->
    <p-dialog [visible]="!!tenantSeleccionado()" (visibleChange)="!$event && cerrarCambioEstado()" (onHide)="foco.devolver()" [modal]="true" [draggable]="false"
      [style]="{ width: '30rem', maxWidth: '95vw' }" [focusOnShow]="false" (onShow)="botonCancelarEstado()?.nativeElement?.focus()"
      [header]="(estadoDestino() === 'SUSPENDIDA' ? 'Suspender ' : 'Reactivar ') + (tenantSeleccionado()?.razonSocial ?? '')">
      @if (tenantSeleccionado(); as tenant) {
        <div class="space-y-3">
          <p class="text-sm text-muted">
            {{ tenant.razonSocial }}:
            {{ estadoDestino() === 'SUSPENDIDA' ? 'mientras esté suspendida, sus usuarios no podrán trabajar.' : 'sus usuarios vuelven a trabajar con el plan actual.' }}
          </p>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">
            Motivo
            <textarea rows="3" maxlength="500" [value]="motivo()" (input)="actualizarMotivo($event)"
              (blur)="faltaMotivo.set(!motivo().trim())"
              [attr.aria-invalid]="faltaMotivo() || null" [attr.aria-describedby]="faltaMotivo() ? 'estado-error' : null"
              class="rounded-lg border bg-card p-2.5 text-sm text-ink outline-none focus:border-brand"
              [class]="faltaMotivo() ? 'border-danger' : 'border-line'"></textarea>
          </label>
          @if (faltaMotivo()) {
            <p id="estado-error" class="text-meta text-danger">Escribe el motivo: queda en el historial de la empresa.</p>
          }
        </div>
      }
      <ng-template #footer>
        <button #cancelarEstado type="button" (click)="cerrarCambioEstado()" [disabled]="saving()"
          class="h-9 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">Cancelar</button>
        <button type="button" (click)="confirmarCambioEstado()" [disabled]="saving()"
          class="h-9 rounded-lg px-3.5 text-meta font-semibold text-white disabled:opacity-50"
          [class]="estadoDestino() === 'SUSPENDIDA' ? 'bg-danger hover:opacity-90' : 'bg-brand hover:bg-brand-strong'">
          {{ saving() ? 'Guardando…' : (estadoDestino() === 'SUSPENDIDA' ? 'Suspender' : 'Reactivar') }}
        </button>
      </ng-template>
    </p-dialog>
  `,
})
export class TenantsDashboard implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly messages = inject(MessageService);
  private readonly confirmation = inject(ConfirmationService);
  private readonly destroyRef = inject(DestroyRef);

  readonly tenants = signal<TenantResumenDto[]>([]);
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly error = signal<string | null>(null);
  readonly tenantSeleccionado = signal<TenantResumenDto | null>(null);
  readonly tenantRechazo = signal<TenantResumenDto | null>(null);
  readonly nuevaEmpresa = signal(false);
  readonly estadoDestino = signal<'ACTIVA' | 'SUSPENDIDA'>('SUSPENDIDA');
  readonly motivo = signal('');
  readonly motivoRechazo = signal('');
  readonly faltaMotivo = signal(false);
  protected readonly foco = new FocoDeDialogo();
  /** Cancelar recibe el foco al abrir una confirmación (Enter no confirma por accidente). */
  protected readonly botonCancelarRechazo = viewChild<ElementRef<HTMLButtonElement>>('cancelarRechazo');
  protected readonly botonCancelarEstado = viewChild<ElementRef<HTMLButtonElement>>('cancelarEstado');
  readonly faltaMotivoRechazo = signal(false);
  readonly totalEmpresas = computed(() => this.tenants().length);
  readonly empresasGratis = computed(
    () => this.tenants().filter((tenant) => tenant.planActual?.toUpperCase() === 'GRATIS').length,
  );
  readonly empresasComerciales = computed(() => this.totalEmpresas() - this.empresasGratis());
  readonly totalUsuarios = computed(
    () => this.tenants().reduce((total, tenant) => total + tenant.totalUsuarios, 0),
  );
  /** Altas o cambios de plan pagados por QR o transferencia que esperan la verificación. */
  readonly pendientes = computed(() =>
    this.tenants().filter((t) => t.estadoSuscripcion === 'PENDIENTE_VERIFICACION' || !!t.solicitudUpgradePendiente),
  );
  protected readonly plan = nombrePlan;
  protected readonly estado = estadoSuscripcion;

  readonly filtroTexto = signal('');
  readonly filtroPlan = signal('');
  readonly filtroEstado = signal('');
  readonly reporte = signal<ReportePlataformaResponse | null>(null);
  readonly exportando = signal<'xlsx' | 'pdf' | null>(null);
  readonly planes = computed(() =>
    [...new Set(this.tenants().map((tenant) => tenant.planActual).filter((plan): plan is string => !!plan))].sort(),
  );
  readonly estados = computed(() => [...new Set(this.tenants().map((tenant) => tenant.estadoSuscripcion))].sort());
  /** Mismos criterios que aplica el backend al reporte y a la exportación. */
  readonly tenantsFiltrados = computed(() => {
    const texto = this.filtroTexto().trim().toLowerCase();
    const plan = this.filtroPlan().toUpperCase();
    const estado = this.filtroEstado().toUpperCase();
    return this.tenants().filter(
      (tenant) =>
        (!plan || tenant.planActual?.toUpperCase() === plan) &&
        (!estado || tenant.estadoSuscripcion?.toUpperCase() === estado) &&
        (!texto ||
          [tenant.razonSocial, tenant.nit, tenant.ciudad].some((valor) => valor?.toLowerCase().includes(texto))),
    );
  });
  private busquedaPendiente?: ReturnType<typeof setTimeout>;

  constructor() {
    this.destroyRef.onDestroy(() => clearTimeout(this.busquedaPendiente));
  }

  ngOnInit(): void {
    this.cargar();
  }

  private filtros(): FiltroReportePlataforma {
    return { plan: this.filtroPlan(), estado: this.filtroEstado(), texto: this.filtroTexto().trim() };
  }

  cargarReporte(): void {
    this.api
      .getReportePlataforma(this.filtros())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (reporte) => this.reporte.set(reporte),
        error: () => this.reporte.set(null),
      });
  }

  buscar(event: Event): void {
    this.filtroTexto.set((event.target as HTMLInputElement).value);
    clearTimeout(this.busquedaPendiente);
    this.busquedaPendiente = setTimeout(() => this.cargarReporte(), 300);
  }

  filtrarPlan(event: Event): void {
    this.filtroPlan.set((event.target as HTMLSelectElement).value);
    this.cargarReporte();
  }

  filtrarEstado(event: Event): void {
    this.filtroEstado.set((event.target as HTMLSelectElement).value);
    this.cargarReporte();
  }

  /** Vuelve a mostrar todas las empresas (y el reporte sin filtros). */
  quitarFiltros(): void {
    clearTimeout(this.busquedaPendiente);
    this.filtroTexto.set('');
    this.filtroPlan.set('');
    this.filtroEstado.set('');
    this.cargarReporte();
  }

  porcentaje(conteo: ConteoPlataforma, todos: ConteoPlataforma[]): number {
    const maximo = Math.max(...todos.map((c) => c.empresas), 1);
    return Math.round((conteo.empresas * 100) / maximo);
  }

  exportar(formato: 'xlsx' | 'pdf'): void {
    this.exportando.set(formato);
    this.api
      .exportarReportePlataforma(formato, this.filtros())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (archivo) => {
          const url = URL.createObjectURL(archivo);
          const enlace = document.createElement('a');
          enlace.href = url;
          enlace.download = `reporte-plataforma.${formato}`;
          enlace.click();
          URL.revokeObjectURL(url);
          this.exportando.set(null);
        },
        error: () => {
          this.exportando.set(null);
          this.messages.add({
            severity: 'error',
            summary: 'No se pudo exportar el reporte',
            detail: 'Inténtalo de nuevo en unos segundos.',
          });
        },
      });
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
          this.cargarReporte();
        },
        error: (error: { error?: { detail?: string; message?: string } }) => {
          this.error.set(error.error?.detail ?? error.error?.message ?? 'No se pudieron cargar las empresas.');
          this.loading.set(false);
        },
      });
  }

  abrirCambioEstado(tenant: TenantResumenDto): void {
    this.estadoDestino.set(this.esReactivacion(tenant.estadoSuscripcion) ? 'ACTIVA' : 'SUSPENDIDA');
    this.foco.recordar();
    this.motivo.set('');
    this.faltaMotivo.set(false);
    this.tenantSeleccionado.set(tenant);
  }

  esReactivacion(estado: string): boolean {
    return estado === 'SUSPENDIDA' || estado === 'CANCELADA' || estado === 'VENCIDA';
  }

  actualizarMotivo(event: Event): void {
    this.motivo.set((event.target as HTMLTextAreaElement).value);
    this.faltaMotivo.set(false);
  }

  cerrarCambioEstado(): void {
    if (!this.saving()) {
      this.tenantSeleccionado.set(null);
    }
  }

  confirmarCambioEstado(): void {
    const tenant = this.tenantSeleccionado();
    const motivo = this.motivo().trim();
    if (!tenant) {
      return;
    }
    if (!motivo) {
      this.faltaMotivo.set(true);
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
            detail: `La empresa ${tenant.razonSocial} quedó ${estadoSuscripcion(this.estadoDestino()).toLowerCase()}.`,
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
    this.confirmation.confirm({
      header: solicitud ? 'Aprobar cambio de plan' : 'Aprobar pago',
      message: solicitud
        ? `¿Aprobar el cambio de ${tenant.razonSocial} al plan ${solicitud.planSolicitadoNombre}? La suscripción renovará su vigencia.`
        : `¿Aprobar el comprobante de pago de ${tenant.razonSocial}? La suscripción quedará activa.`,
      icon: 'pi pi-check-circle',
      acceptLabel: 'Aprobar',
      rejectLabel: 'Cancelar',
      rejectButtonProps: { severity: 'secondary', outlined: true },
      accept: () => this.ejecutarAprobacion(tenant),
    });
  }

  private ejecutarAprobacion(tenant: TenantResumenDto): void {
    const solicitud = tenant.solicitudUpgradePendiente;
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
              : `La empresa ${tenant.razonSocial} quedó activa.`,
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
    this.foco.recordar();
    this.motivoRechazo.set('');
    this.faltaMotivoRechazo.set(false);
    this.tenantRechazo.set(tenant);
  }

  actualizarMotivoRechazo(event: Event): void {
    this.motivoRechazo.set((event.target as HTMLTextAreaElement).value);
    this.faltaMotivoRechazo.set(false);
  }

  cerrarRechazo(): void {
    if (!this.saving()) {
      this.tenantRechazo.set(null);
    }
  }

  confirmarRechazo(): void {
    const tenant = this.tenantRechazo();
    const motivo = this.motivoRechazo().trim();
    if (!tenant || this.saving()) {
      return;
    }
    if (!motivo) {
      this.faltaMotivoRechazo.set(true);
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
              : `La empresa ${tenant.razonSocial} quedó cancelada.`,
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

  claseEstado(estado: string): string {
    switch (estado) {
      case 'ACTIVA':
        return 'border-emerald-200 bg-emerald-50 text-emerald-700';
      case 'PENDIENTE_VERIFICACION':
        return 'border-amber-200 bg-amber-50 text-amber-800';
      case 'SUSPENDIDA':
      case 'CANCELADA':
      case 'VENCIDA':
        return 'border-rose-200 bg-rose-50 text-rose-700';
      default:
        return 'border-line bg-subtle text-ink';
    }
  }
}

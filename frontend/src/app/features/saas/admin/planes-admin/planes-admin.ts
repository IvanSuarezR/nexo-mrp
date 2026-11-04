import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { ToggleSwitchModule } from 'primeng/toggleswitch';
import { FocoDeDialogo } from '@shared/utils/foco-dialogo';
import { SaasApiService } from '../../data/saas-api.service';
import { GuardarPlanRequest, ModuloPlan, PlanAdmin, nombrePlan } from '../../data/saas.models';

interface FormularioPlan {
  id: number | null;
  nombre: string;
  descripcion: string;
  maxUsuarios: number | null;
  maxAlmacenes: number | null;
  maxArticulos: number | null;
  precioMensual: number | null;
  precioAnual: number | null;
  backupsAutomaticos: boolean;
  activo: boolean;
  modulos: Set<string>;
}

const CLASE_CAMPO = 'h-9 w-full rounded-lg border border-line bg-card px-3 text-sm text-ink outline-none focus:border-brand';

/**
 * Planes de la plataforma: precios, límites y módulos. El Super Admin los cambia sin desplegar y vale de
 * inmediato para las empresas que tienen ese plan.
 */
@Component({
  selector: 'app-planes-admin',
  standalone: true,
  imports: [DecimalPipe, FormsModule, DialogModule, ToggleSwitchModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="mx-auto max-w-7xl space-y-4">
      <header class="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 class="text-lg font-bold tracking-tight text-ink sm:text-xl">Planes</h1>
          <p class="mt-0.5 text-meta text-muted">
            Precios, límites y módulos de cada plan. Un cambio vale de inmediato para las empresas que lo tienen; los menús se actualizan al volver a entrar.
          </p>
        </div>
        <button type="button" (click)="abrir(null)"
          class="inline-flex h-9 shrink-0 items-center gap-1.5 self-start rounded-lg bg-brand px-3.5 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong">
          <i class="pi pi-plus text-meta" aria-hidden="true"></i>Nuevo plan
        </button>
      </header>

      @if (error(); as mensaje) {
        <div role="alert" class="flex items-center justify-between gap-3 rounded-xl border border-rose-200 bg-rose-50 p-3 text-meta text-rose-800">
          <span>{{ mensaje }}</span>
          <button type="button" class="font-semibold underline" (click)="cargar()">Reintentar</button>
        </div>
      }

      <div class="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
        @for (plan of planes(); track plan.id) {
          <article class="flex flex-col gap-3 rounded-xl border border-line bg-card p-4 shadow-xs" [attr.aria-label]="'Plan ' + nombre(plan.nombre)">
            <div class="flex items-start justify-between gap-2">
              <div class="min-w-0">
                <h2 class="truncate text-sm font-bold text-ink">{{ nombre(plan.nombre) }}</h2>
                <p class="text-meta text-muted">{{ plan.empresas }} {{ plan.empresas === 1 ? 'empresa' : 'empresas' }}</p>
              </div>
              @if (!plan.activo) {
                <span class="shrink-0 rounded-full border border-line bg-subtle px-2 py-0.5 text-meta font-semibold text-muted">Retirado</span>
              }
            </div>
            <p class="text-xl font-bold text-ink">
              @if (plan.precioMensual > 0) {
                USD {{ plan.precioMensual | number: '1.0-2' }}<span class="text-meta font-normal text-muted"> / mes</span>
              } @else {
                USD 0<span class="text-meta font-normal text-muted"> / no vence</span>
              }
            </p>
            <p class="text-meta text-muted">{{ plan.descripcion }}</p>
            <dl class="grid grid-cols-3 gap-2 border-y border-line py-2 text-meta">
              <div><dt class="text-muted">Usuarios</dt><dd class="font-semibold text-ink">{{ limite(plan.maxUsuarios) }}</dd></div>
              <div><dt class="text-muted">Almacenes</dt><dd class="font-semibold text-ink">{{ limite(plan.maxAlmacenes) }}</dd></div>
              <div><dt class="text-muted">Artículos</dt><dd class="font-semibold text-ink">{{ limite(plan.maxArticulos) }}</dd></div>
            </dl>
            <ul class="flex-1 space-y-1">
              @for (m of modulosDe(plan); track m.codigo) {
                <li class="flex items-start gap-1.5 text-meta text-ink">
                  <i class="pi pi-check mt-0.5 text-meta text-muted" aria-hidden="true"></i>{{ m.nombre }}
                </li>
              }
              @if (plan.backupsAutomaticos) {
                <li class="flex items-start gap-1.5 text-meta text-ink">
                  <i class="pi pi-check mt-0.5 text-meta text-muted" aria-hidden="true"></i>Respaldos automáticos
                </li>
              }
            </ul>
            <button type="button" (click)="abrir(plan)"
              class="inline-flex h-8 items-center justify-center gap-1.5 rounded-lg border border-line bg-card px-3 text-meta font-semibold text-ink hover:bg-subtle">
              <i class="pi pi-pencil text-meta" aria-hidden="true"></i>Editar {{ nombre(plan.nombre) }}
            </button>
          </article>
        } @empty {
          <p class="col-span-full rounded-xl border border-line bg-card p-10 text-center text-meta text-muted">
            {{ cargando() ? 'Cargando planes…' : 'No hay planes.' }}
          </p>
        }
      </div>
    </div>

    <p-dialog [visible]="!!formulario()" (visibleChange)="!$event && cerrar()" (onHide)="foco.devolver()" [modal]="true" [draggable]="false"
      [style]="{ width: '46rem', maxWidth: '95vw' }" [header]="formulario()?.id ? 'Editar ' + nombre(formulario()!.nombre) : 'Nuevo plan'">
      @if (formulario(); as f) {
        <div class="space-y-4">
          <div class="grid gap-3 sm:grid-cols-2">
            @if (!f.id) {
              <label class="flex flex-col gap-1 text-meta font-semibold text-ink">
                Nombre
                <input type="text" maxlength="50" [(ngModel)]="f.nombre" [class]="claseCampo" (blur)="tocado.set(true)"
                  [attr.aria-invalid]="(tocado() && !f.nombre.trim()) || null" />
                @if (tocado() && !f.nombre.trim()) {
                  <span class="font-normal text-danger">Escribe el nombre del plan.</span>
                }
              </label>
            }
            <label class="flex flex-col gap-1 text-meta font-semibold text-ink" [class.sm:col-span-2]="f.id">
              Descripción
              <input type="text" maxlength="300" [(ngModel)]="f.descripcion" [class]="claseCampo" />
            </label>
            <label class="flex flex-col gap-1 text-meta font-semibold text-ink">
              Precio mensual (USD)
              <input type="number" min="0" step="0.01" [(ngModel)]="f.precioMensual" [class]="claseCampo" />
            </label>
            <label class="flex flex-col gap-1 text-meta font-semibold text-ink">
              Precio anual (USD)
              <input type="number" min="0" step="0.01" [(ngModel)]="f.precioAnual" [class]="claseCampo" />
              <span class="font-normal text-muted">En 0 se cobran doce meses.</span>
            </label>
          </div>

          <fieldset>
            <legend class="text-meta font-semibold text-ink">Límites <span class="font-normal text-muted">(vacío: ilimitado)</span></legend>
            <div class="mt-1 grid grid-cols-3 gap-3">
              <label class="flex flex-col gap-1 text-meta text-muted">Usuarios
                <input type="number" min="1" [(ngModel)]="f.maxUsuarios" [class]="claseCampo" />
              </label>
              <label class="flex flex-col gap-1 text-meta text-muted">Almacenes
                <input type="number" min="1" [(ngModel)]="f.maxAlmacenes" [class]="claseCampo" />
              </label>
              <label class="flex flex-col gap-1 text-meta text-muted">Artículos
                <input type="number" min="1" [(ngModel)]="f.maxArticulos" [class]="claseCampo" />
              </label>
            </div>
          </fieldset>

          <fieldset>
            <legend class="text-meta font-semibold text-ink">Módulos</legend>
            <div class="mt-1 grid gap-2 sm:grid-cols-2">
              @for (m of modulos(); track m.codigo) {
                <label class="flex cursor-pointer items-start gap-2 rounded-lg border p-2.5"
                  [class]="f.modulos.has(m.codigo) ? 'border-brand bg-brand-soft' : 'border-line hover:bg-subtle'">
                  <input type="checkbox" class="mt-0.5 h-4 w-4 shrink-0" [checked]="f.modulos.has(m.codigo)" (change)="alternarModulo(m.codigo)" />
                  <span class="min-w-0">
                    <span class="block text-meta font-semibold text-ink">{{ m.nombre }}</span>
                    <span class="block text-meta text-muted">{{ m.descripcion }}</span>
                  </span>
                </label>
              }
            </div>
          </fieldset>

          <div class="flex flex-col gap-3 sm:flex-row sm:gap-6">
            <label class="inline-flex items-center gap-2 text-meta font-semibold text-ink">
              <p-toggleswitch [(ngModel)]="f.backupsAutomaticos" ariaLabel="Respaldos automáticos" />Respaldos automáticos
            </label>
            <label class="inline-flex items-center gap-2 text-meta font-semibold text-ink">
              <p-toggleswitch [(ngModel)]="f.activo" ariaLabel="Visible en el catálogo" />Visible en el catálogo
            </label>
          </div>
          @if (f.id && !f.activo) {
            <p class="rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-meta text-amber-800">
              Retirado: las empresas que ya lo tienen lo conservan, pero nadie nuevo puede elegirlo.
            </p>
          }
        </div>
      }
      <ng-template #footer>
        <button type="button" (click)="cerrar()" [disabled]="guardando()"
          class="h-9 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">Cancelar</button>
        <button type="button" (click)="guardar()" [disabled]="guardando()"
          class="h-9 rounded-lg bg-brand px-3.5 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong disabled:opacity-50">
          {{ guardando() ? 'Guardando…' : 'Guardar plan' }}
        </button>
      </ng-template>
    </p-dialog>
  `,
})
export class PlanesAdmin implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly mensajes = inject(MessageService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly claseCampo = CLASE_CAMPO;
  protected readonly foco = new FocoDeDialogo();
  protected readonly planes = signal<PlanAdmin[]>([]);
  protected readonly modulos = signal<ModuloPlan[]>([]);
  protected readonly cargando = signal(false);
  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly tocado = signal(false);
  protected readonly formulario = signal<FormularioPlan | null>(null);
  protected readonly nombre = nombrePlan;
  private readonly nombresModulo = computed(() => new Map(this.modulos().map((m) => [m.codigo, m])));

  ngOnInit(): void {
    this.cargar();
    this.api.getModulosPlan().pipe(takeUntilDestroyed(this.destroyRef)).subscribe((m) => this.modulos.set(m));
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set(null);
    this.api
      .getPlanesAdmin()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (planes) => {
          this.planes.set(planes);
          this.cargando.set(false);
        },
        error: () => {
          this.error.set('No se pudieron cargar los planes.');
          this.cargando.set(false);
        },
      });
  }

  protected limite(valor: number | null): string {
    return valor == null ? 'Sin límite' : valor.toLocaleString('es-BO');
  }

  protected modulosDe(plan: PlanAdmin): ModuloPlan[] {
    return this.modulos().filter((m) => plan.modulos.includes(m.codigo) && this.nombresModulo().has(m.codigo));
  }

  protected abrir(plan: PlanAdmin | null): void {
    this.foco.recordar();
    this.tocado.set(false);
    this.formulario.set({
      id: plan?.id ?? null,
      nombre: plan?.nombre ?? '',
      descripcion: plan?.descripcion ?? '',
      maxUsuarios: plan?.maxUsuarios ?? null,
      maxAlmacenes: plan?.maxAlmacenes ?? null,
      maxArticulos: plan?.maxArticulos ?? null,
      precioMensual: plan?.precioMensual ?? 0,
      precioAnual: plan?.precioAnual ?? 0,
      backupsAutomaticos: plan?.backupsAutomaticos ?? false,
      activo: plan?.activo ?? true,
      modulos: new Set(plan?.modulos ?? ['CATALOGO']),
    });
  }

  protected cerrar(): void {
    if (!this.guardando()) this.formulario.set(null);
  }

  protected alternarModulo(codigo: string): void {
    const f = this.formulario();
    if (!f) return;
    const modulos = new Set(f.modulos);
    if (!modulos.delete(codigo)) modulos.add(codigo);
    this.formulario.set({ ...f, modulos });
  }

  protected guardar(): void {
    const f = this.formulario();
    if (!f) return;
    this.tocado.set(true);
    if (!f.id && !f.nombre.trim()) return;
    const solicitud: GuardarPlanRequest = {
      nombre: f.id ? null : f.nombre.trim(),
      descripcion: f.descripcion,
      maxUsuarios: f.maxUsuarios || null,
      maxAlmacenes: f.maxAlmacenes || null,
      maxArticulos: f.maxArticulos || null,
      precioMensual: f.precioMensual ?? 0,
      precioAnual: f.precioAnual ?? 0,
      backupsAutomaticos: f.backupsAutomaticos,
      activo: f.activo,
      modulos: [...f.modulos],
    };
    this.guardando.set(true);
    (f.id ? this.api.actualizarPlanAdmin(f.id, solicitud) : this.api.crearPlan(solicitud))
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (plan) => {
          this.guardando.set(false);
          this.formulario.set(null);
          this.mensajes.add({ severity: 'success', summary: 'Plan guardado', detail: nombrePlan(plan.nombre) });
          this.cargar();
        },
        error: (err: HttpErrorResponse) => {
          this.guardando.set(false);
          this.mensajes.add({ severity: 'error', summary: 'No se pudo guardar el plan', detail: err.error?.message ?? 'Inténtalo de nuevo.' });
        },
      });
  }
}

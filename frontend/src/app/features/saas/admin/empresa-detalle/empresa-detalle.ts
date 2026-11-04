import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  OnInit,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { Observable } from 'rxjs';
import { DialogModule } from 'primeng/dialog';
import { SelectModule } from 'primeng/select';
import { rolLabel } from '@core/permissions/role.model';
import { FocoDeDialogo } from '@shared/utils/foco-dialogo';
import { SaasApiService } from '../../data/saas-api.service';
import {
  EnlaceRecuperacionDto,
  EditarEmpresaRequest,
  MiembroEmpresaDto,
  NOMBRE_MODULO,
  RUBROS_EMPRESA,
  PeriodicidadSaas,
  PlanAdmin,
  TenantDetalleDto,
  UsoRecursoDto,
  estadoSuscripcion,
  nombrePlan,
} from '../../data/saas.models';
import { BitacoraVisor } from '../bitacoras/bitacora-visor';
import { MiembroDialog } from './miembro-dialog';

type Pestana = 'resumen' | 'miembros' | 'suscripcion' | 'bitacora';

/** Acción que pide un motivo antes de confirmarse. */
interface AccionConMotivo {
  tipo: 'suspender' | 'reactivar' | 'rechazar' | 'desactivar-cuenta' | 'activar-cuenta';
  titulo: string;
  explicacion: string;
  boton: string;
  miembro?: MiembroEmpresaDto;
}

/**
 * Ficha de una empresa en la consola del Super Admin: datos y consumo, miembros (para administrar a
 * sus Admin), suscripción con su historial y su bitácora.
 */
@Component({
  selector: 'app-empresa-detalle',
  standalone: true,
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, DialogModule, SelectModule, BitacoraVisor, MiembroDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="mx-auto max-w-6xl space-y-4">
      <a routerLink="/saas-admin/tenants" class="inline-flex items-center gap-1.5 text-meta font-semibold text-brand hover:underline">
        <i class="pi pi-arrow-left text-meta" aria-hidden="true"></i>Empresas
      </a>

      @if (error(); as mensaje) {
        <div role="alert" class="flex items-center justify-between gap-3 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800">
          <span>{{ mensaje }}</span>
          <button type="button" (click)="cargar()" class="font-semibold underline">Reintentar</button>
        </div>
      }

      @if (detalle(); as d) {
        <!-- Encabezado -->
        <header class="flex flex-col gap-3 rounded-xl border border-line bg-card p-4 shadow-xs sm:flex-row sm:items-center sm:justify-between sm:p-5">
          <div class="flex min-w-0 items-start gap-3">
            <span class="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-brand-soft text-lg font-bold text-brand">
              {{ d.resumen.razonSocial.charAt(0) }}
            </span>
            <div class="min-w-0">
              <h1 class="truncate text-lg font-bold tracking-tight text-ink sm:text-xl">{{ d.resumen.razonSocial }}</h1>
              <p class="text-meta text-muted">
                Plan {{ plan(d.resumen.planActual) }} · NIT {{ d.resumen.nit || '—' }}@if (d.resumen.ciudad) { · {{ d.resumen.ciudad }} }
                · Registrada el {{ d.resumen.fechaRegistro ? (d.resumen.fechaRegistro | date: 'dd/MM/yyyy') : '—' }}
              </p>
              <div class="mt-2 flex flex-wrap gap-1.5">
                <span class="rounded-full border px-2.5 py-0.5 text-meta font-semibold" [class]="claseEstado(d.resumen.estadoSuscripcion)">
                  {{ estado(d.resumen.estadoSuscripcion) }}
                </span>
              </div>
            </div>
          </div>
          <div class="flex flex-wrap gap-2">
            <button type="button" (click)="abrirEdicion()"
              class="inline-flex h-9 items-center gap-1.5 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">
              <i class="pi pi-pencil text-meta" aria-hidden="true"></i>Editar datos
            </button>
            @if (d.resumen.estadoSuscripcion === 'PENDIENTE_VERIFICACION' || d.resumen.solicitudUpgradePendiente) {
              <button type="button" (click)="aprobar()" [disabled]="guardando()"
                class="inline-flex h-9 items-center gap-1.5 rounded-lg bg-emerald-600 px-3.5 text-meta font-semibold text-white hover:bg-emerald-700 disabled:opacity-50">
                <i class="pi pi-check text-meta" aria-hidden="true"></i>Aprobar pago
              </button>
              <button type="button" (click)="pedirMotivo({ tipo: 'rechazar', titulo: 'Rechazar el pago', explicacion: d.resumen.solicitudUpgradePendiente ? 'La empresa sigue con su plan actual; solo se descarta la solicitud.' : 'La suscripción quedará cancelada y el pago rechazado.', boton: 'Rechazar pago' })"
                [disabled]="guardando()"
                class="inline-flex h-9 items-center gap-1.5 rounded-lg border border-rose-300 bg-card px-3.5 text-meta font-semibold text-danger hover:bg-rose-50 disabled:opacity-50">
                Rechazar
              </button>
            }
            @if (esReactivable(d.resumen.estadoSuscripcion)) {
              <button type="button" (click)="pedirMotivo({ tipo: 'reactivar', titulo: 'Reactivar la empresa', explicacion: 'Sus usuarios vuelven a trabajar con el plan actual.', boton: 'Reactivar' })"
                class="inline-flex h-9 items-center gap-1.5 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">
                <i class="pi pi-play text-meta" aria-hidden="true"></i>Reactivar
              </button>
            } @else if (d.resumen.estadoSuscripcion !== 'SIN_SUSCRIPCION' && d.resumen.estadoSuscripcion !== 'PENDIENTE_VERIFICACION') {
              <button type="button" (click)="pedirMotivo({ tipo: 'suspender', titulo: 'Suspender la empresa', explicacion: 'Mientras esté suspendida, sus usuarios no podrán trabajar.', boton: 'Suspender' })"
                class="inline-flex h-9 items-center gap-1.5 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-danger hover:bg-rose-50">
                <i class="pi pi-pause text-meta" aria-hidden="true"></i>Suspender
              </button>
            }
          </div>
        </header>

        <!-- Pestañas -->
        <div class="overflow-x-auto [scrollbar-width:none]">
          <div class="inline-flex min-w-max rounded-lg border border-line bg-subtle p-1" role="tablist" aria-label="Secciones de la empresa">
            @for (p of pestanas; track p.id) {
              <button type="button" role="tab" [attr.aria-selected]="pestana() === p.id" (click)="pestana.set(p.id)"
                class="inline-flex items-center gap-1.5 rounded-md px-3 py-1.5 text-meta font-semibold"
                [class]="pestana() === p.id ? 'bg-card text-ink shadow-xs' : 'text-muted hover:text-ink'">
                <i class="pi {{ p.icono }} text-meta" aria-hidden="true"></i>{{ p.titulo }}
                @if (p.id === 'miembros' && miembros().length) {
                  <span class="rounded-full bg-card px-1.5 text-meta text-muted">{{ miembros().length }}</span>
                }
              </button>
            }
          </div>
        </div>

        @switch (pestana()) {
          @case ('resumen') {
            <div class="grid gap-4 lg:grid-cols-3">
              <section class="space-y-3 rounded-xl border border-line bg-card p-4 shadow-xs lg:col-span-2" aria-labelledby="uso-titulo">
                <h2 id="uso-titulo" class="text-sm font-bold text-ink">Consumo frente al plan</h2>
                @for (u of d.uso; track u.recurso) {
                  <div>
                    <div class="flex justify-between text-meta">
                      <span class="font-semibold text-ink">{{ nombreRecurso(u) }}</span>
                      <span class="text-muted">{{ u.usados | number }} de {{ u.limite === null ? 'ilimitados' : (u.limite | number) }}</span>
                    </div>
                    <div class="mt-1 h-2 rounded-full bg-subtle">
                      <div class="h-2 rounded-full" [class]="porcentaje(u) >= 90 ? 'bg-danger' : 'bg-brand'" [style.width.%]="porcentaje(u)"></div>
                    </div>
                  </div>
                }
                <h3 class="pt-2 text-meta font-bold text-ink">Módulos del plan</h3>
                <ul class="grid gap-x-4 gap-y-1 sm:grid-cols-2 xl:grid-cols-3">
                  @for (m of d.modulos; track m) {
                    <li class="flex items-center gap-2 text-sm text-ink">
                      <i class="pi pi-check text-meta text-muted" aria-hidden="true"></i>{{ nombreModulo(m) }}
                    </li>
                  } @empty {
                    <li class="text-sm text-muted">Sin módulos</li>
                  }
                </ul>
              </section>
              <section class="space-y-3 rounded-xl border border-line bg-card p-4 shadow-xs" aria-labelledby="contacto-titulo">
                <h2 id="contacto-titulo" class="text-sm font-bold text-ink">Contacto</h2>
                <dl class="space-y-2 text-meta">
                  <div><dt class="text-muted">Administrador</dt><dd class="font-semibold text-ink">{{ d.resumen.adminNombre || 'Sin administrador' }}</dd><dd class="text-muted">{{ d.resumen.adminEmail || '—' }}</dd></div>
                  <div><dt class="text-muted">Correo de la empresa</dt><dd class="break-all font-semibold text-ink">{{ d.resumen.correoContacto || '—' }}</dd></div>
                  <div><dt class="text-muted">Teléfono</dt><dd class="font-semibold text-ink">{{ d.resumen.telefono || '—' }}</dd></div>
                  <div><dt class="text-muted">Rubro</dt><dd class="font-semibold text-ink">{{ rubro(d.rubro) }}</dd></div>
                  <div><dt class="text-muted">Código</dt><dd class="font-mono text-ink">{{ d.codigoEmpresa || '—' }}</dd></div>
                </dl>
              </section>
            </div>
          }

          @case ('miembros') {
            <section class="overflow-hidden rounded-xl border border-line bg-card shadow-xs" aria-label="Miembros de la empresa">
              <div class="flex flex-col gap-2 border-b border-line px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
                <p class="text-meta text-muted">
                  Cuentas de la empresa con sus roles. Puedes crearlas y corregirlas, cortar el acceso de una cuenta o generar un enlace para
                  que recupere su contraseña.
                </p>
                <button type="button" (click)="abrirMiembro(null)"
                  class="inline-flex h-8 shrink-0 items-center gap-1.5 self-start rounded-lg bg-brand px-3 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong">
                  <i class="pi pi-plus text-meta" aria-hidden="true"></i>Nuevo miembro
                </button>
              </div>
              <ul class="divide-y divide-line">
                @for (m of miembros(); track m.id) {
                  <li class="flex flex-col gap-2 px-4 py-3 md:flex-row md:items-center md:gap-4">
                    <div class="min-w-0 flex-1">
                      <p class="truncate text-sm font-semibold text-ink">{{ m.nombre }} {{ m.apellido }}</p>
                      <p class="truncate text-meta text-muted">{{ m.email }}</p>
                    </div>
                    <p class="text-meta text-muted md:w-64">
                      <span class="font-semibold text-ink">{{ m.nivel === 'ADMIN' ? 'Admin' : 'Usuario' }}</span>
                      @for (r of m.roles; track r; let primero = $first) {
                        {{ primero ? ' · ' : ', ' }}{{ rol(r) }}
                      }
                    </p>
                    <span class="w-fit rounded-full border px-2 py-0.5 text-meta font-semibold"
                      [class]="m.activo ? 'border-emerald-200 bg-emerald-50 text-emerald-700' : 'border-slate-200 bg-slate-100 text-slate-600'">
                      {{ m.activo ? 'Activa' : 'Desactivada' }}
                    </span>
                    <div class="flex flex-wrap gap-2">
                      <button type="button" (click)="abrirMiembro(m)" [attr.aria-label]="'Editar a ' + m.nombre + ' ' + m.apellido"
                        class="inline-flex h-8 items-center gap-1.5 rounded-lg border border-line bg-card px-2.5 text-meta font-semibold text-ink hover:bg-subtle">
                        <i class="pi pi-pencil text-meta" aria-hidden="true"></i>Editar
                      </button>
                      <!-- El enlace solo sirve a cuentas activas: a una desactivada primero se la activa. -->
                      @if (m.activo) {
                        <button type="button" (click)="generarEnlace(m)" [disabled]="guardando()"
                          class="inline-flex h-8 items-center gap-1.5 rounded-lg border border-line bg-card px-2.5 text-meta font-semibold text-ink hover:bg-subtle disabled:opacity-40">
                          <i class="pi pi-link text-meta" aria-hidden="true"></i>Enlace de recuperación
                        </button>
                        <button type="button" (click)="pedirMotivo({ tipo: 'desactivar-cuenta', titulo: 'Desactivar la cuenta de ' + m.nombre, explicacion: 'La persona deja de poder usar NexoMRP de inmediato, también en el celular.', boton: 'Desactivar cuenta', miembro: m })"
                          class="inline-flex h-8 items-center gap-1.5 rounded-lg border border-line bg-card px-2.5 text-meta font-semibold text-danger hover:bg-rose-50">
                          Desactivar cuenta
                        </button>
                      } @else {
                        <button type="button" (click)="pedirMotivo({ tipo: 'activar-cuenta', titulo: 'Activar la cuenta de ' + m.nombre, explicacion: 'La persona vuelve a entrar con su contraseña.', boton: 'Activar cuenta', miembro: m })"
                          class="inline-flex h-8 items-center gap-1.5 rounded-lg border border-line bg-card px-2.5 text-meta font-semibold text-ink hover:bg-subtle">
                          Activar cuenta
                        </button>
                      }
                    </div>
                  </li>
                } @empty {
                  <li class="py-10 text-center text-meta text-muted">{{ cargandoMiembros() ? 'Cargando miembros…' : 'Esta empresa no tiene cuentas.' }}</li>
                }
              </ul>
            </section>
          }

          @case ('suscripcion') {
            <div class="grid gap-4 lg:grid-cols-3">
              <section class="space-y-3 rounded-xl border border-line bg-card p-4 shadow-xs lg:col-span-2" aria-labelledby="sus-titulo">
                <div class="flex flex-wrap items-center justify-between gap-2">
                  <h2 id="sus-titulo" class="text-sm font-bold text-ink">Suscripción actual</h2>
                  <button type="button" (click)="abrirAjuste()" [disabled]="!d.suscripcion"
                    class="inline-flex h-8 items-center gap-1.5 rounded-lg bg-brand px-3 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong disabled:opacity-40">
                    <i class="pi pi-sliders-h text-meta" aria-hidden="true"></i>Ajustar suscripción
                  </button>
                </div>
                @if (d.suscripcion; as s) {
                  <dl class="grid grid-cols-2 gap-3 text-meta sm:grid-cols-3">
                    <div><dt class="text-muted">Plan</dt><dd class="font-semibold text-ink">{{ plan(s.plan) }}</dd></div>
                    <div><dt class="text-muted">Periodicidad</dt><dd class="font-semibold text-ink">{{ s.periodicidad === 'ANUAL' ? 'Anual' : 'Mensual' }}</dd></div>
                    <div><dt class="text-muted">Estado</dt><dd class="font-semibold text-ink">{{ estado(s.estado) }}</dd></div>
                    <div><dt class="text-muted">Desde</dt><dd class="font-semibold text-ink">{{ s.fechaInicio ? (s.fechaInicio | date: 'dd/MM/yyyy') : '—' }}</dd></div>
                    <div><dt class="text-muted">Vence</dt><dd class="font-semibold text-ink">{{ s.fechaFin ? (s.fechaFin | date: 'dd/MM/yyyy') : 'No vence' }}</dd></div>
                    <div><dt class="text-muted">Pago</dt><dd class="font-semibold text-ink">{{ s.metodoPago || '—' }} · {{ s.estadoPago || '—' }}</dd></div>
                    <div class="col-span-2 sm:col-span-3"><dt class="text-muted">Último comprobante</dt><dd class="break-all font-mono text-ink">{{ s.referenciaPago || '—' }}</dd></div>
                  </dl>
                } @else {
                  <p class="text-meta text-muted">La empresa no tiene suscripción.</p>
                }

                <h3 class="pt-2 text-meta font-bold text-ink">Solicitudes de cambio de plan</h3>
                <ul class="divide-y divide-line rounded-lg border border-line">
                  @for (sol of d.solicitudes; track sol.id) {
                    <li class="flex flex-wrap items-center justify-between gap-2 px-3 py-2 text-meta">
                      <span class="font-semibold text-ink">{{ plan(sol.planSolicitadoNombre) }} · {{ sol.periodicidad === 'ANUAL' ? 'anual' : 'mensual' }}</span>
                      <span class="text-muted">USD {{ sol.monto | number: '1.2-2' }} · {{ sol.referenciaPago || '—' }}</span>
                      <span class="rounded-full border border-line bg-subtle px-2 py-0.5 text-meta font-semibold text-ink">{{ estado(sol.estado) }}</span>
                    </li>
                  } @empty {
                    <li class="px-3 py-3 text-meta text-muted">Sin solicitudes.</li>
                  }
                </ul>
              </section>
              <section class="space-y-3 rounded-xl border border-line bg-card p-4 shadow-xs" aria-labelledby="hist-titulo">
                <h2 id="hist-titulo" class="text-sm font-bold text-ink">Historial</h2>
                <ol class="space-y-3">
                  @for (h of d.historial; track h.id) {
                    <li class="border-l-2 border-line pl-3">
                      <p class="text-meta font-semibold text-ink">{{ nombreAccion(h.accion) }}</p>
                      <p class="text-meta text-muted">{{ h.fecha | date: 'dd/MM/yyyy HH:mm' }} · {{ estado(h.estadoAnterior) }} → {{ estado(h.estadoNuevo) }}</p>
                      @if (h.motivo) {
                        <p class="mt-0.5 text-meta text-ink">{{ h.motivo }}</p>
                      }
                    </li>
                  } @empty {
                    <li class="text-meta text-muted">Sin movimientos registrados.</li>
                  }
                </ol>
              </section>
            </div>
          }

          @case ('bitacora') {
            <app-bitacora-visor [idEmpresa]="id()" />
          }
        }
      } @else if (!error()) {
        <div class="rounded-xl border border-line bg-card p-10 text-center text-sm text-muted">
          <i class="pi pi-spin pi-spinner mr-1" aria-hidden="true"></i>Cargando la empresa…
        </div>
      }
    </div>

    <app-miembro-dialog [idEmpresa]="id()" [visible]="miembroAbierto()" [miembro]="miembroEditado()"
      (cerrado)="miembroAbierto.set(false)" (guardado)="miembroGuardado()" />

    <!-- Datos de la empresa -->
    <p-dialog [visible]="!!edicion()" (visibleChange)="!$event && edicion.set(null)" (onHide)="foco.devolver()" [modal]="true" [draggable]="false"
      [style]="{ width: '34rem', maxWidth: '95vw' }" header="Editar datos de la empresa">
      @if (edicion(); as e) {
        <div class="grid gap-3 sm:grid-cols-2">
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink sm:col-span-2">Razón social
            <input type="text" maxlength="150" [(ngModel)]="e.razonSocial" class="h-9 rounded-lg border bg-card px-3 text-sm text-ink outline-none focus:border-brand"
              [class]="edicionIntentada() && !e.razonSocial.trim() ? 'border-danger' : 'border-line'" />
            @if (edicionIntentada() && !e.razonSocial.trim()) { <span class="font-normal text-danger">Escribe la razón social.</span> }
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">NIT
            <input type="text" maxlength="50" [(ngModel)]="e.nit" class="h-9 rounded-lg border bg-card px-3 text-sm text-ink outline-none focus:border-brand"
              [class]="edicionIntentada() && !e.nit.trim() ? 'border-danger' : 'border-line'" />
            @if (edicionIntentada() && !e.nit.trim()) { <span class="font-normal text-danger">Escribe el NIT.</span> }
          </label>
          <div class="flex flex-col gap-1 text-meta font-semibold text-ink">
            <label for="edicion-rubro">Rubro</label>
            <p-select inputId="edicion-rubro" [options]="rubros" optionLabel="label" optionValue="value" [(ngModel)]="e.tipoRubro" [editable]="false" class="w-full" appendTo="body" />
          </div>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Ciudad
            <input type="text" maxlength="100" [(ngModel)]="e.ciudad" class="h-9 rounded-lg border border-line bg-card px-3 text-sm text-ink outline-none focus:border-brand" />
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Teléfono
            <input type="tel" maxlength="30" [(ngModel)]="e.telefono" class="h-9 rounded-lg border border-line bg-card px-3 text-sm text-ink outline-none focus:border-brand" />
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink sm:col-span-2">Correo de la empresa
            <input type="email" maxlength="150" [(ngModel)]="e.correoContacto" class="h-9 rounded-lg border border-line bg-card px-3 text-sm text-ink outline-none focus:border-brand" />
          </label>
        </div>
      }
      <ng-template #footer>
        <button type="button" (click)="edicion.set(null)" [disabled]="guardando()"
          class="h-9 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">Cancelar</button>
        <button type="button" (click)="guardarEdicion()" [disabled]="guardando()"
          class="h-9 rounded-lg bg-brand px-3.5 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong disabled:opacity-50">
          {{ guardando() ? 'Guardando…' : 'Guardar datos' }}
        </button>
      </ng-template>
    </p-dialog>

    <!-- Motivo de una acción -->
    <!-- Confirmación con nombre: el foco empieza en Cancelar y Confirmar avisa si falta el motivo. -->
    <p-dialog [visible]="!!accion()" (visibleChange)="!$event && cerrarMotivo()" (onHide)="foco.devolver()" [modal]="true" [draggable]="false"
      [style]="{ width: '30rem', maxWidth: '95vw' }" [header]="accion()?.titulo ?? ''"
      [focusOnShow]="false" (onShow)="botonCancelarMotivo()?.nativeElement?.focus()">
      @if (accion(); as a) {
        <div class="space-y-3">
          <p class="text-sm text-muted">{{ a.explicacion }}</p>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">
            Motivo
            <textarea rows="3" maxlength="500" [ngModel]="motivo()" (ngModelChange)="motivo.set($event); faltaMotivo.set(false)"
              (blur)="faltaMotivo.set(!motivo().trim())"
              [attr.aria-invalid]="faltaMotivo() || null" [attr.aria-describedby]="faltaMotivo() ? 'motivo-error' : null"
              class="rounded-lg border bg-card p-2.5 text-sm text-ink outline-none focus:border-brand"
              [class]="faltaMotivo() ? 'border-danger' : 'border-line'"></textarea>
          </label>
          @if (faltaMotivo()) {
            <p id="motivo-error" class="text-meta text-danger">Escribe el motivo: queda en el historial.</p>
          }
        </div>
      }
      <ng-template #footer>
        <button #cancelarMotivo type="button" (click)="cerrarMotivo()" [disabled]="guardando()"
          class="h-9 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">Cancelar</button>
        <button type="button" (click)="confirmarMotivo()" [disabled]="guardando()"
          class="h-9 rounded-lg px-3.5 text-meta font-semibold text-white disabled:opacity-50"
          [class]="accion()?.tipo === 'reactivar' || accion()?.tipo === 'activar-cuenta' ? 'bg-brand hover:bg-brand-strong' : 'bg-danger hover:opacity-90'">
          {{ guardando() ? 'Guardando…' : accion()?.boton }}
        </button>
      </ng-template>
    </p-dialog>

    <!-- Ajuste de la suscripción -->
    <p-dialog [visible]="ajusteAbierto()" (visibleChange)="ajusteAbierto.set($event)" (onHide)="foco.devolver()" [modal]="true" [draggable]="false"
      [style]="{ width: '32rem', maxWidth: '95vw' }" header="Ajustar suscripción">
      <div class="space-y-3">
        <p class="text-sm text-muted">Cambia el plan, la periodicidad o la vigencia sin pasar por un pago (cortesías o correcciones).</p>
        <div class="flex flex-col gap-1 text-meta font-semibold text-ink">
          <label for="ajuste-plan">Plan</label>
          <p-select inputId="ajuste-plan" [options]="planes()" optionLabel="etiqueta" optionValue="id" [ngModel]="ajustePlan()"
            (ngModelChange)="ajustePlan.set($event)" class="w-full" appendTo="body" />
          @if (ajusteIntentado() && !ajustePlan()) {
            <span class="font-normal text-danger">Elige el plan.</span>
          }
        </div>
        <div class="grid grid-cols-2 gap-3">
          <div class="flex flex-col gap-1 text-meta font-semibold text-ink">
            <label for="ajuste-periodicidad">Periodicidad</label>
            <p-select inputId="ajuste-periodicidad" [options]="periodicidades" optionLabel="label" optionValue="value" [ngModel]="ajustePeriodicidad()"
              (ngModelChange)="ajustePeriodicidad.set($event)" class="w-full" appendTo="body" />
          </div>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">
            Vence el
            <input type="date" [min]="hoy" [ngModel]="ajusteVence()" (ngModelChange)="ajusteVence.set($event)"
              class="h-[2.4rem] rounded-lg border border-line bg-card px-3 text-sm text-ink outline-none focus:border-brand" />
          </label>
        </div>
        <label class="flex flex-col gap-1 text-meta font-semibold text-ink">
          Motivo
          <textarea rows="3" maxlength="500" [ngModel]="ajusteMotivo()" (ngModelChange)="ajusteMotivo.set($event)"
            (blur)="ajusteIntentado.set(true)"
            [attr.aria-invalid]="(ajusteIntentado() && !ajusteMotivo().trim()) || null"
            class="rounded-lg border bg-card p-2.5 text-sm text-ink outline-none focus:border-brand"
            [class]="ajusteIntentado() && !ajusteMotivo().trim() ? 'border-danger' : 'border-line'"></textarea>
          @if (ajusteIntentado() && !ajusteMotivo().trim()) {
            <span class="font-normal text-danger">Escribe el motivo: queda en el historial de la suscripción.</span>
          }
        </label>
        @if (avisoLimites(); as aviso) {
          <p class="rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-meta text-amber-800">{{ aviso }}</p>
        }
      </div>
      <ng-template #footer>
        <button type="button" (click)="ajusteAbierto.set(false)" [disabled]="guardando()"
          class="h-9 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">Cancelar</button>
        <button type="button" (click)="guardarAjuste()" [disabled]="guardando()"
          class="h-9 rounded-lg bg-brand px-3.5 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong disabled:opacity-50">
          {{ guardando() ? 'Guardando…' : 'Guardar ajuste' }}
        </button>
      </ng-template>
    </p-dialog>

    <!-- Enlace de recuperación -->
    <p-dialog [visible]="!!enlace()" (visibleChange)="!$event && enlace.set(null)" (onHide)="foco.devolver()" [modal]="true" [draggable]="false"
      [style]="{ width: '34rem', maxWidth: '95vw' }" header="Enlace de recuperación">
      @if (enlace(); as e) {
        <div class="space-y-3">
          <p class="text-sm text-muted">
            Envíaselo por un medio seguro (un mensaje directo, no un grupo). Sirve una sola vez y vence a las
            {{ e.venceEn | date: 'HH:mm' }}.
          </p>
          <label for="enlace-generado" class="sr-only">Enlace</label>
          <input id="enlace-generado" readonly [value]="e.enlace" (focus)="$any($event.target).select()"
            class="h-10 w-full rounded-lg border border-line bg-subtle px-3 font-mono text-meta text-ink" />
        </div>
      }
      <ng-template #footer>
        <button type="button" (click)="enlace.set(null)"
          class="h-9 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">Cerrar</button>
        <button type="button" (click)="copiarEnlace()"
          class="inline-flex h-9 items-center gap-1.5 rounded-lg bg-brand px-3.5 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong">
          <i class="pi pi-copy text-meta" aria-hidden="true"></i>Copiar enlace
        </button>
      </ng-template>
    </p-dialog>
  `,
})
export class EmpresaDetalle implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly api = inject(SaasApiService);
  private readonly messages = inject(MessageService);
  private readonly confirmation = inject(ConfirmationService);
  private readonly destroyRef = inject(DestroyRef);

  /** Parámetro de la ruta /saas-admin/empresas/:id. */
  protected readonly id = signal(Number(this.route.snapshot.paramMap.get('id')));
  protected readonly detalle = signal<TenantDetalleDto | null>(null);
  protected readonly miembros = signal<MiembroEmpresaDto[]>([]);
  protected readonly cargandoMiembros = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly guardando = signal(false);
  protected readonly pestana = signal<Pestana>('resumen');

  protected readonly accion = signal<AccionConMotivo | null>(null);
  protected readonly motivo = signal('');
  protected readonly faltaMotivo = signal(false);
  protected readonly foco = new FocoDeDialogo();
  /** Cancelar recibe el foco al abrir una confirmación (Enter no confirma por accidente). */
  protected readonly botonCancelarMotivo = viewChild<ElementRef<HTMLButtonElement>>('cancelarMotivo');
  protected readonly enlace = signal<EnlaceRecuperacionDto | null>(null);
  protected readonly miembroAbierto = signal(false);
  protected readonly miembroEditado = signal<MiembroEmpresaDto | null>(null);
  protected readonly edicion = signal<EditarEmpresaRequest | null>(null);
  protected readonly edicionIntentada = signal(false);
  protected readonly rubros = RUBROS_EMPRESA;

  private readonly planesDisponibles = signal<PlanAdmin[]>([]);
  protected readonly planes = computed(() =>
    this.planesDisponibles().map((p) => ({ id: p.id, etiqueta: `${nombrePlan(p.nombre)} · USD ${p.precioMensual}/mes` })),
  );
  protected readonly periodicidades = [
    { value: 'MENSUAL', label: 'Mensual' },
    { value: 'ANUAL', label: 'Anual' },
  ];
  protected readonly ajusteAbierto = signal(false);
  protected readonly ajustePlan = signal<number | null>(null);
  protected readonly ajustePeriodicidad = signal<PeriodicidadSaas>('MENSUAL');
  protected readonly ajusteVence = signal('');
  protected readonly ajusteMotivo = signal('');
  protected readonly ajusteIntentado = signal(false);
  protected readonly hoy = new Date().toISOString().slice(0, 10);

  protected readonly pestanas: { id: Pestana; titulo: string; icono: string }[] = [
    { id: 'resumen', titulo: 'Resumen', icono: 'pi-chart-bar' },
    { id: 'miembros', titulo: 'Miembros', icono: 'pi-users' },
    { id: 'suscripcion', titulo: 'Suscripción', icono: 'pi-credit-card' },
    { id: 'bitacora', titulo: 'Bitácora', icono: 'pi-list-check' },
  ];

  /** Si el plan elegido queda por debajo de lo que la empresa ya usa, se avisa antes de guardar. */
  protected readonly avisoLimites = computed(() => {
    const plan = this.planesDisponibles().find((p) => p.id === this.ajustePlan());
    const uso = this.detalle()?.uso ?? [];
    if (!plan) return null;
    const limites: Record<string, number | null> = {
      USUARIOS: plan.maxUsuarios,
      ALMACENES: plan.maxAlmacenes,
      ARTICULOS: plan.maxArticulos,
    };
    const excedidos = uso.filter((u) => limites[u.recurso] != null && u.usados > (limites[u.recurso] as number));
    return excedidos.length
      ? `La empresa ya usa más de lo que permite ${nombrePlan(plan.nombre)} en: ${excedidos.map((u) => this.nombreRecurso(u).toLowerCase()).join(', ')}. No se borra nada, pero no podrá crear más hasta bajar de ese límite.`
      : null;
  });

  protected readonly plan = nombrePlan;
  protected readonly estado = estadoSuscripcion;
  protected readonly rol = rolLabel;

  ngOnInit(): void {
    this.cargar();
    this.api
      .getPlanesAdmin()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({ next: (planes) => this.planesDisponibles.set(planes), error: () => undefined });
  }

  cargar(): void {
    this.error.set(null);
    this.api
      .getTenantDetalle(this.id())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (detalle) => this.detalle.set(detalle),
        error: (err: HttpErrorResponse) =>
          this.error.set(err.status === 404 ? 'No encontramos esa empresa.' : err.error?.message ?? 'No se pudo cargar la empresa.'),
      });
    this.cargarMiembros();
  }

  private cargarMiembros(): void {
    this.cargandoMiembros.set(true);
    this.api
      .getMiembros(this.id())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (miembros) => {
          this.miembros.set(miembros);
          this.cargandoMiembros.set(false);
        },
        error: () => this.cargandoMiembros.set(false),
      });
  }

  protected abrirMiembro(miembro: MiembroEmpresaDto | null): void {
    this.miembroEditado.set(miembro);
    this.miembroAbierto.set(true);
  }

  protected miembroGuardado(): void {
    this.miembroAbierto.set(false);
    this.cargar();
  }

  protected abrirEdicion(): void {
    const d = this.detalle();
    if (!d) return;
    this.foco.recordar();
    this.edicionIntentada.set(false);
    this.edicion.set({
      razonSocial: d.resumen.razonSocial,
      nit: d.resumen.nit ?? '',
      tipoRubro: d.rubro ?? 'MANUFACTURA_GENERAL',
      ciudad: d.resumen.ciudad ?? '',
      correoContacto: d.resumen.correoContacto ?? '',
      telefono: d.resumen.telefono ?? '',
    });
  }

  protected guardarEdicion(): void {
    const e = this.edicion();
    this.edicionIntentada.set(true);
    if (!e || !e.razonSocial.trim() || !e.nit.trim()) return;
    this.guardando.set(true);
    this.api
      .editarEmpresa(this.id(), e)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (detalle) => {
          this.guardando.set(false);
          this.edicion.set(null);
          this.detalle.set(detalle);
          this.messages.add({ severity: 'success', summary: 'Datos guardados', detail: detalle.resumen.razonSocial });
        },
        error: (err: HttpErrorResponse) => {
          this.guardando.set(false);
          this.messages.add({ severity: 'error', summary: 'No se pudieron guardar', detail: err.error?.message ?? 'Inténtalo de nuevo.' });
        },
      });
  }

  protected pedirMotivo(accion: AccionConMotivo): void {
    this.foco.recordar();
    this.motivo.set('');
    this.faltaMotivo.set(false);
    this.accion.set(accion);
  }

  protected cerrarMotivo(): void {
    if (!this.guardando()) this.accion.set(null);
  }

  protected confirmarMotivo(): void {
    const accion = this.accion();
    const motivo = this.motivo().trim();
    if (!accion) return;
    if (!motivo) {
      this.faltaMotivo.set(true);
      return;
    }
    this.guardando.set(true);
    const peticion: Observable<unknown> =
      accion.tipo === 'suspender'
        ? this.api.cambiarEstadoTenant(this.id(), 'SUSPENDIDA', motivo)
        : accion.tipo === 'reactivar'
          ? this.api.cambiarEstadoTenant(this.id(), 'ACTIVA', motivo)
          : accion.tipo === 'rechazar'
            ? this.api.rechazarPago(this.id(), motivo)
            : this.api.cambiarEstadoMiembro(this.id(), accion.miembro!.id, accion.tipo === 'activar-cuenta', motivo);
    peticion.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.guardando.set(false);
        this.accion.set(null);
        this.messages.add({ severity: 'success', summary: 'Cambio guardado', detail: accion.titulo });
        this.cargar();
      },
      error: (err: HttpErrorResponse) => {
        this.guardando.set(false);
        this.messages.add({ severity: 'error', summary: 'No se pudo guardar', detail: err.error?.message ?? 'Inténtalo de nuevo.' });
      },
    });
  }

  protected aprobar(): void {
    const d = this.detalle();
    if (!d) return;
    this.confirmation.confirm({
      header: 'Aprobar el pago',
      message: d.resumen.solicitudUpgradePendiente
        ? `¿Aprobar el cambio de ${d.resumen.razonSocial} al plan ${nombrePlan(d.resumen.solicitudUpgradePendiente.planSolicitadoNombre)}? Comprueba antes el comprobante en el extracto.`
        : `¿Aprobar el pago de ${d.resumen.razonSocial}? La suscripción quedará activa.`,
      icon: 'pi pi-check-circle',
      acceptLabel: 'Aprobar',
      rejectLabel: 'Cancelar',
      rejectButtonProps: { severity: 'secondary', outlined: true },
      accept: () => {
        this.guardando.set(true);
        this.api
          .aprobarPago(this.id())
          .pipe(takeUntilDestroyed(this.destroyRef))
          .subscribe({
            next: () => {
              this.guardando.set(false);
              this.messages.add({ severity: 'success', summary: 'Pago aprobado' });
              this.cargar();
            },
            error: (err: HttpErrorResponse) => {
              this.guardando.set(false);
              this.messages.add({ severity: 'error', summary: 'No se pudo aprobar', detail: err.error?.message ?? 'Inténtalo de nuevo.' });
            },
          });
      },
    });
  }

  protected abrirAjuste(): void {
    const s = this.detalle()?.suscripcion;
    if (!s) return;
    this.foco.recordar();
    this.ajustePlan.set(s.idPlan);
    this.ajustePeriodicidad.set(s.periodicidad ?? 'MENSUAL');
    this.ajusteVence.set(s.fechaFin && s.fechaFin >= this.hoy ? s.fechaFin : '');
    this.ajusteMotivo.set('');
    this.ajusteIntentado.set(false);
    this.ajusteAbierto.set(true);
  }

  protected guardarAjuste(): void {
    const plan = this.ajustePlan();
    this.ajusteIntentado.set(true);
    if (!plan || !this.ajusteMotivo().trim()) return;
    this.guardando.set(true);
    this.api
      .modificarSuscripcion(this.id(), {
        planId: plan,
        periodicidad: this.ajustePeriodicidad(),
        fechaFin: this.ajusteVence() || null,
        motivo: this.ajusteMotivo().trim(),
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (detalle) => {
          this.guardando.set(false);
          this.ajusteAbierto.set(false);
          this.detalle.set(detalle);
          this.messages.add({ severity: 'success', summary: 'Suscripción ajustada', detail: `Plan ${nombrePlan(detalle.suscripcion?.plan)}` });
        },
        error: (err: HttpErrorResponse) => {
          this.guardando.set(false);
          this.messages.add({ severity: 'error', summary: 'No se pudo ajustar', detail: err.error?.message ?? 'Inténtalo de nuevo.' });
        },
      });
  }

  protected generarEnlace(miembro: MiembroEmpresaDto): void {
    this.foco.recordar();
    this.guardando.set(true);
    this.api
      .enlaceRecuperacionMiembro(this.id(), miembro.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (enlace) => {
          this.guardando.set(false);
          this.enlace.set(enlace);
        },
        error: (err: HttpErrorResponse) => {
          this.guardando.set(false);
          this.messages.add({ severity: 'error', summary: 'No se pudo generar el enlace', detail: err.error?.message ?? 'Inténtalo de nuevo.' });
        },
      });
  }

  protected copiarEnlace(): void {
    const enlace = this.enlace()?.enlace;
    if (!enlace) return;
    navigator.clipboard?.writeText(enlace).then(
      () => this.messages.add({ severity: 'success', summary: 'Enlace copiado', life: 2000 }),
      () => this.messages.add({ severity: 'warn', summary: 'Copia el enlace a mano', detail: 'El navegador no permitió copiarlo.' }),
    );
  }

  protected esReactivable(estado: string): boolean {
    return estado === 'SUSPENDIDA' || estado === 'CANCELADA' || estado === 'VENCIDA';
  }

  protected claseEstado(estado: string): string {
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

  protected nombreRecurso(uso: UsoRecursoDto): string {
    return uso.recurso === 'USUARIOS' ? 'Usuarios' : uso.recurso === 'ALMACENES' ? 'Almacenes' : 'Artículos';
  }

  protected porcentaje(uso: UsoRecursoDto): number {
    if (uso.limite == null || uso.limite === 0) return uso.limite === 0 ? 100 : 8;
    return Math.min(100, Math.round((uso.usados * 100) / uso.limite));
  }

  protected nombreModulo(codigo: string): string {
    return NOMBRE_MODULO[codigo] ?? codigo;
  }

  protected rubro(codigo: string | null): string {
    if (!codigo) return '—';
    const texto = codigo.replaceAll('_', ' ').toLowerCase();
    return texto.charAt(0).toUpperCase() + texto.slice(1);
  }

  protected nombreAccion(codigo: string): string {
    const acciones: Record<string, string> = {
      AJUSTE_SUPER_ADMIN: 'Ajuste de la plataforma',
      APROBAR_PAGO: 'Pago aprobado',
      RECHAZAR_PAGO: 'Pago rechazado',
      APROBAR_UPGRADE: 'Cambio de plan aprobado',
      RECHAZAR_UPGRADE: 'Cambio de plan rechazado',
    };
    return acciones[codigo] ?? codigo.replaceAll('_', ' ').toLowerCase().replace(/^./, (c) => c.toUpperCase());
  }
}

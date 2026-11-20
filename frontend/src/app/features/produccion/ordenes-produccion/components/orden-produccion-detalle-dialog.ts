import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import {
  DetalleOrdenProduccion,
  Disponibilidad,
  ESTADO_OP,
  mensajeError,
  OrdenProduccion,
} from '../models/orden-produccion.models';
import { OrdenesProduccionService } from '../services/ordenes-produccion.service';

type Vista = 'detalle' | 'liberar' | 'cerrar' | 'anular';

/** Detalle de una orden con sus acciones: liberar (HU-31), registrar producción (HU-32 y HU-33) y anular. */
@Component({
  selector: 'app-orden-produccion-detalle-dialog',
  standalone: true,
  imports: [DatePipe, DecimalPipe, FormsModule, DialogModule, InputNumberModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog [visible]="visible()" (visibleChange)="alCerrar($event)" [modal]="true" [draggable]="false" [resizable]="false"
      [dismissableMask]="vista() === 'detalle'" [style]="{ width: '50rem', maxWidth: '95vw' }"
      [header]="titulo()">
      @if (detalle(); as d) {
        @let o = d.orden;
        <div class="space-y-4 pt-1">
          <div class="flex flex-wrap items-start justify-between gap-3">
            <div>
              <p class="text-sm font-bold text-ink"><span class="font-mono">{{ o.articuloCodigo }}</span> · {{ o.articuloDescripcion }}</p>
              <p class="text-xs text-muted mt-0.5">
                {{ o.cantidadProducida | number: '1.0-4' }} de {{ o.cantidadPlanificada | number: '1.0-4' }} {{ o.unidad }} producidas
              </p>
            </div>
            <span class="inline-flex px-2.5 py-0.5 rounded-full text-meta font-semibold border" [class]="clase(o)">{{ etiqueta(o) }}</span>
          </div>

          @if (vista() === 'detalle') {
            <dl class="grid grid-cols-1 sm:grid-cols-3 gap-x-4 gap-y-3 text-xs">
              <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">Inicio</dt><dd class="font-mono text-ink">{{ o.fechaInicio | date: 'dd/MM/yyyy' }}</dd></div>
              <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">Entrega</dt>
                <dd class="font-mono" [class.text-red-700]="o.atrasada">{{ o.fechaEntrega | date: 'dd/MM/yyyy' }}{{ o.atrasada ? ' · atrasada' : '' }}</dd></div>
              <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">Pendiente</dt><dd class="font-mono text-ink">{{ o.cantidadPendiente | number: '1.0-4' }} {{ o.unidad }}</dd></div>
              <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">Componentes de</dt><dd class="text-ink">{{ o.almacenComponentes }}</dd></div>
              <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">Terminado a</dt><dd class="text-ink">{{ o.almacenDestino }}</dd></div>
              <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">Origen</dt><dd class="text-ink">{{ o.ordenPlanificadaId ? 'Corrida MRP' : 'Manual' }}</dd></div>
              <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">Creada por</dt><dd class="text-ink">{{ o.creadoPor || '-' }}</dd></div>
              @if (o.liberadoPor) {
                <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">Liberada</dt><dd class="text-ink">{{ o.liberadoPor }} · {{ o.fechaLiberacion | date: 'dd/MM/yyyy HH:mm' }}</dd></div>
              }
              @if (o.cerradoPor) {
                <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">{{ o.estado === 'ANULADA' ? 'Anulada' : 'Cerrada' }}</dt><dd class="text-ink">{{ o.cerradoPor }} · {{ o.fechaCierre | date: 'dd/MM/yyyy HH:mm' }}</dd></div>
              }
            </dl>
            @if (o.motivoAnulacion) {
              <p class="text-xs bg-red-50 border border-red-200 text-red-700 rounded-lg px-3 py-2">Motivo: {{ o.motivoAnulacion }}</p>
            }
            @if (o.observaciones) { <p class="text-xs text-muted">{{ o.observaciones }}</p> }

            <div>
              <h3 class="text-xs font-bold text-ink mb-2">Consumos registrados</h3>
              <div class="rounded-xl border border-line overflow-hidden">
                <div class="overflow-x-auto">
                  <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[560px]">
                    <thead><tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                      <th class="py-2 px-3">Componente</th><th class="py-2 px-3 text-right">Teórico</th>
                      <th class="py-2 px-3 text-right">Real</th><th class="py-2 px-3 text-right">Merma real</th><th class="py-2 px-3">Fecha</th>
                    </tr></thead>
                    <tbody class="divide-y divide-slate-100">
                      @for (c of d.consumos; track $index) {
                        <tr>
                          <td class="py-2 px-3 text-xs"><span class="font-mono font-semibold">{{ c.codigo }}</span><span class="text-muted ml-1.5">{{ c.descripcion }}</span></td>
                          <td class="py-2 px-3 text-xs text-right font-mono whitespace-nowrap">{{ c.cantidadTeorica | number: '1.0-4' }} {{ c.unidad }}</td>
                          <td class="py-2 px-3 text-xs text-right font-mono whitespace-nowrap">{{ c.cantidadReal | number: '1.0-4' }} {{ c.unidad }}</td>
                          <td class="py-2 px-3 text-xs text-right font-mono" [class.text-red-700]="c.mermaReal > c.mermaTeorica">{{ c.mermaReal | number: '1.2-2' }} %</td>
                          <td class="py-2 px-3 text-xs font-mono whitespace-nowrap">{{ c.fecha | date: 'dd/MM/yyyy' }}</td>
                        </tr>
                      } @empty {
                        <tr><td colspan="5" class="py-6 text-center text-xs text-muted">Todavía no se registró producción.</td></tr>
                      }
                    </tbody>
                  </table>
                </div>
              </div>
            </div>

            <div class="flex flex-wrap justify-end gap-2 pt-3 border-t border-line">
              <button type="button" (click)="alCerrar(false)"
                class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg cursor-pointer">Cerrar</button>
              @if (puedeCerrar() && (o.estado === 'PLANIFICADA' || o.estado === 'LIBERADA' || o.estado === 'EN_PROCESO')) {
                <button type="button" (click)="vista.set('anular')"
                  class="px-3.5 py-2 text-xs font-semibold text-red-700 hover:bg-red-50 border border-red-200 rounded-lg cursor-pointer">
                  {{ o.estado === 'EN_PROCESO' ? 'Cerrar sin completar' : 'Anular' }}
                </button>
              }
              @if (puedeLiberar() && o.estado === 'PLANIFICADA') {
                <button type="button" (click)="verDisponibilidad()"
                  class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer">Revisar y liberar</button>
              }
              @if (puedeCerrar() && (o.estado === 'LIBERADA' || o.estado === 'EN_PROCESO')) {
                <button type="button" (click)="prepararCierre()"
                  class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer">Registrar producción</button>
              }
            </div>
          }

          @if (vista() === 'liberar') {
            @if (disponibilidad(); as disp) {
              <p class="text-xs rounded-lg px-3 py-2 border"
                [class]="disp.completa ? 'bg-emerald-50 border-emerald-200 text-emerald-800' : 'bg-amber-50 border-amber-200 text-amber-900'">
                {{ disp.mensaje }}
              </p>
              <div class="rounded-xl border border-line overflow-hidden">
                <div class="overflow-x-auto">
                  <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[520px]">
                    <thead><tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                      <th class="py-2 px-3">Componente</th><th class="py-2 px-3 text-right">Requerido</th>
                      <th class="py-2 px-3 text-right">Disponible</th><th class="py-2 px-3 text-right">Falta</th>
                    </tr></thead>
                    <tbody class="divide-y divide-slate-100">
                      @for (c of disp.componentes; track c.articuloId) {
                        <tr>
                          <td class="py-2 px-3 text-xs"><span class="font-mono font-semibold">{{ c.codigo }}</span><span class="text-muted ml-1.5">{{ c.descripcion }}</span></td>
                          <td class="py-2 px-3 text-xs text-right font-mono whitespace-nowrap">{{ c.requerido | number: '1.0-4' }} {{ c.unidad }}</td>
                          <td class="py-2 px-3 text-xs text-right font-mono whitespace-nowrap">{{ c.disponible | number: '1.0-4' }}</td>
                          <td class="py-2 px-3 text-xs text-right font-mono font-semibold" [class.text-red-700]="c.faltante > 0">
                            {{ c.faltante > 0 ? (c.faltante | number: '1.0-4') : '—' }}
                          </td>
                        </tr>
                      }
                    </tbody>
                  </table>
                </div>
              </div>
              <div class="flex justify-end gap-2 pt-3 border-t border-line">
                <button type="button" (click)="vista.set('detalle')"
                  class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg cursor-pointer">Volver</button>
                <button type="button" (click)="liberar()" [disabled]="!disp.completa || ocupado()"
                  class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer disabled:opacity-60 disabled:cursor-not-allowed">
                  {{ ocupado() ? 'Liberando…' : 'Liberar orden' }}
                </button>
              </div>
            } @else {
              <p class="text-xs text-muted py-6 text-center">Revisando existencias…</p>
            }
          }

          @if (vista() === 'cerrar') {
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div>
                <label for="cierre-cantidad" class="block text-xs font-semibold text-ink mb-1">Cantidad producida</label>
                <p-inputnumber inputId="cierre-cantidad" [ngModel]="producida()" (ngModelChange)="cambiarProducida($event)"
                  [min]="0" [max]="o.cantidadPendiente" [maxFractionDigits]="4" locale="es-BO" class="w-full" inputStyleClass="w-full" />
                <p class="text-meta text-muted mt-1">Falta producir {{ o.cantidadPendiente | number: '1.0-4' }} {{ o.unidad }}.</p>
              </div>
              <label class="flex items-start gap-2 text-xs text-ink sm:pt-6 cursor-pointer">
                <input type="checkbox" [ngModel]="definitivo()" (ngModelChange)="definitivo.set($event)" class="mt-0.5" />
                <span>Cerrar la orden aunque falte producir
                  <span class="block text-meta text-muted">Si no, queda en proceso hasta completar la cantidad.</span></span>
              </label>
            </div>
            <div>
              <h3 class="text-xs font-bold text-ink mb-1">Consumo real de componentes</h3>
              <p class="text-meta text-muted mb-2">Viene con lo teórico de la lista de materiales; corrige lo que realmente salió del almacén.</p>
              <div class="rounded-xl border border-line overflow-hidden">
                <div class="overflow-x-auto">
                  <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[520px]">
                    <thead><tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                      <th class="py-2 px-3">Componente</th><th class="py-2 px-3 text-right">Teórico</th><th class="py-2 px-3 text-right w-40">Real</th>
                    </tr></thead>
                    <tbody class="divide-y divide-slate-100">
                      @for (c of consumos(); track c.articuloId; let i = $index) {
                        <tr>
                          <td class="py-2 px-3 text-xs"><span class="font-mono font-semibold">{{ c.codigo }}</span><span class="text-muted ml-1.5">{{ c.unidad }}</span></td>
                          <td class="py-2 px-3 text-xs text-right font-mono">{{ c.teorico | number: '1.0-4' }}</td>
                          <td class="py-2 px-3 text-right">
                            <p-inputnumber [inputId]="'real-' + c.articuloId" [ngModel]="c.real" (ngModelChange)="cambiarReal(i, $event)"
                              [min]="0" [maxFractionDigits]="4" locale="es-BO" size="small" inputStyleClass="w-28 text-right"
                              [ariaLabel]="'Consumo real de ' + c.codigo" />
                          </td>
                        </tr>
                      }
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
            <div class="flex justify-end gap-2 pt-3 border-t border-line">
              <button type="button" (click)="vista.set('detalle')"
                class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg cursor-pointer">Volver</button>
              <button type="button" (click)="registrar()" [disabled]="!(producida() > 0) || ocupado()"
                class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer disabled:opacity-60 disabled:cursor-not-allowed">
                {{ ocupado() ? 'Registrando…' : 'Registrar producción' }}
              </button>
            </div>
          }

          @if (vista() === 'anular') {
            <p class="text-xs text-ink">
              @if (o.estado === 'EN_PROCESO') {
                Ya se produjeron {{ o.cantidadProducida | number: '1.0-4' }}: la orden se cierra con eso y lo que falta no se fabrica.
              } @else {
                La orden {{ o.codigo }} queda anulada y no se fabrica. Esto no se puede deshacer.
              }
            </p>
            <div>
              <label for="anular-motivo" class="block text-xs font-semibold text-ink mb-1">Motivo</label>
              <textarea id="anular-motivo" rows="2" maxlength="500" [ngModel]="motivo()" (ngModelChange)="motivo.set($event)"
                class="w-full px-3 py-2 bg-slate-50 border border-line rounded-lg text-xs text-ink"></textarea>
              @if (motivoTocado() && !motivo().trim()) { <p class="text-meta text-red-700 mt-1">Escribe el motivo.</p> }
            </div>
            <div class="flex justify-end gap-2 pt-3 border-t border-line">
              <button type="button" (click)="vista.set('detalle')"
                class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg cursor-pointer">Volver</button>
              <button type="button" (click)="anular()" [disabled]="ocupado()"
                class="px-3.5 py-2 text-xs font-semibold bg-red-600 hover:bg-red-700 text-white rounded-lg cursor-pointer disabled:opacity-60">
                {{ o.estado === 'EN_PROCESO' ? 'Cerrar ' + o.codigo : 'Anular ' + o.codigo }}
              </button>
            </div>
          }
        </div>
      } @else {
        <p class="text-xs text-muted py-8 text-center">{{ errorCarga() || 'Cargando la orden…' }}</p>
      }
    </p-dialog>
  `,
})
export class OrdenProduccionDetalleDialog {
  private readonly service = inject(OrdenesProduccionService);
  private readonly auth = inject(AuthService);
  private readonly mensajes = inject(MessageService);

  readonly visible = input(false);
  readonly ordenId = input<number | null>(null);
  readonly visibleChange = output<boolean>();
  readonly cambio = output<OrdenProduccion>();

  readonly detalle = signal<DetalleOrdenProduccion | null>(null);
  readonly errorCarga = signal<string | null>(null);
  readonly vista = signal<Vista>('detalle');
  readonly disponibilidad = signal<Disponibilidad | null>(null);
  readonly ocupado = signal(false);
  readonly producida = signal(0);
  readonly definitivo = signal(false);
  readonly consumos = signal<{ articuloId: number; codigo: string; unidad: string | null; porUnidad: number; teorico: number; real: number }[]>([]);
  readonly motivo = signal('');
  readonly motivoTocado = signal(false);

  readonly puedeLiberar = computed(() => this.auth.hasPermission(Permissions.PRODUCCION_LIBERAR));
  readonly puedeCerrar = computed(() => this.auth.hasPermission(Permissions.PRODUCCION_CERRAR));
  readonly titulo = computed(() => {
    const o = this.detalle()?.orden;
    const prefijo = { detalle: 'Orden', liberar: 'Liberar', cerrar: 'Registrar producción de', anular: 'Anular' }[this.vista()];
    return o ? `${prefijo} ${o.codigo}` : 'Orden de producción';
  });

  constructor() {
    effect(() => {
      const id = this.ordenId();
      if (this.visible() && id) this.cargar(id);
    });
  }

  private cargar(id: number): void {
    this.detalle.set(null);
    this.errorCarga.set(null);
    this.vista.set('detalle');
    this.service.detalle(id).subscribe({
      next: (d) => this.detalle.set(d),
      error: (e) => this.errorCarga.set(mensajeError(e, 'No se pudo abrir la orden.')),
    });
  }

  etiqueta(o: OrdenProduccion): string {
    return ESTADO_OP[o.estado].label;
  }

  clase(o: OrdenProduccion): string {
    return ESTADO_OP[o.estado].clase;
  }

  alCerrar(visible: boolean): void {
    if (!visible) {
      this.vista.set('detalle');
      this.disponibilidad.set(null);
    }
    this.visibleChange.emit(visible);
  }

  verDisponibilidad(): void {
    const o = this.detalle()?.orden;
    if (!o) return;
    this.vista.set('liberar');
    this.disponibilidad.set(null);
    this.service.disponibilidad(o.id).subscribe({
      next: (d) => this.disponibilidad.set(d),
      error: (e) => {
        this.vista.set('detalle');
        this.mensajes.add({ severity: 'error', summary: 'Disponibilidad', detail: mensajeError(e, 'No se pudo revisar el stock.') });
      },
    });
  }

  liberar(): void {
    const o = this.detalle()?.orden;
    if (!o) return;
    this.ocupado.set(true);
    this.service.liberar(o.id).subscribe({
      next: (orden) => {
        this.ocupado.set(false);
        this.mensajes.add({ severity: 'success', summary: 'Orden liberada', detail: `${orden.codigo} pasa a planta.` });
        this.actualizar(orden);
      },
      error: (e) => {
        this.ocupado.set(false);
        this.mensajes.add({ severity: 'error', summary: 'No se liberó', detail: mensajeError(e, 'Revisa las existencias.') });
        this.verDisponibilidad();
      },
    });
  }

  prepararCierre(): void {
    const o = this.detalle()?.orden;
    if (!o) return;
    this.vista.set('cerrar');
    this.definitivo.set(false);
    this.producida.set(o.cantidadPendiente);
    // Los componentes y su cantidad por unidad salen de la disponibilidad (lista de materiales vigente).
    this.service.disponibilidad(o.id).subscribe({
      next: (d) => {
        const base = d.cantidad > 0 ? d.cantidad : 1;
        this.consumos.set(
          d.componentes.map((c) => {
            const porUnidad = c.requerido / base;
            const teorico = this.redondear(porUnidad * this.producida());
            return { articuloId: c.articuloId, codigo: c.codigo, unidad: c.unidad, porUnidad, teorico, real: teorico };
          }),
        );
      },
      error: (e) => this.mensajes.add({ severity: 'error', summary: 'Componentes', detail: mensajeError(e, 'No se pudo leer la lista de materiales.') }),
    });
  }

  cambiarProducida(valor: number | null): void {
    const cantidad = valor ?? 0;
    this.producida.set(cantidad);
    this.consumos.update((lista) =>
      lista.map((c) => {
        const teorico = this.redondear(c.porUnidad * cantidad);
        return { ...c, teorico, real: c.real === c.teorico ? teorico : c.real };
      }),
    );
  }

  cambiarReal(indice: number, valor: number | null): void {
    this.consumos.update((lista) => lista.map((c, i) => (i === indice ? { ...c, real: valor ?? 0 } : c)));
  }

  registrar(): void {
    const o = this.detalle()?.orden;
    if (!o) return;
    this.ocupado.set(true);
    this.service
      .cerrar(o.id, {
        cantidadProducida: this.producida(),
        definitivo: this.definitivo(),
        consumos: this.consumos().map((c) => ({ articuloId: c.articuloId, cantidadReal: c.real })),
      })
      .subscribe({
        next: (d) => {
          this.ocupado.set(false);
          this.detalle.set(d);
          this.vista.set('detalle');
          this.cambio.emit(d.orden);
          this.mensajes.add({
            severity: 'success',
            summary: d.orden.estado === 'CERRADA' ? 'Orden cerrada' : 'Producción registrada',
            detail: `Entraron ${this.producida()} ${d.orden.unidad ?? ''} a ${d.orden.almacenDestino}.`,
          });
        },
        error: (e) => {
          this.ocupado.set(false);
          this.mensajes.add({ severity: 'error', summary: 'No se registró', detail: mensajeError(e, 'Revisa las existencias de los componentes.'), life: 9000 });
        },
      });
  }

  anular(): void {
    const o = this.detalle()?.orden;
    this.motivoTocado.set(true);
    if (!o || !this.motivo().trim()) return;
    this.ocupado.set(true);
    this.service.anular(o.id, this.motivo().trim()).subscribe({
      next: (orden) => {
        this.ocupado.set(false);
        this.motivo.set('');
        this.motivoTocado.set(false);
        this.mensajes.add({ severity: 'success', summary: orden.estado === 'ANULADA' ? 'Orden anulada' : 'Orden cerrada', detail: orden.codigo });
        this.actualizar(orden);
      },
      error: (e) => {
        this.ocupado.set(false);
        this.mensajes.add({ severity: 'error', summary: 'No se pudo', detail: mensajeError(e, 'Inténtalo de nuevo.') });
      },
    });
  }

  private actualizar(orden: OrdenProduccion): void {
    this.detalle.update((d) => (d ? { ...d, orden } : d));
    this.vista.set('detalle');
    this.cambio.emit(orden);
  }

  private redondear(valor: number): number {
    return Math.round(valor * 10000) / 10000;
  }
}

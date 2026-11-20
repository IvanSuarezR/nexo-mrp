import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { descargarArchivo, hoyIso, mensajeError } from '@shared/utils/api';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { SelectModule } from 'primeng/select';
import { DetalleOrdenCompra, ESTADO_OC, OpcionesCompra, OrdenCompra } from '../models/orden-compra.models';
import { OrdenesCompraService } from '../services/ordenes-compra.service';

type Vista = 'detalle' | 'rechazar' | 'cancelar' | 'recibir';

interface LineaRecepcion {
  lineaId: number;
  codigo: string;
  descripcion: string;
  unidad: string | null;
  pendiente: number;
  cantidad: number;
  controlaLote: boolean;
  lote: string;
  vence: string;
}

/** Detalle con sus acciones: enviar a aprobar, aprobar o rechazar (HU-28), recibir (HU-27), cancelar y PDF. */
@Component({
  selector: 'app-orden-compra-detalle-dialog',
  standalone: true,
  imports: [DatePipe, DecimalPipe, FormsModule, DialogModule, InputNumberModule, SelectModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog [visible]="visible()" (visibleChange)="alCerrar($event)" [modal]="true" [draggable]="false" [resizable]="false"
      [dismissableMask]="vista() === 'detalle'" [style]="{ width: '54rem', maxWidth: '95vw' }" [header]="titulo()">
      @if (detalle(); as d) {
        @let o = d.orden;
        <div class="space-y-4 pt-1">
          <div class="flex flex-wrap items-start justify-between gap-3">
            <div>
              <p class="text-sm font-bold text-ink">{{ o.proveedor }}</p>
              <p class="text-xs text-muted mt-0.5">{{ o.lineas.length }} artículos · {{ o.total | number: '1.2-2' }} {{ o.moneda }}</p>
            </div>
            <span class="inline-flex px-2.5 py-0.5 rounded-full text-meta font-semibold border" [class]="clase(o)">{{ etiqueta(o) }}</span>
          </div>

          @if (vista() === 'detalle') {
            <dl class="grid grid-cols-1 sm:grid-cols-3 gap-x-4 gap-y-3 text-xs">
              <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">Emisión</dt><dd class="font-mono text-ink">{{ o.fechaEmision | date: 'dd/MM/yyyy' }}</dd></div>
              <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">Entrega</dt>
                <dd class="font-mono" [class.text-red-700]="o.atrasada">{{ o.fechaEntrega | date: 'dd/MM/yyyy' }}{{ o.atrasada ? ' · atrasada' : '' }}</dd></div>
              <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">Elaboró</dt><dd class="text-ink">{{ o.creadoPor || '-' }}</dd></div>
              @if (o.enviadoPor) {
                <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">Envió a aprobar</dt><dd class="text-ink">{{ o.enviadoPor }} · {{ o.fechaEnvio | date: 'dd/MM/yyyy HH:mm' }}</dd></div>
              }
              @if (o.aprobadoPor) {
                <div><dt class="text-meta font-semibold text-muted uppercase tracking-wide">{{ o.estado === 'RECHAZADA' ? 'Rechazó' : 'Aprobó' }}</dt>
                  <dd class="text-ink">{{ o.aprobadoPor }} · {{ o.fechaAprobacion | date: 'dd/MM/yyyy HH:mm' }}</dd></div>
              }
            </dl>
            @if (o.motivo) {
              <p class="text-xs bg-red-50 border border-red-200 text-red-700 rounded-lg px-3 py-2">Motivo: {{ o.motivo }}</p>
            }
            <div class="rounded-xl border border-line overflow-hidden">
              <div class="overflow-x-auto">
                <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[620px]">
                  <thead><tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                    <th class="py-2 px-3">Artículo</th><th class="py-2 px-3 text-right">Cantidad</th><th class="py-2 px-3 text-right">Precio</th>
                    <th class="py-2 px-3 text-right">Importe</th><th class="py-2 px-3 text-right">Recibido</th>
                  </tr></thead>
                  <tbody class="divide-y divide-slate-100">
                    @for (l of o.lineas; track l.id) {
                      <tr>
                        <td class="py-2 px-3 text-xs"><span class="font-mono font-semibold">{{ l.articuloCodigo }}</span><span class="text-muted ml-1.5">{{ l.articuloDescripcion }}</span></td>
                        <td class="py-2 px-3 text-xs text-right font-mono whitespace-nowrap">{{ l.cantidad | number: '1.0-4' }} {{ l.unidad }}</td>
                        <td class="py-2 px-3 text-xs text-right font-mono">{{ l.precioUnitario | number: '1.2-4' }}</td>
                        <td class="py-2 px-3 text-xs text-right font-mono">{{ l.importe | number: '1.2-2' }}</td>
                        <td class="py-2 px-3 text-xs text-right font-mono" [class.text-emerald-700]="l.cantidadPendiente === 0">{{ l.cantidadRecibida | number: '1.0-4' }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            </div>
            @if (d.recepciones.length) {
              <div>
                <h3 class="text-xs font-bold text-ink mb-2">Recepciones</h3>
                <ul class="space-y-1.5">
                  @for (r of d.recepciones; track r.id) {
                    <li class="text-xs text-ink rounded-lg border border-line px-3 py-2">
                      <span class="font-mono font-semibold">{{ r.codigo }}</span> · {{ r.fecha | date: 'dd/MM/yyyy' }} · {{ r.almacen }} · {{ r.recibidoPor }}
                      <span class="block text-muted">
                        @for (l of r.lineas; track $index) {
                          {{ l.articuloCodigo }}: {{ l.cantidad | number: '1.0-4' }}@if (l.lote) { (lote {{ l.lote }}@if (l.fechaVencimiento) {, vence {{ l.fechaVencimiento | date: 'dd/MM/yyyy' }}})}{{ $last ? '' : ' · ' }}
                        }
                      </span>
                    </li>
                  }
                </ul>
              </div>
            }
            <div class="flex flex-wrap justify-end gap-2 pt-3 border-t border-line">
              <button type="button" (click)="descargar(o)" class="px-3.5 py-2 text-xs font-semibold text-ink border border-line hover:bg-slate-50 rounded-lg cursor-pointer">
                <i class="pi pi-file-pdf text-xs"></i> Descargar PDF</button>
              @if (puedeCrear() && (o.estado === 'BORRADOR' || o.estado === 'RECHAZADA' || o.estado === 'POR_APROBAR' || (o.estado === 'APROBADA' && !hayRecepciones()))) {
                <button type="button" (click)="vista.set('cancelar')" class="px-3.5 py-2 text-xs font-semibold text-red-700 hover:bg-red-50 border border-red-200 rounded-lg cursor-pointer">Cancelar orden</button>
              }
              @if (puedeCrear() && (o.estado === 'BORRADOR' || o.estado === 'RECHAZADA')) {
                <button type="button" (click)="editar.emit(o)" class="px-3.5 py-2 text-xs font-semibold text-ink border border-line hover:bg-slate-50 rounded-lg cursor-pointer">Corregir</button>
                <button type="button" (click)="enviar(o)" [disabled]="ocupado()" class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer disabled:opacity-60">Enviar a aprobar</button>
              }
              @if (puedeAprobar() && o.estado === 'POR_APROBAR') {
                <button type="button" (click)="vista.set('rechazar')" class="px-3.5 py-2 text-xs font-semibold text-red-700 hover:bg-red-50 border border-red-200 rounded-lg cursor-pointer">Rechazar</button>
                <button type="button" (click)="aprobar(o)" [disabled]="ocupado()" class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer disabled:opacity-60">Aprobar</button>
              }
              @if (puedeRecibir() && (o.estado === 'APROBADA' || o.estado === 'PARCIAL')) {
                <button type="button" (click)="prepararRecepcion(o)" class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer">Recibir</button>
              }
            </div>
          }

          @if (vista() === 'rechazar' || vista() === 'cancelar') {
            <p class="text-xs text-ink">
              {{ vista() === 'rechazar' ? 'La orden vuelve a quien la armó para que la corrija y la envíe de nuevo.' : 'La orden queda cancelada y no se recibe. Esto no se puede deshacer.' }}
            </p>
            <div>
              <label for="oc-motivo" class="block text-xs font-semibold text-ink mb-1">Motivo</label>
              <textarea id="oc-motivo" rows="2" maxlength="500" [ngModel]="motivo()" (ngModelChange)="motivo.set($event)"
                class="w-full px-3 py-2 bg-slate-50 border border-line rounded-lg text-xs text-ink"></textarea>
              @if (motivoTocado() && !motivo().trim()) { <p class="text-meta text-red-700 mt-1">Escribe el motivo.</p> }
            </div>
            <div class="flex justify-end gap-2 pt-3 border-t border-line">
              <button type="button" (click)="vista.set('detalle')" class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg cursor-pointer">Volver</button>
              <button type="button" (click)="confirmarMotivo(o)" [disabled]="ocupado()" class="px-3.5 py-2 text-xs font-semibold bg-red-600 hover:bg-red-700 text-white rounded-lg cursor-pointer disabled:opacity-60">
                {{ vista() === 'rechazar' ? 'Rechazar ' + o.codigo : 'Cancelar ' + o.codigo }}
              </button>
            </div>
          }

          @if (vista() === 'recibir') {
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div>
                <label for="rc-almacen" class="block text-xs font-semibold text-ink mb-1">Almacén que recibe</label>
                <p-select inputId="rc-almacen" [options]="opciones()?.almacenes ?? []" [ngModel]="almacenId()" (ngModelChange)="almacenId.set($event)"
                  optionLabel="nombre" optionValue="id" placeholder="Elige el almacén" class="w-full" appendTo="body" />
              </div>
              <div>
                <label for="rc-fecha" class="block text-xs font-semibold text-ink mb-1">Fecha de recepción</label>
                <input id="rc-fecha" type="date" [max]="hoy" [ngModel]="fecha()" (ngModelChange)="fecha.set($event)"
                  class="w-full h-9 px-3 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink" />
              </div>
            </div>
            <p class="text-meta text-muted">Viene con lo pendiente; corrige lo que llegó. Lote y vencimiento solo en los artículos que se controlan por lote.</p>
            <div class="rounded-xl border border-line overflow-hidden">
              <div class="overflow-x-auto">
                <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[660px]">
                  <thead><tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                    <th class="py-2 px-3">Artículo</th><th class="py-2 px-3 text-right">Pendiente</th><th class="py-2 px-3 w-36">Recibido</th>
                    <th class="py-2 px-3 w-32">Lote</th><th class="py-2 px-3 w-36">Vence</th>
                  </tr></thead>
                  <tbody class="divide-y divide-slate-100">
                    @for (l of recepcion(); track l.lineaId; let i = $index) {
                      <tr>
                        <td class="py-2 px-3 text-xs"><span class="font-mono font-semibold">{{ l.codigo }}</span><span class="block text-muted line-clamp-1">{{ l.descripcion }}</span></td>
                        <td class="py-2 px-3 text-xs text-right font-mono whitespace-nowrap">{{ l.pendiente | number: '1.0-4' }} {{ l.unidad }}</td>
                        <td class="py-2 px-3"><p-inputnumber [inputId]="'rc-cant-' + l.lineaId" [ngModel]="l.cantidad" (ngModelChange)="cambiar(i, 'cantidad', $event)"
                          [min]="0" [max]="l.pendiente" [maxFractionDigits]="4" locale="es-BO" size="small" inputStyleClass="w-28 text-right"
                          [ariaLabel]="'Cantidad recibida de ' + l.codigo" /></td>
                        @if (l.controlaLote) {
                          <td class="py-2 px-3"><input type="text" maxlength="60" [ngModel]="l.lote" (ngModelChange)="cambiar(i, 'lote', $event)"
                            [attr.aria-label]="'Lote de ' + l.codigo" placeholder="Obligatorio" class="w-28 h-8 px-2 bg-slate-50 border border-line rounded-lg text-xs uppercase" /></td>
                          <td class="py-2 px-3"><input type="date" [ngModel]="l.vence" (ngModelChange)="cambiar(i, 'vence', $event)"
                            [attr.aria-label]="'Vencimiento de ' + l.codigo" class="w-32 h-8 px-2 bg-slate-50 border border-line rounded-lg text-xs font-mono" /></td>
                        } @else {
                          <td colspan="2" class="py-2 px-3 text-meta text-muted">Sin control de lote</td>
                        }
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            </div>
            <div class="flex justify-end gap-2 pt-3 border-t border-line">
              <button type="button" (click)="vista.set('detalle')" class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg cursor-pointer">Volver</button>
              <button type="button" (click)="recibir(o)" [disabled]="ocupado() || !hayCantidad()"
                class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer disabled:opacity-60 disabled:cursor-not-allowed">
                {{ ocupado() ? 'Registrando…' : 'Registrar recepción' }}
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
export class OrdenCompraDetalleDialog {
  private readonly service = inject(OrdenesCompraService);
  private readonly auth = inject(AuthService);
  private readonly mensajes = inject(MessageService);

  readonly visible = input(false);
  readonly ordenId = input<number | null>(null);
  readonly opciones = input<OpcionesCompra | null>(null);
  readonly visibleChange = output<boolean>();
  readonly cambio = output<OrdenCompra>();
  readonly editar = output<OrdenCompra>();

  readonly hoy = hoyIso();
  readonly detalle = signal<DetalleOrdenCompra | null>(null);
  readonly errorCarga = signal<string | null>(null);
  readonly vista = signal<Vista>('detalle');
  readonly ocupado = signal(false);
  readonly motivo = signal('');
  readonly motivoTocado = signal(false);
  readonly recepcion = signal<LineaRecepcion[]>([]);
  readonly almacenId = signal<number | null>(null);
  readonly fecha = signal(hoyIso());

  readonly puedeCrear = computed(() => this.auth.hasPermission(Permissions.COMPRAS_CREAR));
  readonly puedeAprobar = computed(() => this.auth.hasPermission(Permissions.COMPRAS_APROBAR));
  readonly puedeRecibir = computed(() => this.auth.hasPermission(Permissions.COMPRAS_RECIBIR));
  readonly hayRecepciones = computed(() => (this.detalle()?.recepciones.length ?? 0) > 0);
  readonly hayCantidad = computed(() => this.recepcion().some((l) => l.cantidad > 0));
  readonly titulo = computed(() => {
    const o = this.detalle()?.orden;
    if (!o) return 'Orden de compra';
    return { detalle: `Orden ${o.codigo}`, rechazar: `Rechazar ${o.codigo}`, cancelar: `Cancelar ${o.codigo}`, recibir: `Recibir ${o.codigo}` }[this.vista()];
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

  etiqueta(o: OrdenCompra): string {
    return ESTADO_OC[o.estado].label;
  }

  clase(o: OrdenCompra): string {
    return ESTADO_OC[o.estado].clase;
  }

  alCerrar(v: boolean): void {
    if (!v) {
      this.vista.set('detalle');
      this.motivo.set('');
      this.motivoTocado.set(false);
    }
    this.visibleChange.emit(v);
  }

  private aplicar(o: OrdenCompra, resumen: string): void {
    this.detalle.update((d) => (d ? { ...d, orden: o } : d));
    this.vista.set('detalle');
    this.cambio.emit(o);
    this.mensajes.add({ severity: 'success', summary: resumen, detail: `${o.codigo} · ${o.proveedor}` });
  }

  private fallo(e: unknown, resumen: string): void {
    this.ocupado.set(false);
    this.mensajes.add({ severity: 'error', summary: resumen, detail: mensajeError(e, 'Inténtalo de nuevo.') });
  }

  enviar(o: OrdenCompra): void {
    this.ocupado.set(true);
    this.service.enviar(o.id).subscribe({
      next: (r) => {
        this.ocupado.set(false);
        this.aplicar(r, 'Enviada a aprobar');
      },
      error: (e) => this.fallo(e, 'No se envió'),
    });
  }

  aprobar(o: OrdenCompra): void {
    this.ocupado.set(true);
    this.service.aprobar(o.id).subscribe({
      next: (r) => {
        this.ocupado.set(false);
        this.aplicar(r, 'Orden aprobada');
      },
      error: (e) => this.fallo(e, 'No se aprobó'),
    });
  }

  confirmarMotivo(o: OrdenCompra): void {
    this.motivoTocado.set(true);
    const motivo = this.motivo().trim();
    if (!motivo) return;
    this.ocupado.set(true);
    const peticion = this.vista() === 'rechazar' ? this.service.rechazar(o.id, motivo) : this.service.cancelar(o.id, motivo);
    const resumen = this.vista() === 'rechazar' ? 'Orden rechazada' : 'Orden cancelada';
    peticion.subscribe({
      next: (r) => {
        this.ocupado.set(false);
        this.motivo.set('');
        this.motivoTocado.set(false);
        this.aplicar(r, resumen);
      },
      error: (e) => this.fallo(e, 'No se pudo'),
    });
  }

  prepararRecepcion(o: OrdenCompra): void {
    this.fecha.set(hoyIso());
    if (!this.almacenId()) this.almacenId.set(this.opciones()?.almacenes[0]?.id ?? null);
    this.recepcion.set(
      o.lineas
        .filter((l) => l.cantidadPendiente > 0)
        .map((l) => ({
          lineaId: l.id,
          codigo: l.articuloCodigo,
          descripcion: l.articuloDescripcion,
          unidad: l.unidad,
          pendiente: l.cantidadPendiente,
          cantidad: l.cantidadPendiente,
          controlaLote: l.controlaLote,
          lote: '',
          vence: '',
        })),
    );
    this.vista.set('recibir');
  }

  cambiar(i: number, campo: 'cantidad' | 'lote' | 'vence', valor: number | string | null): void {
    this.recepcion.update((ls) => ls.map((l, j) => (j === i ? { ...l, [campo]: campo === 'cantidad' ? (valor ?? 0) : (valor ?? '') } : l)));
  }

  recibir(o: OrdenCompra): void {
    const almacenId = this.almacenId();
    if (!almacenId) {
      this.mensajes.add({ severity: 'warn', summary: 'Falta el almacén', detail: 'Elige el almacén que recibe.' });
      return;
    }
    this.ocupado.set(true);
    this.service
      .recibir(o.id, {
        almacenId,
        fecha: this.fecha() || null,
        observaciones: null,
        lineas: this.recepcion()
          .filter((l) => l.cantidad > 0)
          .map((l) => ({ lineaId: l.lineaId, cantidad: l.cantidad, lote: l.lote.trim() || null, fechaVencimiento: l.vence || null })),
      })
      .subscribe({
        next: (d) => {
          this.ocupado.set(false);
          this.detalle.set(d);
          this.vista.set('detalle');
          this.cambio.emit(d.orden);
          this.mensajes.add({
            severity: 'success',
            summary: d.orden.estado === 'RECIBIDA' ? 'Orden recibida completa' : 'Recepción registrada',
            detail: `Entró al almacén con el origen ${d.orden.codigo}.`,
          });
        },
        error: (e) => this.fallo(e, 'No se registró la recepción'),
      });
  }

  descargar(o: OrdenCompra): void {
    this.service.pdf(o.id).subscribe({
      next: (archivo) => descargarArchivo(archivo, `${o.codigo}.pdf`),
      error: (e) => this.mensajes.add({ severity: 'error', summary: 'PDF', detail: mensajeError(e, 'No se pudo generar el PDF.') }),
    });
  }
}

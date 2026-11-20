import { CommonModule, DatePipe, DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormBuilder, FormGroup, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { SelectModule } from 'primeng/select';
import { TableModule } from 'primeng/table';
import { TooltipModule } from 'primeng/tooltip';
import { Almacen } from '@shared/models/almacen.model';
import { EstadoLote, LoteResponse, StockLoteResponse } from '@shared/models/lote.model';
import { SaldoInventario } from '@shared/models/saldos-inventario.model';
import { LoteService } from '../services/lote.service';

@Component({
  selector: 'app-lotes-dialog',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    ReactiveFormsModule,
    DialogModule,
    SelectModule,
    TableModule,
    InputNumberModule,
    TooltipModule,
    DecimalPipe,
    DatePipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog
      [visible]="visible()"
      (visibleChange)="onVisibleChange($event)"
      [modal]="true"
      [dismissableMask]="true"
      [closeOnEscape]="true"
      [draggable]="false"
      [resizable]="false"
      styleClass="w-full max-w-5xl mx-4 !rounded-2xl overflow-hidden shadow-2xl"
    >
      <!-- HEADER -->
      <ng-template #header>
        <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3 w-full pr-6">
          <div>
            <div class="flex items-center gap-2">
              <span class="px-2 py-0.5 rounded text-[11px] font-mono font-bold bg-indigo-50 text-indigo-700 border border-indigo-200">
                LOTES & VENCIMIENTOS
              </span>
              <h2 class="text-base font-bold text-ink tracking-tight">
                {{ itemSaldo()?.codigoArticulo }} — {{ itemSaldo()?.descripcionArticulo }}
              </h2>
            </div>
            <p class="text-xs text-muted mt-0.5">
              Gestión de trazabilidad, saldos por lote y regularizaciones (HU-14)
            </p>
          </div>

          <div class="flex items-center gap-2">
            @if (canCrear()) {
              @if (esArticuloHistoricoSinLotes()) {
                <button
                  type="button"
                  (click)="activarSeguimiento()"
                  [disabled]="cargando()"
                  class="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-700 rounded-lg shadow-xs cursor-pointer transition"
                >
                  <i class="pi pi-bolt text-xs"></i>
                  <span>Activar Lotes (UNBATCHED)</span>
                </button>
              } @else {
                <button
                  type="button"
                  (click)="abrirModalNuevoLote()"
                  class="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-white bg-brand hover:bg-brand-strong rounded-lg shadow-xs cursor-pointer transition"
                >
                  <i class="pi pi-plus text-xs"></i>
                  <span>Nuevo Lote</span>
                </button>
                <button
                  type="button"
                  (click)="abrirModalRegularizar()"
                  class="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-slate-700 bg-slate-100 hover:bg-slate-200 rounded-lg cursor-pointer transition"
                >
                  <i class="pi pi-arrows-h text-xs"></i>
                  <span>Regularizar</span>
                </button>
              }
            }
          </div>
        </div>
      </ng-template>

      <!-- CONTENIDO -->
      <div class="space-y-4 pt-1">
        <!-- MENSAJE INFORMATIVO O ERROR -->
        @if (mensajeExito()) {
          <div class="p-3 bg-emerald-50 border border-emerald-200 text-emerald-800 rounded-xl text-xs flex items-center justify-between">
            <div class="flex items-center gap-2">
              <i class="pi pi-check-circle text-emerald-600"></i>
              <span>{{ mensajeExito() }}</span>
            </div>
            <button (click)="mensajeExito.set(null)" class="text-emerald-500 hover:text-emerald-700">
              <i class="pi pi-times text-xs"></i>
            </button>
          </div>
        }
        @if (mensajeError()) {
          <div class="p-3 bg-red-50 border border-red-200 text-red-800 rounded-xl text-xs flex items-center justify-between">
            <div class="flex items-center gap-2">
              <i class="pi pi-exclamation-triangle text-red-600"></i>
              <span>{{ mensajeError() }}</span>
            </div>
            <button (click)="mensajeError.set(null)" class="text-red-500 hover:text-red-700">
              <i class="pi pi-times text-xs"></i>
            </button>
          </div>
        }

        <!-- TABLA DE LOTES -->
        <div class="border border-line rounded-xl overflow-hidden bg-white shadow-2xs">
          <div class="overflow-x-auto max-h-[400px]">
            <table class="w-full text-left border-collapse text-[0.8125rem]">
              <thead class="sticky top-0 z-10 bg-subtle border-b border-line text-[0.6875rem] font-semibold text-muted uppercase tracking-wider">
                <tr>
                  <th class="py-2.5 px-3 min-w-[120px]">Nº Lote</th>
                  <th class="py-2.5 px-3 w-28 text-center">Estado</th>
                  <th class="py-2.5 px-3 min-w-[110px]">Vencimiento</th>
                  <th class="py-2.5 px-3 min-w-[110px]">Fabricación</th>
                  <th class="py-2.5 px-3 min-w-[100px] text-right">Stock Total</th>
                  <th class="py-2.5 px-3 min-w-[140px]">Almacén / Saldo</th>
                  <th class="py-2.5 px-3 min-w-[80px] text-center">Acciones</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @if (cargando()) {
                  @for (i of [1, 2, 3]; track i) {
                    <tr class="h-10">
                      <td colspan="7" class="py-2.5 px-3 text-center text-xs text-slate-400">
                        Cargando lotes...
                      </td>
                    </tr>
                  }
                } @else if (lotes().length === 0) {
                  <tr>
                    <td colspan="7" class="py-12 px-4 text-center">
                      <div class="max-w-xs mx-auto flex flex-col items-center gap-1.5">
                        <i class="pi pi-tags text-slate-300 text-2xl"></i>
                        <p class="text-xs font-semibold text-slate-800">
                          No existen lotes registrados para este artículo
                        </p>
                        <p class="text-[11px] text-slate-500">
                          @if (esArticuloHistoricoSinLotes()) {
                            Puedes activar el seguimiento para migrar el inventario actual al lote UNBATCHED.
                          } @else {
                            Crea un lote nuevo para comenzar a recibir existencias trazables.
                          }
                        </p>
                      </div>
                    </td>
                  </tr>
                } @else {
                  @for (l of lotes(); track l.id) {
                    <tr class="hover:bg-slate-50/70 transition-colors">
                      <td class="py-2.5 px-3 font-mono font-bold text-xs text-indigo-700">
                        {{ l.numeroLote }}
                      </td>
                      <td class="py-2.5 px-3 text-center">
                        <span [ngClass]="getEstadoBadgeClass(l.estado)" class="inline-flex items-center px-2 py-0.5 rounded text-[10px] font-semibold border">
                          {{ l.estado }}
                        </span>
                      </td>
                      <td class="py-2.5 px-3 text-xs font-mono" [ngClass]="getVencimientoClass(l.fechaVencimiento)">
                        {{ (l.fechaVencimiento | date:'dd/MM/yyyy') || 'Sin vencimiento' }}
                      </td>
                      <td class="py-2.5 px-3 text-xs text-slate-500 font-mono">
                        {{ (l.fechaFabricacion | date:'dd/MM/yyyy') || '—' }}
                      </td>
                      <td class="py-2.5 px-3 text-right font-mono font-bold text-xs text-slate-900">
                        {{ l.stockTotal | number:'1.2-2' }}
                      </td>
                      <td class="py-2.5 px-3 text-xs text-slate-600">
                        @for (sl of getSaldosPorLote(l.id); track sl.idStockLote) {
                          <div class="text-[11px]">
                            <span class="font-medium text-slate-800">{{ sl.nombreAlmacen }}:</span>
                            <span class="font-mono ml-1">{{ sl.cantidadDisponible | number:'1.2-2' }}</span>
                          </div>
                        }
                      </td>
                      <td class="py-2.5 px-3 text-center">
                        @if (l.estado !== 'AGOTADO') {
                          <button
                            type="button"
                            (click)="abrirCambioEstado(l)"
                            pTooltip="Modificar estado (ej. Cuarentena)"
                            tooltipPosition="top"
                            class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-slate-500 hover:text-indigo-600 hover:bg-indigo-50 transition cursor-pointer"
                          >
                            <i class="pi pi-cog text-xs"></i>
                          </button>
                        }
                      </td>
                    </tr>
                  }
                }
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </p-dialog>

    <!-- MODAL HIJO: NUEVO LOTE -->
    <p-dialog
      [visible]="showNuevoLoteModal()"
      (visibleChange)="showNuevoLoteModal.set($event)"
      [modal]="true"
      [closeOnEscape]="true"
      styleClass="w-full max-w-md mx-4 !rounded-2xl shadow-xl"
      header="Crear Nuevo Lote"
    >
      <form [formGroup]="nuevoLoteForm" (ngSubmit)="guardarNuevoLote()" class="space-y-3 pt-2">
        <div class="space-y-1">
          <label for="nuevo-numero-lote" class="block text-xs font-semibold text-ink">Número de Lote <span class="text-red-500">*</span></label>
          <input
            id="nuevo-numero-lote"
            type="text"
            formControlName="numeroLote"
            placeholder="Ej. LOT-2026-001"
            class="w-full p-2 bg-slate-50 border border-line rounded-lg text-xs font-mono text-ink focus:outline-none focus:bg-white"
          />
        </div>
        <div class="grid grid-cols-2 gap-3">
          <div class="space-y-1">
            <label for="nuevo-fecha-fabricacion" class="block text-xs font-semibold text-ink">Fecha Fabricación</label>
            <input
              id="nuevo-fecha-fabricacion"
              type="date"
              formControlName="fechaFabricacion"
              class="w-full p-2 bg-slate-50 border border-line rounded-lg text-xs text-ink focus:outline-none focus:bg-white"
            />
          </div>
          <div class="space-y-1">
            <label for="nuevo-fecha-vencimiento" class="block text-xs font-semibold text-ink">Fecha Vencimiento</label>
            <input
              id="nuevo-fecha-vencimiento"
              type="date"
              formControlName="fechaVencimiento"
              class="w-full p-2 bg-slate-50 border border-line rounded-lg text-xs text-ink focus:outline-none focus:bg-white"
            />
          </div>
        </div>
        <div class="space-y-1">
          <label for="nuevo-lote-notas" class="block text-xs font-semibold text-ink">Notas</label>
          <textarea
            id="nuevo-lote-notas"
            formControlName="notas"
            rows="2"
            placeholder="Observaciones de recepción o calidad..."
            class="w-full p-2 bg-slate-50 border border-line rounded-lg text-xs text-ink focus:outline-none focus:bg-white resize-none"
          ></textarea>
        </div>
        <div class="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
          <button type="button" (click)="showNuevoLoteModal.set(false)" class="px-3 py-1.5 text-xs text-slate-600 hover:bg-slate-100 rounded-lg">
            Cancelar
          </button>
          <button type="submit" [disabled]="nuevoLoteForm.invalid || guardandoLote()" class="px-4 py-1.5 text-xs font-semibold text-white bg-brand hover:bg-brand-strong disabled:opacity-50 rounded-lg">
            Guardar Lote
          </button>
        </div>
      </form>
    </p-dialog>

    <!-- MODAL HIJO: REGULARIZAR / TRANSFERIR SALDO -->
    <p-dialog
      [visible]="showRegularizarModal()"
      (visibleChange)="showRegularizarModal.set($event)"
      [modal]="true"
      [closeOnEscape]="true"
      styleClass="w-full max-w-md mx-4 !rounded-2xl shadow-xl"
      header="Regularización de Lote (Reclasificación)"
    >
      <form [formGroup]="regularizarForm" (ngSubmit)="guardarRegularizacion()" class="space-y-3 pt-2">
        <div class="space-y-1">
          <label for="reg-id-almacen" class="block text-xs font-semibold text-ink">Almacén <span class="text-red-500">*</span></label>
          <p-select
            inputId="reg-id-almacen"
            formControlName="idAlmacen"
            [options]="almacenes()"
            optionLabel="nombre"
            optionValue="id"
            placeholder="Selecciona almacén..."
            styleClass="w-full text-xs"
          />
        </div>
        <div class="grid grid-cols-2 gap-3">
          <div class="space-y-1">
            <label for="reg-lote-origen" class="block text-xs font-semibold text-ink">Lote Origen <span class="text-red-500">*</span></label>
            <p-select
              inputId="reg-lote-origen"
              formControlName="idLoteOrigen"
              [options]="lotes()"
              optionLabel="numeroLote"
              optionValue="id"
              placeholder="Origen..."
              styleClass="w-full text-xs"
            />
          </div>
          <div class="space-y-1">
            <label for="reg-lote-destino" class="block text-xs font-semibold text-ink">Lote Destino <span class="text-red-500">*</span></label>
            <p-select
              inputId="reg-lote-destino"
              formControlName="idLoteDestino"
              [options]="lotes()"
              optionLabel="numeroLote"
              optionValue="id"
              placeholder="Destino..."
              styleClass="w-full text-xs"
            />
          </div>
        </div>
        <div class="space-y-1">
          <label for="reg-cantidad" class="block text-xs font-semibold text-ink">Cantidad a Transferir <span class="text-red-500">*</span></label>
          <p-inputnumber
            inputId="reg-cantidad"
            formControlName="cantidad"
            [min]="0.01"
            mode="decimal"
            styleClass="w-full"
            placeholder="0.00"
          />
        </div>
        <div class="space-y-1">
          <label for="reg-motivo" class="block text-xs font-semibold text-ink">Motivo <span class="text-red-500">*</span></label>
          <input
            id="reg-motivo"
            type="text"
            formControlName="motivo"
            placeholder="Ej. Reclasificación por análisis de laboratorio"
            class="w-full p-2 bg-slate-50 border border-line rounded-lg text-xs text-ink focus:outline-none focus:bg-white"
          />
        </div>
        <div class="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
          <button type="button" (click)="showRegularizarModal.set(false)" class="px-3 py-1.5 text-xs text-slate-600 hover:bg-slate-100 rounded-lg">
            Cancelar
          </button>
          <button type="submit" [disabled]="regularizarForm.invalid || guardandoLote()" class="px-4 py-1.5 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 rounded-lg">
            Transferir Saldo
          </button>
        </div>
      </form>
    </p-dialog>
  `,
})
export class LotesDialog {
  private readonly fb = inject(FormBuilder);
  private readonly loteService = inject(LoteService);

  readonly visible = input<boolean>(false);
  readonly itemSaldo = input<SaldoInventario | null>(null);
  readonly almacenes = input<Almacen[]>([]);
  readonly canCrear = input<boolean>(true);
  readonly visibleChange = output<boolean>();
  readonly loteActualizado = output<void>();

  readonly lotes = signal<LoteResponse[]>([]);
  readonly stockLotes = signal<StockLoteResponse[]>([]);
  readonly cargando = signal<boolean>(false);
  readonly guardandoLote = signal<boolean>(false);
  readonly mensajeExito = signal<string | null>(null);
  readonly mensajeError = signal<string | null>(null);

  readonly showNuevoLoteModal = signal<boolean>(false);
  readonly showRegularizarModal = signal<boolean>(false);

  readonly nuevoLoteForm: FormGroup = this.fb.group({
    numeroLote: ['', [Validators.required, Validators.maxLength(50)]],
    fechaFabricacion: [null],
    fechaVencimiento: [null],
    notas: [''],
  });

  readonly regularizarForm: FormGroup = this.fb.group({
    idAlmacen: [null, [Validators.required]],
    idLoteOrigen: [null, [Validators.required]],
    idLoteDestino: [null, [Validators.required]],
    cantidad: [null, [Validators.required, Validators.min(0.01)]],
    motivo: ['', [Validators.required]],
  });

  readonly esArticuloHistoricoSinLotes = computed(() => {
    return this.lotes().length === 0;
  });

  constructor() {
    effect(() => {
      const isVis = this.visible();
      const saldo = this.itemSaldo();
      if (isVis && saldo) {
        this.mensajeExito.set(null);
        this.mensajeError.set(null);
        this.cargarDatos(saldo.idArticulo);
      }
    });
  }

  cargarDatos(articuloId: number): void {
    this.cargando.set(true);
    this.loteService.listLotes(articuloId).subscribe({
      next: (resLotes) => {
        this.lotes.set(resLotes);
        this.loteService.listStockLotes(articuloId).subscribe({
          next: (resStock) => {
            this.stockLotes.set(resStock);
            this.cargando.set(false);
          },
          error: () => this.cargando.set(false),
        });
      },
      error: (err) => {
        this.cargando.set(false);
        this.mensajeError.set(err.error?.message || 'Error al cargar lotes');
      },
    });
  }

  getSaldosPorLote(idLote: number): StockLoteResponse[] {
    return this.stockLotes().filter((sl) => sl.idLote === idLote && sl.cantidadDisponible > 0);
  }

  getEstadoBadgeClass(estado: EstadoLote): string {
    switch (estado) {
      case 'ACTIVO':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'CUARENTENA':
        return 'bg-amber-50 text-amber-700 border-amber-200';
      case 'VENCIDO':
        return 'bg-red-50 text-red-700 border-red-200';
      case 'AGOTADO':
        return 'bg-slate-100 text-slate-500 border-slate-200';
      default:
        return 'bg-slate-50 text-slate-700 border-slate-200';
    }
  }

  getVencimientoClass(fecha?: string): string {
    if (!fecha) return 'text-slate-400';
    const d = new Date(fecha);
    const hoy = new Date();
    if (d < hoy) return 'text-red-600 font-bold';
    const diffDias = (d.getTime() - hoy.getTime()) / (1000 * 3600 * 24);
    if (diffDias < 30) return 'text-amber-600 font-semibold';
    return 'text-slate-700';
  }

  activarSeguimiento(): void {
    const s = this.itemSaldo();
    if (!s) return;
    this.cargando.set(true);
    this.loteService.activarSeguimientoLotes(s.idArticulo).subscribe({
      next: () => {
        this.mensajeExito.set('Seguimiento por lotes activado. Se creó el lote histórico UNBATCHED.');
        this.loteActualizado.emit();
        this.cargarDatos(s.idArticulo);
      },
      error: (err) => {
        this.cargando.set(false);
        this.mensajeError.set(err.error?.message || 'Error al activar seguimiento');
      },
    });
  }

  abrirModalNuevoLote(): void {
    this.nuevoLoteForm.reset();
    this.showNuevoLoteModal.set(true);
  }

  guardarNuevoLote(): void {
    const s = this.itemSaldo();
    if (!s || this.nuevoLoteForm.invalid) return;

    this.guardandoLote.set(true);
    const val = this.nuevoLoteForm.value;
    this.loteService
      .createLote({
        idArticulo: s.idArticulo,
        numeroLote: val.numeroLote.trim(),
        fechaFabricacion: val.fechaFabricacion || undefined,
        fechaVencimiento: val.fechaVencimiento || undefined,
        notas: val.notas || undefined,
      })
      .subscribe({
        next: () => {
          this.guardandoLote.set(false);
          this.showNuevoLoteModal.set(false);
          this.mensajeExito.set('Lote creado correctamente.');
          this.loteActualizado.emit();
          this.cargarDatos(s.idArticulo);
        },
        error: (err) => {
          this.guardandoLote.set(false);
          this.mensajeError.set(err.error?.message || 'Error al crear lote');
        },
      });
  }

  abrirModalRegularizar(): void {
    const s = this.itemSaldo();
    this.regularizarForm.reset({
      idAlmacen: s?.idAlmacen || null,
      idLoteOrigen: null,
      idLoteDestino: null,
      cantidad: null,
      motivo: '',
    });
    this.showRegularizarModal.set(true);
  }

  guardarRegularizacion(): void {
    const s = this.itemSaldo();
    if (!s || this.regularizarForm.invalid) return;

    const val = this.regularizarForm.value;
    if (val.idLoteOrigen === val.idLoteDestino) {
      this.mensajeError.set('El lote origen y destino deben ser distintos.');
      return;
    }

    this.guardandoLote.set(true);
    this.loteService
      .regularizarLote({
        idArticulo: s.idArticulo,
        idAlmacen: Number(val.idAlmacen),
        idLoteOrigen: Number(val.idLoteOrigen),
        idLoteDestino: Number(val.idLoteDestino),
        cantidad: Number(val.cantidad),
        motivo: val.motivo.trim(),
      })
      .subscribe({
        next: (resp) => {
          this.guardandoLote.set(false);
          this.showRegularizarModal.set(false);
          this.mensajeExito.set(`Regularización completada con éxito (${resp.cantidad} transferidas).`);
          this.loteActualizado.emit();
          this.cargarDatos(s.idArticulo);
        },
        error: (err) => {
          this.guardandoLote.set(false);
          this.mensajeError.set(err.error?.message || 'Error en regularización');
        },
      });
  }

  abrirCambioEstado(lote: LoteResponse): void {
    const nuevo = lote.estado === 'ACTIVO' ? 'CUARENTENA' : 'ACTIVO';
    if (!confirm(`¿Deseas cambiar el estado del lote ${lote.numeroLote} a ${nuevo}?`)) {
      return;
    }
    this.loteService
      .updateEstadoLote(lote.id, {
        nuevoEstado: nuevo,
        motivo: 'Cambio manual desde panel de lotes',
      })
      .subscribe({
        next: () => {
          this.mensajeExito.set(`Estado del lote ${lote.numeroLote} actualizado a ${nuevo}.`);
          this.loteActualizado.emit();
          if (this.itemSaldo()) {
            this.cargarDatos(this.itemSaldo()!.idArticulo);
          }
        },
        error: (err) => this.mensajeError.set(err.error?.message || 'Error al cambiar estado'),
      });
  }

  onVisibleChange(val: boolean): void {
    this.visibleChange.emit(val);
  }
}

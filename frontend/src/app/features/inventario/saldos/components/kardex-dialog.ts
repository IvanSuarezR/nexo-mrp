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
import { FormsModule } from '@angular/forms';
import { DatePickerModule } from 'primeng/datepicker';
import { DialogModule } from 'primeng/dialog';
import { SelectModule } from 'primeng/select';
import { TableModule } from 'primeng/table';
import { TooltipModule } from 'primeng/tooltip';
import { Almacen } from '@shared/models/almacen.model';
import {
  Movimiento,
  TipoMovimiento,
} from '@shared/models/movimiento.model';
import { MovimientosService } from '../services/movimientos.service';
import { SaldoInventario } from '@shared/models/saldos-inventario.model';
import { SaldosInventarioService } from '../services/saldos-inventario.service';

@Component({
  selector: 'app-kardex-dialog',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    DialogModule,
    DatePickerModule,
    SelectModule,
    TableModule,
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
      <!-- HEADER PERSONALIZADO -->
      <ng-template #header>
        <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3 w-full pr-6">
          <div>
            <div class="flex items-center gap-2">
              <span class="px-2 py-0.5 rounded text-[11px] font-mono font-bold bg-blue-50 text-blue-700 border border-blue-200">
                {{ itemSaldo()?.codigoArticulo || 'KARDEX' }}
              </span>
              <h2 class="text-base font-bold text-ink tracking-tight">
                {{ itemSaldo()?.descripcionArticulo || 'Historial de movimientos' }}
              </h2>
            </div>
            <p class="text-xs text-muted mt-0.5 flex items-center gap-1.5">
              <span>Almacén:</span>
              <strong class="text-slate-800">{{ nombreAlmacenActual() }}</strong>
            </p>
          </div>

          <!-- Chips de existencias actuales -->
          <div class="flex items-center gap-2">
            <span class="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
              <span class="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
              <span>Disp: {{ disponibleActual() | number:'1.2-2' }} {{ unidadMedida() }}</span>
            </span>
            <span class="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-semibold bg-amber-50 text-amber-700 border border-amber-200">
              <span class="w-1.5 h-1.5 rounded-full bg-amber-500"></span>
              <span>Res: {{ reservadoActual() | number:'1.2-2' }} {{ unidadMedida() }}</span>
            </span>
          </div>
        </div>
      </ng-template>

      <!-- CONTENIDO -->
      <div class="space-y-4 pt-1">
        
        <!-- BARRA DE FILTROS DEL KARDEX -->
        <div class="p-3 bg-slate-50 border border-line rounded-xl flex flex-col md:flex-row md:items-end justify-between gap-3">
          <div class="flex flex-col sm:flex-row items-stretch sm:items-end gap-2.5 flex-1">
            
            <!-- Selector de Rango de Fechas -->
            <div class="space-y-1 sm:w-64">
              <label class="block text-[11px] font-semibold text-ink" for="kardexRangoFechas">
                Rango de fechas
              </label>
              <p-datepicker
                inputId="kardexRangoFechas"
                [(ngModel)]="rangoFechas"
                selectionMode="range"
                [readonlyInput]="true"
                dateFormat="dd/mm/yy"
                [showIcon]="true"
                placeholder="Últimos 30 días"
                styleClass="w-full !h-8 text-xs flex items-center"
                size="small"
              />
            </div>

            <!-- Selector de Almacén (si se desea cambiar) -->
            <div class="space-y-1 sm:w-56">
              <label class="block text-[11px] font-semibold text-ink" for="kardexAlmacenSelect">
                Almacén
              </label>
              <p-select
                inputId="kardexAlmacenSelect"
                [ngModel]="selectedAlmacenId()"
                (ngModelChange)="onAlmacenChange($event)"
                [options]="almacenes()"
                optionLabel="nombre"
                optionValue="id"
                [filter]="true"
                placeholder="Todos los almacenes"
                styleClass="w-full !h-8 text-xs flex items-center"
                size="small"
              />
            </div>

            <!-- Botón Aplicar -->
            <button
              type="button"
              (click)="consultarKardex()"
              [disabled]="cargando()"
              class="h-8 px-3.5 bg-brand hover:bg-brand-strong text-white rounded-lg text-xs font-semibold shadow-xs transition-all cursor-pointer inline-flex items-center justify-center gap-1.5 shrink-0"
            >
              @if (cargando()) {
                <i class="pi pi-spinner animate-spin text-xs"></i>
              } @else {
                <i class="pi pi-filter text-xs"></i>
              }
              <span>Aplicar</span>
            </button>
          </div>

          <!-- Botón Exportar CSV -->
          <div class="flex items-center justify-end">
            <button
              type="button"
              (click)="exportarCsv()"
              [disabled]="movimientos().length === 0"
              class="h-8 px-3 bg-white hover:bg-slate-100 border border-line text-ink disabled:opacity-40 disabled:cursor-not-allowed rounded-lg text-xs font-semibold shadow-2xs transition-all cursor-pointer inline-flex items-center gap-1.5 shrink-0"
            >
              <i class="pi pi-download text-xs text-muted"></i>
              <span>Exportar CSV</span>
            </button>
          </div>
        </div>

        <!-- ERROR O ALERTA -->
        @if (error()) {
          <div class="p-2.5 bg-red-50 border border-red-200 text-red-700 rounded-lg text-xs flex items-center gap-2">
            <i class="pi pi-exclamation-circle text-red-600"></i>
            <span>{{ error() }}</span>
          </div>
        }

        <!-- TABLA CRONOLÓGICA DE MOVIMIENTOS -->
        <div class="border border-line rounded-xl overflow-hidden bg-white shadow-2xs">
          <div class="overflow-x-auto max-h-[380px]">
            <table class="w-full text-left border-collapse text-[0.8125rem]">
              <thead class="sticky top-0 z-10 bg-subtle border-b border-line text-[0.6875rem] font-semibold text-muted uppercase tracking-wider">
                <tr>
                  <th class="py-2.5 px-3 min-w-[130px]">Fecha y hora</th>
                  <th class="py-2.5 px-3 w-28 text-center">Tipo</th>
                  <th class="py-2.5 px-3 min-w-[110px]">Lote</th>
                  <th class="py-2.5 px-3 min-w-[100px]">Ubicación</th>
                  <th class="py-2.5 px-3 min-w-[110px] text-right">Cantidad</th>
                  <th class="py-2.5 px-3 min-w-[120px] text-right">Saldo acum.</th>
                  <th class="py-2.5 px-3 min-w-[180px]">Motivo</th>
                  <th class="py-2.5 px-3 min-w-[120px]">Usuario</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @if (cargando()) {
                  @for (i of [1, 2, 3, 4]; track i) {
                    <tr class="h-10">
                      <td colspan="8" class="py-2.5 px-3 text-center text-xs text-slate-400">
                        Cargando movimientos...
                      </td>
                    </tr>
                  }
                } @else if (movimientos().length === 0) {
                  <tr>
                    <td colspan="8" class="py-12 px-4 text-center">
                      <div class="max-w-xs mx-auto flex flex-col items-center gap-1.5">
                        <i class="pi pi-history text-slate-300 text-2xl"></i>
                        <p class="text-xs font-semibold text-slate-800">
                          No hay movimientos en el rango seleccionado
                        </p>
                        <p class="text-[11px] text-slate-500">
                          Prueba ampliando las fechas de búsqueda.
                        </p>
                      </div>
                    </td>
                  </tr>
                } @else {
                  @for (m of movimientos(); track m.id) {
                    <tr class="hover:bg-slate-50/70 transition-colors">
                      <!-- FECHA Y HORA -->
                      <td class="py-2 px-3 text-xs text-ink font-mono whitespace-nowrap">
                        {{ m.fecha | date:'dd/MM/yyyy HH:mm' }}
                      </td>

                      <!-- TIPO (Pill semántico) -->
                      <td class="py-2 px-3 text-center">
                        <span
                          class="inline-flex items-center px-2 py-0.5 rounded text-[10px] font-semibold border"
                          [ngClass]="getTipoBadgeClass(m.tipo)"
                        >
                          {{ getTipoLabel(m.tipo) }}
                        </span>
                      </td>

                      <!-- LOTE -->
                      <td class="py-2 px-3 text-xs">
                        @if (m.numeroLote) {
                          <span class="inline-flex items-center gap-1 font-mono font-medium text-indigo-700 bg-indigo-50/80 px-1.5 py-0.5 rounded border border-indigo-200">
                            <i class="pi pi-tag text-[9px]"></i>
                            <span>{{ m.numeroLote }}</span>
                          </span>
                        } @else {
                          <span class="text-slate-400 font-mono text-[11px]">—</span>
                        }
                      </td>

                      <!-- UBICACIÓN -->
                      <td class="py-2 px-3 text-xs text-slate-600">
                        {{ m.nombreUbicacion || '—' }}
                      </td>

                      <!-- CANTIDAD (+/-) -->
                      <td class="py-2 px-3 text-right font-mono text-xs font-semibold" [ngClass]="getCantidadClass(m.tipo)">
                        {{ getSignoCantidad(m.tipo) }}{{ m.cantidad | number:'1.2-2' }}
                      </td>

                      <!-- SALDO ACUMULADO -->
                      <td class="py-2 px-3 text-right font-mono text-xs font-bold text-slate-900">
                        {{ (m.saldoResultante ?? 0) | number:'1.2-2' }}
                        <span class="text-[10px] font-normal text-slate-400 ml-0.5">{{ m.unidadMedida || unidadMedida() }}</span>
                      </td>

                      <!-- MOTIVO -->
                      <td class="py-2 px-3 text-xs text-slate-700 max-w-xs" [title]="m.motivo">
                        @if (m.subtipo && m.subtipo !== 'ORDINARIO') {
                          <span class="mr-1 inline-flex items-center px-1.5 py-0.5 rounded text-[10px] font-semibold bg-rose-50 text-rose-700 border border-rose-200">
                            {{ m.subtipo }}
                          </span>
                        }
                        <span>{{ m.motivo }}</span>
                      </td>

                      <!-- USUARIO -->
                      <td class="py-2 px-3 text-[11px] text-slate-500 font-mono truncate max-w-[130px]" [title]="m.emailUsuario || ''">
                        {{ getUsuarioDisplay(m.emailUsuario) }}
                      </td>
                    </tr>
                  }
                }
              </tbody>
            </table>
          </div>
        </div>

        <!-- RESUMEN DE ENTRADAS, SALIDAS Y SALDO FINAL -->
        <div class="grid grid-cols-1 sm:grid-cols-3 gap-2.5 p-3 bg-slate-50 border border-line rounded-xl text-xs">
          <div class="flex items-center justify-between sm:flex-col sm:items-start p-2 bg-white rounded-lg border border-slate-200/60">
            <span class="text-muted text-[11px]">Total Entradas / Ajustes (+)</span>
            <span class="font-mono font-bold text-emerald-700 text-sm">
              +{{ totalEntradas() | number:'1.2-2' }} {{ unidadMedida() }}
            </span>
          </div>

          <div class="flex items-center justify-between sm:flex-col sm:items-start p-2 bg-white rounded-lg border border-slate-200/60">
            <span class="text-muted text-[11px]">Total Salidas / Ajustes (−)</span>
            <span class="font-mono font-bold text-red-700 text-sm">
              −{{ totalSalidas() | number:'1.2-2' }} {{ unidadMedida() }}
            </span>
          </div>

          <div class="flex items-center justify-between sm:flex-col sm:items-start p-2 bg-white rounded-lg border border-slate-200/60">
            <span class="text-muted text-[11px]">Saldo de la ventana</span>
            <span class="font-mono font-bold text-ink text-sm">
              {{ saldoFinalVentana() | number:'1.2-2' }} {{ unidadMedida() }}
            </span>
          </div>
        </div>

        <!-- PIE DEL DIALOG -->
        <div class="flex items-center justify-between pt-2 border-t border-slate-100">
          <button
            type="button"
            (click)="cerrar()"
            class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg transition-colors cursor-pointer"
          >
            Cerrar
          </button>

          @if (canCrear()) {
            <button
              type="button"
              (click)="onAbrirNuevoMovimiento()"
              class="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold text-white bg-brand hover:bg-brand-strong rounded-lg shadow-xs transition-all cursor-pointer"
            >
              <i class="pi pi-plus-circle text-xs"></i>
              <span>+ Registrar movimiento</span>
            </button>
          }
        </div>
      </div>
    </p-dialog>
  `,
})
export class KardexDialog {
  private readonly movimientosService = inject(MovimientosService);
  private readonly saldosService = inject(SaldosInventarioService);

  readonly visible = input<boolean>(false);
  readonly itemSaldo = input<SaldoInventario | null>(null);
  readonly almacenes = input<Almacen[]>([]);
  readonly canCrear = input<boolean>(false);

  readonly visibleChange = output<boolean>();
  readonly abrirRegistrarMovimiento = output<SaldoInventario>();

  readonly movimientos = signal<Movimiento[]>([]);
  readonly cargando = signal<boolean>(false);
  readonly error = signal<string | null>(null);

  readonly selectedAlmacenId = signal<number | null>(null);
  rangoFechas: (Date | null)[] = [];

  readonly disponibleActual = signal<number>(0);
  readonly reservadoActual = signal<number>(0);

  readonly nombreAlmacenActual = computed(() => {
    const s = this.itemSaldo();
    const almId = this.selectedAlmacenId();
    if (almId != null) {
      const alm = this.almacenes().find((a) => a.id === almId);
      return alm?.nombre || `Almacén #${almId}`;
    }
    return s?.nombreAlmacen || 'Todos los almacenes';
  });

  readonly unidadMedida = computed(() => {
    return this.itemSaldo()?.unidadMedida || 'un';
  });

  readonly totalEntradas = computed(() => {
    return this.movimientos()
      .filter((m) => m.tipo === 'ENTRADA' || m.tipo === 'AJUSTE_POSITIVO')
      .reduce((acc, m) => acc + (Number(m.cantidad) || 0), 0);
  });

  readonly totalSalidas = computed(() => {
    return this.movimientos()
      .filter((m) => m.tipo === 'SALIDA' || m.tipo === 'AJUSTE_NEGATIVO')
      .reduce((acc, m) => acc + (Number(m.cantidad) || 0), 0);
  });

  readonly saldoFinalVentana = computed(() => {
    const list = this.movimientos();
    if (list.length === 0) return this.disponibleActual();
    const ultimo = list[list.length - 1];
    return ultimo.saldoResultante ?? this.disponibleActual();
  });

  constructor() {
    effect(() => {
      const isVis = this.visible();
      const s = this.itemSaldo();

      if (isVis && s) {
        this.error.set(null);
        this.selectedAlmacenId.set(s.idAlmacen);
        this.disponibleActual.set(s.cantidadDisponible);
        this.reservadoActual.set(s.cantidadReservada);

        // Rango de fechas por defecto: últimos 30 días
        const hoy = new Date();
        const hace30Dias = new Date();
        hace30Dias.setDate(hoy.getDate() - 30);
        this.rangoFechas = [hace30Dias, hoy];

        this.consultarKardex();
      }
    });
  }

  onAlmacenChange(id: number | null): void {
    this.selectedAlmacenId.set(id);
  }

  consultarKardex(): void {
    const s = this.itemSaldo();
    if (!s) return;

    this.cargando.set(true);
    this.error.set(null);

    let desdeIso: string | undefined;
    let hastaIso: string | undefined;

    if (this.rangoFechas && this.rangoFechas.length > 0 && this.rangoFechas[0]) {
      const d = new Date(this.rangoFechas[0]);
      d.setHours(0, 0, 0, 0);
      desdeIso = d.toISOString();
    }

    if (this.rangoFechas && this.rangoFechas.length > 1 && this.rangoFechas[1]) {
      const h = new Date(this.rangoFechas[1]);
      h.setHours(23, 59, 59, 999);
      hastaIso = h.toISOString();
    }

    if (desdeIso && hastaIso && desdeIso > hastaIso) {
      this.error.set('La fecha inicial no puede ser posterior a la fecha final.');
      this.cargando.set(false);
      return;
    }

    const articuloId = s.idArticulo;
    const almacenId = this.selectedAlmacenId() ?? undefined;

    this.movimientosService
      .getMovimientos({
        articuloId,
        almacenId,
        desde: desdeIso,
        hasta: hastaIso,
      })
      .subscribe({
        next: (data) => {
          this.movimientos.set(data);
          this.cargando.set(false);
          // Actualizar stock actual
          this.consultarStockActual(articuloId, almacenId);
        },
        error: (err) => {
          console.error('Error al consultar Kardex:', err);
          this.error.set('No se pudo obtener el historial de movimientos.');
          this.cargando.set(false);
        },
      });
  }

  private consultarStockActual(articuloId: number, almacenId?: number): void {
    this.saldosService.getSaldos(articuloId, almacenId).subscribe({
      next: (saldos) => {
        if (saldos && saldos.length > 0) {
          const match = saldos.find((s) => s.idArticulo === articuloId && (!almacenId || s.idAlmacen === almacenId)) || saldos[0];
          this.disponibleActual.set(match.cantidadDisponible);
          this.reservadoActual.set(match.cantidadReservada);
        }
      },
    });
  }

  getTipoBadgeClass(tipo: TipoMovimiento): string {
    switch (tipo) {
      case 'ENTRADA':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'SALIDA':
        return 'bg-red-50 text-red-700 border-red-200';
      case 'AJUSTE_POSITIVO':
        return 'bg-blue-50 text-blue-700 border-blue-200';
      case 'AJUSTE_NEGATIVO':
        return 'bg-amber-50 text-amber-700 border-amber-200';
      default:
        return 'bg-slate-100 text-slate-700 border-slate-200';
    }
  }

  getTipoLabel(tipo: TipoMovimiento): string {
    switch (tipo) {
      case 'ENTRADA':
        return 'Entrada';
      case 'SALIDA':
        return 'Salida';
      case 'AJUSTE_POSITIVO':
        return 'Ajuste (+)';
      case 'AJUSTE_NEGATIVO':
        return 'Ajuste (−)';
      default:
        return tipo;
    }
  }

  getCantidadClass(tipo: TipoMovimiento): string {
    return tipo === 'ENTRADA' || tipo === 'AJUSTE_POSITIVO'
      ? 'text-emerald-700'
      : 'text-red-600';
  }

  getSignoCantidad(tipo: TipoMovimiento): string {
    return tipo === 'ENTRADA' || tipo === 'AJUSTE_POSITIVO' ? '+' : '−';
  }

  getUsuarioDisplay(email?: string): string {
    if (!email) return '—';
    const partes = email.split('@');
    return partes[0] || '—';
  }

  exportarCsv(): void {
    const list = this.movimientos();
    if (list.length === 0) return;

    const s = this.itemSaldo();
    const headers = ['ID', 'Fecha', 'Tipo', 'Ubicación', 'Cantidad', 'Saldo Resultante', 'Motivo', 'Usuario'];
    const rows = list.map((m) => [
      m.id,
      m.fecha,
      m.tipo,
      m.nombreUbicacion || '',
      m.cantidad,
      m.saldoResultante ?? '',
      `"${(m.motivo || '').replace(/"/g, '""')}"`,
      m.emailUsuario || '',
    ]);

    const csvContent = [headers.join(','), ...rows.map((r) => r.join(','))].join('\n');
    const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `kardex_${s?.codigoArticulo || 'articulo'}_${new Date().toISOString().slice(0, 10)}.csv`;
    link.click();
    URL.revokeObjectURL(url);
  }

  onAbrirNuevoMovimiento(): void {
    const s = this.itemSaldo();
    if (s) {
      this.abrirRegistrarMovimiento.emit(s);
    }
  }

  cerrar(): void {
    this.visibleChange.emit(false);
  }

  onVisibleChange(val: boolean): void {
    this.visibleChange.emit(val);
  }
}

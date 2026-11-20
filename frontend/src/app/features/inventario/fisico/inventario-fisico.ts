import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { environment } from '@env/environment';
import { mensajeError } from '@shared/utils/api';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { SelectModule } from 'primeng/select';

interface TomaResumen {
  id: number;
  codigo: string;
  almacenId: number;
  almacen: string;
  estado: 'ABIERTA' | 'APROBADA' | 'ANULADA';
  abiertaPor: string | null;
  aprobadaPor: string | null;
  fechaApertura: string;
  fechaCierre: string | null;
  articulos: number;
  contados: number;
}

interface LineaToma {
  id: number;
  articuloId: number;
  codigo: string;
  descripcion: string;
  unidad: string | null;
  cantidadSistema: number;
  cantidadHoy: number | null;
  cantidadContada: number | null;
  diferencia: number | null;
  contadoPor: string | null;
}

interface TomaDetalle extends Omit<TomaResumen, 'articulos' | 'contados'> {
  observaciones: string | null;
  lineas: LineaToma[];
}

const ESTADO: Record<TomaResumen['estado'], { label: string; clase: string }> = {
  ABIERTA: { label: 'Abierta', clase: 'bg-amber-50 text-amber-800 border-amber-200' },
  APROBADA: { label: 'Ajustada', clase: 'bg-emerald-50 text-emerald-700 border-emerald-200' },
  ANULADA: { label: 'Anulada', clase: 'bg-slate-100 text-slate-500 border-slate-200' },
};

/** HU-15: inventario físico. Abrir una toma por almacén, contar, revisar diferencias y aprobar el ajuste. */
@Component({
  selector: 'app-inventario-fisico-page',
  standalone: true,
  imports: [DatePipe, DecimalPipe, FormsModule, DialogModule, InputNumberModule, SelectModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-[calc(100vh-64px)] w-full bg-app-bg p-4 sm:p-5 lg:p-6 space-y-4">
      <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <div class="flex items-center gap-2">
            <h1 class="text-lg sm:text-xl font-bold text-ink tracking-tight">Inventario físico</h1>
            <span class="px-2 py-0.5 text-meta font-semibold rounded-full bg-slate-100 text-muted border border-slate-200 font-mono">{{ tomas().length }}</span>
          </div>
          <p class="text-xs text-muted mt-0.5">Cuenta lo que hay en el almacén y ajusta el sistema a lo contado, con aprobación.</p>
        </div>
        @if (puedeContar()) {
          <button type="button" (click)="abrirNueva()"
            class="inline-flex items-center gap-1.5 h-8 px-3.5 bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg text-xs font-semibold shadow-xs cursor-pointer self-start sm:self-auto">
            <i class="pi pi-plus text-xs"></i><span>Nueva toma</span>
          </button>
        }
      </div>

      @if (error(); as e) {
        <p role="alert" class="text-xs bg-red-50 border border-red-200 text-red-700 rounded-xl px-4 py-2.5">{{ e }}</p>
      }

      <div class="bg-white rounded-xl border border-line shadow-xs overflow-hidden">
        <div class="overflow-x-auto">
          <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[680px]">
            <thead>
              <tr class="border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider">
                <th class="py-2.5 px-3.5">Toma</th><th class="py-2.5 px-3.5">Almacén</th><th class="py-2.5 px-3.5 text-center">Contados</th>
                <th class="py-2.5 px-3.5">Abierta</th><th class="py-2.5 px-3.5">Cierre</th><th class="py-2.5 px-3.5 text-center">Estado</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              @for (t of tomas(); track t.id) {
                <tr tabindex="0" (click)="abrir(t.id)" (keydown.enter)="abrir(t.id)" class="hover:bg-slate-50/80 cursor-pointer focus:outline-none focus:bg-brand-soft">
                  <td class="py-2.5 px-3.5 text-xs font-mono font-semibold text-brand">{{ t.codigo }}</td>
                  <td class="py-2.5 px-3.5 text-xs text-ink">{{ t.almacen }}</td>
                  <td class="py-2.5 px-3.5 text-xs text-center font-mono">{{ t.contados }} de {{ t.articulos }}</td>
                  <td class="py-2.5 px-3.5 text-xs whitespace-nowrap">{{ t.fechaApertura | date: 'dd/MM/yyyy HH:mm' }}<span class="block text-meta text-muted">{{ t.abiertaPor }}</span></td>
                  <td class="py-2.5 px-3.5 text-xs whitespace-nowrap">{{ t.fechaCierre ? (t.fechaCierre | date: 'dd/MM/yyyy HH:mm') : '—' }}<span class="block text-meta text-muted">{{ t.aprobadaPor }}</span></td>
                  <td class="py-2.5 px-3.5 text-center"><span class="inline-flex px-2.5 py-0.5 rounded-full text-meta font-semibold border" [class]="estado(t.estado).clase">{{ estado(t.estado).label }}</span></td>
                </tr>
              } @empty {
                <tr><td colspan="6" class="py-12 text-center">
                  <i class="pi pi-clipboard text-2xl text-muted"></i>
                  <p class="text-sm font-semibold text-ink mt-2">{{ cargando() ? 'Cargando…' : 'Todavía no hay tomas de inventario' }}</p>
                  @if (!cargando() && puedeContar()) {
                    <button type="button" (click)="abrirNueva()" class="mt-3 text-xs font-semibold text-brand underline cursor-pointer">Abrir la primera toma</button>
                  }
                </td></tr>
              }
            </tbody>
          </table>
        </div>
      </div>

      <p-dialog [visible]="nuevaVisible()" (visibleChange)="nuevaVisible.set($event)" [modal]="true" [draggable]="false"
        [style]="{ width: '28rem', maxWidth: '95vw' }" header="Nueva toma de inventario">
        <div class="space-y-3 pt-1">
          <p class="text-xs text-muted">Se guarda el saldo actual de cada artículo del almacén para compararlo con lo que cuentes.</p>
          <div>
            <label for="ti-almacen" class="block text-xs font-semibold text-ink mb-1">Almacén</label>
            <p-select inputId="ti-almacen" [options]="almacenes()" [ngModel]="almacenId()" (ngModelChange)="almacenId.set($event)"
              optionLabel="nombre" optionValue="id" placeholder="Elige el almacén" class="w-full" appendTo="body" />
          </div>
          <div class="flex justify-end gap-2 pt-3 border-t border-line">
            <button type="button" (click)="nuevaVisible.set(false)" class="px-3.5 py-2 text-xs font-semibold text-muted hover:text-ink hover:bg-slate-100 rounded-lg cursor-pointer">Cancelar</button>
            <button type="button" (click)="crear()" [disabled]="!almacenId() || ocupado()"
              class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer disabled:opacity-60">Abrir toma</button>
          </div>
        </div>
      </p-dialog>

      <p-dialog [visible]="detalle() !== null" (visibleChange)="!$event && detalle.set(null)" [modal]="true" [draggable]="false"
        [style]="{ width: '60rem', maxWidth: '95vw' }" [header]="detalle() ? 'Toma ' + detalle()!.codigo + ' · ' + detalle()!.almacen : ''">
        @if (detalle(); as d) {
          <div class="space-y-3 pt-1">
            <div class="flex flex-wrap items-center gap-3 text-xs">
              <span class="inline-flex px-2.5 py-0.5 rounded-full text-meta font-semibold border" [class]="estado(d.estado).clase">{{ estado(d.estado).label }}</span>
              <span class="text-muted">{{ contados() }} de {{ d.lineas.length }} contados · {{ conDiferencia() }} con diferencia</span>
            </div>
            @if (d.estado === 'ABIERTA') {
              <p class="text-meta text-muted">
                El ajuste se calcula contra el saldo de hoy: si hubo movimientos desde que abriste la toma, la columna «Hoy» ya los
                incluye. Lo que no cuentes no se ajusta.
              </p>
            }
            <div class="rounded-xl border border-line overflow-hidden">
              <div class="overflow-auto max-h-[50vh]">
                <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[680px]">
                  <thead class="sticky top-0 bg-subtle">
                    <tr class="border-b border-line text-meta font-semibold text-muted uppercase tracking-wider">
                      <th class="py-2 px-3">Artículo</th><th class="py-2 px-3 text-right">Al abrir</th>
                      @if (d.estado === 'ABIERTA') { <th class="py-2 px-3 text-right">Hoy</th> }
                      <th class="py-2 px-3 text-right w-40">Contado</th><th class="py-2 px-3 text-right">Diferencia</th>
                    </tr>
                  </thead>
                  <tbody class="divide-y divide-slate-100">
                    @for (l of d.lineas; track l.id; let i = $index) {
                      <tr>
                        <td class="py-2 px-3 text-xs"><span class="font-mono font-semibold">{{ l.codigo }}</span><span class="block text-muted line-clamp-1">{{ l.descripcion }}</span></td>
                        <td class="py-2 px-3 text-xs text-right font-mono">{{ l.cantidadSistema | number: '1.0-4' }}</td>
                        @if (d.estado === 'ABIERTA') { <td class="py-2 px-3 text-xs text-right font-mono">{{ l.cantidadHoy | number: '1.0-4' }}</td> }
                        <td class="py-2 px-3 text-right">
                          @if (d.estado === 'ABIERTA' && puedeContar()) {
                            <p-inputnumber [inputId]="'conteo-' + l.id" [ngModel]="conteos()[l.id] ?? null" (ngModelChange)="contar(l.id, $event)"
                              [min]="0" [maxFractionDigits]="4" locale="es-BO" size="small" inputStyleClass="w-28 text-right"
                              [ariaLabel]="'Cantidad contada de ' + l.codigo" />
                          } @else {
                            <span class="text-xs font-mono">{{ l.cantidadContada === null ? '—' : (l.cantidadContada | number: '1.0-4') }}</span>
                          }
                        </td>
                        <td class="py-2 px-3 text-xs text-right font-mono font-semibold whitespace-nowrap"
                          [class.text-red-700]="(diferencia(l) ?? 0) < 0" [class.text-emerald-700]="(diferencia(l) ?? 0) > 0">
                          {{ diferencia(l) === null ? '—' : ((diferencia(l)! > 0 ? '+' : '') + (diferencia(l) | number: '1.0-4')) }} {{ diferencia(l) === null ? '' : l.unidad }}
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            </div>
            @if (d.estado === 'ABIERTA') {
              <div class="flex flex-wrap justify-end gap-2 pt-3 border-t border-line">
                <button type="button" (click)="anular(d)" [disabled]="ocupado()" class="px-3.5 py-2 text-xs font-semibold text-red-700 hover:bg-red-50 border border-red-200 rounded-lg cursor-pointer">Anular toma</button>
                @if (puedeContar()) {
                  <button type="button" (click)="guardarConteo(d)" [disabled]="ocupado() || !hayCambios()"
                    class="px-3.5 py-2 text-xs font-semibold text-ink border border-line hover:bg-slate-50 rounded-lg cursor-pointer disabled:opacity-60">Guardar conteo</button>
                }
                @if (puedeAjustar()) {
                  <button type="button" (click)="aprobar(d)" [disabled]="ocupado() || !contados()"
                    class="px-3.5 py-2 text-xs font-semibold bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg cursor-pointer disabled:opacity-60">Aprobar ajuste</button>
                }
              </div>
            }
          </div>
        }
      </p-dialog>
    </div>
  `,
})
export class InventarioFisicoPage implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly mensajes = inject(MessageService);
  private readonly url = `${environment.apiUrl}/api/inventario-fisico`;

  readonly tomas = signal<TomaResumen[]>([]);
  readonly cargando = signal(false);
  readonly error = signal<string | null>(null);
  readonly almacenes = signal<{ id: number; nombre: string }[]>([]);
  readonly nuevaVisible = signal(false);
  readonly almacenId = signal<number | null>(null);
  readonly detalle = signal<TomaDetalle | null>(null);
  readonly conteos = signal<Record<number, number | null>>({});
  readonly cambiados = signal<Set<number>>(new Set());
  readonly ocupado = signal(false);

  readonly puedeContar = computed(() => this.auth.hasPermission(Permissions.INVENTARIO_CREAR));
  readonly puedeAjustar = computed(() => this.auth.hasPermission(Permissions.INVENTARIO_AJUSTAR));
  readonly hayCambios = computed(() => this.cambiados().size > 0);
  readonly contados = computed(() => (this.detalle()?.lineas ?? []).filter((l) => this.contado(l) !== null).length);
  readonly conDiferencia = computed(() => (this.detalle()?.lineas ?? []).filter((l) => (this.diferencia(l) ?? 0) !== 0).length);

  ngOnInit(): void {
    this.cargar();
    this.http.get<{ id: number; nombre: string; activo: boolean }[]>(`${environment.apiUrl}/api/almacenes`).subscribe({
      next: (a) => this.almacenes.set(a.filter((x) => x.activo)),
      error: () => this.almacenes.set([]),
    });
  }

  cargar(): void {
    this.cargando.set(true);
    this.http.get<TomaResumen[]>(this.url).subscribe({
      next: (t) => {
        this.tomas.set(t);
        this.cargando.set(false);
      },
      error: (e) => {
        this.error.set(mensajeError(e, 'No se pudieron cargar las tomas.'));
        this.cargando.set(false);
      },
    });
  }

  estado(e: TomaResumen['estado']) {
    return ESTADO[e];
  }

  abrirNueva(): void {
    this.almacenId.set(this.almacenes()[0]?.id ?? null);
    this.nuevaVisible.set(true);
  }

  crear(): void {
    this.ocupado.set(true);
    this.http.post<TomaDetalle>(this.url, { almacenId: this.almacenId() }).subscribe({
      next: (d) => {
        this.ocupado.set(false);
        this.nuevaVisible.set(false);
        this.mostrar(d);
        this.cargar();
        this.mensajes.add({ severity: 'success', summary: 'Toma abierta', detail: `${d.codigo}: ${d.lineas.length} artículos para contar.` });
      },
      error: (e) => this.fallo(e, 'No se abrió la toma'),
    });
  }

  abrir(id: number): void {
    this.http.get<TomaDetalle>(`${this.url}/${id}`).subscribe({
      next: (d) => this.mostrar(d),
      error: (e) => this.fallo(e, 'No se pudo abrir'),
    });
  }

  private mostrar(d: TomaDetalle): void {
    const conteos: Record<number, number | null> = {};
    d.lineas.forEach((l) => (conteos[l.id] = l.cantidadContada));
    this.conteos.set(conteos);
    this.cambiados.set(new Set());
    this.detalle.set(d);
  }

  contar(lineaId: number, valor: number | null): void {
    this.conteos.update((c) => ({ ...c, [lineaId]: valor }));
    this.cambiados.update((s) => new Set(s).add(lineaId));
  }

  contado(l: LineaToma): number | null {
    const c = this.conteos()[l.id];
    return c === undefined ? l.cantidadContada : c;
  }

  diferencia(l: LineaToma): number | null {
    const c = this.contado(l);
    if (c === null || c === undefined) return null;
    return Math.round((c - (l.cantidadHoy ?? l.cantidadSistema)) * 10000) / 10000;
  }

  guardarConteo(d: TomaDetalle, luego?: () => void): void {
    const cuerpo = [...this.cambiados()].map((id) => ({ lineaId: id, cantidadContada: this.conteos()[id] ?? null }));
    if (!cuerpo.length) {
      luego?.();
      return;
    }
    this.ocupado.set(true);
    this.http.put<TomaDetalle>(`${this.url}/${d.id}/conteos`, cuerpo).subscribe({
      next: (r) => {
        this.ocupado.set(false);
        this.mostrar(r);
        this.cargar();
        if (luego) luego();
        else this.mensajes.add({ severity: 'success', summary: 'Conteo guardado', detail: `${cuerpo.length} artículos.` });
      },
      error: (e) => this.fallo(e, 'No se guardó el conteo'),
    });
  }

  aprobar(d: TomaDetalle): void {
    this.guardarConteo(d, () => {
      this.ocupado.set(true);
      this.http.post<TomaDetalle>(`${this.url}/${d.id}/aprobar`, {}).subscribe({
        next: (r) => {
          this.ocupado.set(false);
          this.mostrar(r);
          this.cargar();
          this.mensajes.add({ severity: 'success', summary: 'Ajuste aprobado', detail: `El stock de ${r.almacen} quedó igual a lo contado.` });
        },
        error: (e) => this.fallo(e, 'No se aprobó'),
      });
    });
  }

  anular(d: TomaDetalle): void {
    this.ocupado.set(true);
    this.http.post<TomaDetalle>(`${this.url}/${d.id}/anular`, {}).subscribe({
      next: (r) => {
        this.ocupado.set(false);
        this.mostrar(r);
        this.cargar();
        this.mensajes.add({ severity: 'success', summary: 'Toma anulada', detail: `${r.codigo}: no se ajustó nada.` });
      },
      error: (e) => this.fallo(e, 'No se anuló'),
    });
  }

  private fallo(e: unknown, resumen: string): void {
    this.ocupado.set(false);
    this.mensajes.add({ severity: 'error', summary: resumen, detail: mensajeError(e, 'Inténtalo de nuevo.') });
  }
}

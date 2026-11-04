import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { PaginatorModule, PaginatorState } from 'primeng/paginator';
import { SelectModule } from 'primeng/select';
import { BitacoraTabla, claseOperacionBitacora } from '@shared/components/bitacora-tabla/bitacora-tabla';
import {
  CajaNegraBitacora,
  EstadoCajaNegra,
  FiltroBitacora,
  OPERACIONES_BITACORA,
  RegistroBitacora,
  VerificacionBitacora,
  etiquetaOperacionBitacora,
} from '@shared/models/bitacora.models';
import { BitacoraPaseStore } from '../../data/bitacora-pase.store';
import { SaasApiService } from '../../data/saas-api.service';

const FILTRO_VACIO: FiltroBitacora = { usuario: '', operacion: '', ip: '', resultado: '', desde: '', hasta: '' };

/**
 * Bitácora de una cadena para el Super Admin: la de la plataforma (idEmpresa null) o la de una
 * empresa, que se abre con la clave de la bitácora. La pestaña Caja negra compara la base de datos
 * con la copia cifrada en archivos.
 */
@Component({
  selector: 'app-bitacora-visor',
  standalone: true,
  imports: [DatePipe, DecimalPipe, FormsModule, PaginatorModule, SelectModule, BitacoraTabla],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (necesitaClave()) {
      <section class="rounded-xl border border-line bg-card p-5 shadow-xs" aria-labelledby="clave-titulo">
        <div class="flex items-start gap-3">
          <span class="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-brand-soft text-brand">
            <i class="pi pi-lock" aria-hidden="true"></i>
          </span>
          <div class="min-w-0">
            <h3 id="clave-titulo" class="text-base font-bold text-ink">Bitácora cerrada</h3>
            <p class="mt-0.5 text-sm text-muted">
              {{ pestana() === 'caja' && idEmpresa() === null
                ? 'La caja negra de la plataforma se lee con la clave de la bitácora.'
                : 'Las bitácoras de las empresas se abren con la clave de la bitácora.' }}
              Es la misma clave que cifra la copia de la bitácora en archivos.
            </p>
          </div>
        </div>
        <form (ngSubmit)="abrir()" class="mt-4 flex flex-col gap-3 sm:flex-row sm:items-end">
          <label class="flex flex-1 flex-col gap-1 text-meta font-semibold text-ink">
            Clave de la bitácora
            <input
              type="password"
              name="clave"
              autocomplete="off"
              spellcheck="false"
              [(ngModel)]="clave"
              (ngModelChange)="errorClave.set(null)"
              (blur)="!clave.trim() && errorClave.set('Escribe la clave de la bitácora para abrirla.')"
              class="h-10 rounded-lg border bg-card px-3 font-mono text-sm text-ink outline-none focus:border-brand"
              [class]="errorClave() ? 'border-danger' : 'border-line'"
              [attr.aria-invalid]="!!errorClave() || null"
              [attr.aria-describedby]="errorClave() ? 'clave-error' : null"
            />
          </label>
          <button type="submit" [disabled]="abriendo()"
            class="inline-flex h-10 items-center justify-center gap-1.5 rounded-lg bg-brand px-4 text-sm font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong disabled:opacity-50">
            <i class="pi text-meta" [class.pi-unlock]="!abriendo()" [class.pi-spin]="abriendo()" [class.pi-spinner]="abriendo()" aria-hidden="true"></i>
            {{ abriendo() ? 'Abriendo…' : 'Abrir bitácoras' }}
          </button>
        </form>
        @if (errorClave(); as mensaje) {
          <p id="clave-error" role="alert" class="mt-2 text-meta font-semibold text-danger">{{ mensaje }}</p>
        }
        <p class="mt-3 text-meta text-muted">
          La apertura dura 30 minutos, solo en esta pestaña, y queda registrada en la bitácora de la plataforma.
        </p>
      </section>
    } @else {
      <div class="space-y-4">
        <!-- Pestañas y acciones -->
        <div class="flex flex-wrap items-center justify-between gap-3">
          <div class="inline-flex rounded-lg border border-line bg-subtle p-1" role="tablist" aria-label="Vista de la bitácora">
            <button type="button" role="tab" [attr.aria-selected]="pestana() === 'registros'" (click)="cambiarPestana('registros')"
              class="rounded-md px-3 py-1.5 text-meta font-semibold"
              [class]="pestana() === 'registros' ? 'bg-card text-ink shadow-xs' : 'text-muted hover:text-ink'">
              Registros
            </button>
            <button type="button" role="tab" [attr.aria-selected]="pestana() === 'caja'" (click)="cambiarPestana('caja')"
              class="rounded-md px-3 py-1.5 text-meta font-semibold"
              [class]="pestana() === 'caja' ? 'bg-card text-ink shadow-xs' : 'text-muted hover:text-ink'">
              Caja negra
            </button>
          </div>
          <div class="flex flex-wrap items-center gap-2">
            @if (pase.abierta() && pase.venceEn(); as vence) {
              <span class="inline-flex items-center gap-1.5 rounded-lg border border-emerald-200 bg-emerald-50 px-2.5 py-1 text-meta font-semibold text-emerald-700">
                <i class="pi pi-unlock text-meta" aria-hidden="true"></i>Abierta hasta las {{ vence | date: 'HH:mm' }}
              </span>
              <button type="button" (click)="cerrarConClave()"
                class="inline-flex h-8 items-center gap-1.5 rounded-lg border border-line bg-card px-3 text-meta font-semibold text-ink hover:bg-subtle">
                <i class="pi pi-lock text-meta" aria-hidden="true"></i>Cerrar
              </button>
            }
            @if (pestana() === 'registros') {
              <button type="button" (click)="verificar()" [disabled]="verificando()"
                class="inline-flex h-8 items-center gap-1.5 rounded-lg bg-brand px-3.5 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong disabled:opacity-60">
                <i class="pi pi-shield text-meta motion-reduce:animate-none" [class.animate-pulse]="verificando()" aria-hidden="true"></i>
                {{ verificando() ? 'Verificando…' : 'Verificar integridad' }}
              </button>
            } @else {
              <button type="button" (click)="cargarCajaNegra()" [disabled]="cargandoCaja()"
                class="inline-flex h-8 items-center gap-1.5 rounded-lg bg-brand px-3.5 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong disabled:opacity-60">
                <i class="pi pi-refresh text-meta" [class.pi-spin]="cargandoCaja()" aria-hidden="true"></i>
                {{ cargandoCaja() ? 'Comparando…' : 'Comparar de nuevo' }}
              </button>
            }
          </div>
        </div>

        @if (error(); as mensaje) {
          <div role="alert" class="flex items-center justify-between gap-3 rounded-xl border border-rose-200 bg-rose-50 p-3 text-meta text-rose-700">
            <span>{{ mensaje }}</span>
            <button type="button" (click)="recargar()" class="font-semibold underline">Reintentar</button>
          </div>
        }

        @if (pestana() === 'registros') {
          @if (verificacion(); as v) {
            <div role="status" class="flex items-start gap-3 rounded-xl border p-3.5 text-meta"
              [class]="v.integra ? 'border-emerald-200 bg-emerald-50 text-emerald-800' : 'border-rose-200 bg-rose-50 text-rose-800'">
              <i class="pi mt-0.5" [class.pi-check-circle]="v.integra" [class.pi-exclamation-triangle]="!v.integra" aria-hidden="true"></i>
              <div>
                <p class="font-semibold">
                  {{ v.integra ? 'Cadena íntegra' : 'Se detectó una alteración' }} · {{ v.registrosVerificados }} registros revisados
                </p>
                <p class="mt-0.5">{{ v.detalle }}</p>
                @if (v.registroRoto) {
                  <p class="mt-0.5 font-mono">Primer registro afectado: #{{ v.registroRoto }}</p>
                }
              </div>
            </div>
          }

          <form (ngSubmit)="buscar()" class="grid grid-cols-1 items-end gap-3 rounded-xl border border-line bg-card p-3 shadow-xs sm:grid-cols-2 lg:grid-cols-6 sm:p-4">
            <label class="flex flex-col gap-1 text-meta font-semibold text-muted lg:col-span-2">
              Usuario
              <input name="usuario" [(ngModel)]="filtro.usuario" placeholder="Correo o parte de él"
                class="h-9 rounded-lg border border-line bg-card px-3 text-meta text-ink outline-none focus:border-brand" />
            </label>
            <div class="flex flex-col gap-1 text-meta font-semibold text-muted">
              <label for="visor-operacion">Operación</label>
              <p-select inputId="visor-operacion" name="operacion" [options]="operaciones" optionLabel="label" optionValue="value"
                [(ngModel)]="filtro.operacion" class="w-full text-meta" appendTo="body" />
            </div>
            <div class="flex flex-col gap-1 text-meta font-semibold text-muted">
              <label for="visor-resultado">Resultado</label>
              <p-select inputId="visor-resultado" name="resultado" [options]="resultados" optionLabel="label" optionValue="value"
                [(ngModel)]="filtro.resultado" class="w-full text-meta" appendTo="body" />
            </div>
            <label class="flex flex-col gap-1 text-meta font-semibold text-muted">
              Desde
              <input type="date" name="desde" [(ngModel)]="filtro.desde"
                class="h-9 rounded-lg border border-line bg-card px-3 text-meta text-ink outline-none focus:border-brand" />
            </label>
            <label class="flex flex-col gap-1 text-meta font-semibold text-muted">
              Hasta
              <input type="date" name="hasta" [(ngModel)]="filtro.hasta"
                class="h-9 rounded-lg border border-line bg-card px-3 text-meta text-ink outline-none focus:border-brand" />
            </label>
            <div class="flex gap-2 sm:col-span-2 lg:col-span-6 lg:justify-end">
              <button type="button" (click)="limpiar()"
                class="h-9 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-muted hover:bg-subtle">Limpiar</button>
              <button type="submit"
                class="h-9 rounded-lg bg-slate-900 px-3.5 text-meta font-semibold text-white hover:bg-slate-800">
                <i class="pi pi-search mr-1 text-meta" aria-hidden="true"></i>Buscar
              </button>
            </div>
          </form>

          <div class="overflow-hidden rounded-xl border border-line bg-card shadow-xs">
            <app-bitacora-tabla [registros]="registros()" [cargando]="cargando()" />
            <p-paginator [first]="pagina() * tamano()" [rows]="tamano()" [totalRecords]="total()"
              [rowsPerPageOptions]="[20, 50, 100]" (onPageChange)="cambiarPagina($event)" />
          </div>
        } @else {
          <p class="text-meta text-muted">
            NexoMRP descifra la copia de la bitácora (archivos que nunca se reescriben) y compara cada registro con la base
            de datos. Si alguien cambió o borró un registro en la base, aquí se ve el original.
          </p>
          @if (cargandoCaja() && !caja()) {
            <div class="rounded-xl border border-line bg-card p-10 text-center text-meta text-muted">
              <i class="pi pi-spin pi-spinner mr-1" aria-hidden="true"></i>Descifrando los archivos…
            </div>
          } @else if (caja(); as c) {
            <div class="grid grid-cols-2 gap-3 lg:grid-cols-4">
              <div class="rounded-xl border border-line bg-card p-3">
                <p class="text-meta text-muted">Coinciden</p>
                <p class="text-xl font-bold text-emerald-700">{{ c.coinciden | number }}</p>
              </div>
              <div class="rounded-xl border border-line bg-card p-3">
                <p class="text-meta text-muted">Diferentes</p>
                <p class="text-xl font-bold" [class]="c.diferentes ? 'text-danger' : 'text-ink'">{{ c.diferentes | number }}</p>
              </div>
              <div class="rounded-xl border border-line bg-card p-3">
                <p class="text-meta text-muted">Faltan en la base</p>
                <p class="text-xl font-bold" [class]="c.faltanEnBase ? 'text-danger' : 'text-ink'">{{ c.faltanEnBase | number }}</p>
              </div>
              <div class="rounded-xl border border-line bg-card p-3">
                <p class="text-meta text-muted">Archivos leídos</p>
                <p class="text-xl font-bold text-ink">{{ c.archivos.length | number }}</p>
              </div>
            </div>
            @if (c.diferentes || c.faltanEnBase || c.lineasIlegibles) {
              <div role="alert" class="flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 p-3 text-meta text-rose-800">
                <i class="pi pi-exclamation-triangle mt-0.5" aria-hidden="true"></i>
                <span>
                  La base de datos no coincide con la copia cifrada.
                  {{ c.lineasIlegibles ? c.lineasIlegibles + ' líneas de archivo no se pudieron descifrar (alteradas o de otra clave).' : '' }}
                  Revisa los registros marcados.
                </span>
              </div>
            } @else if (c.registros.length > 0) {
              <div role="status" class="flex items-center gap-2 rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-meta text-emerald-800">
                <i class="pi pi-check-circle" aria-hidden="true"></i>La base de datos coincide con la copia cifrada.
              </div>
            }
            <div class="overflow-hidden rounded-xl border border-line bg-card shadow-xs">
              <ul class="divide-y divide-line">
                @for (r of c.registros; track r.id + '-' + r.hash) {
                  <li class="flex flex-col gap-1 px-3.5 py-2.5 sm:flex-row sm:items-center sm:gap-3">
                    <span class="w-fit shrink-0 whitespace-nowrap rounded-md border px-2 py-0.5 text-meta font-semibold" [class]="claseEstado(r.estado)">
                      {{ etiquetaEstado(r.estado) }}
                    </span>
                    <span class="font-mono text-meta text-muted sm:w-36">{{ r.fecha | date: 'dd/MM/yyyy HH:mm:ss' }}</span>
                    <span class="min-w-0 flex-1 truncate text-meta text-ink">{{ r.usuario || 'Sin sesión' }}</span>
                    <span [class]="'w-fit shrink-0 whitespace-nowrap rounded-md border px-2 py-0.5 text-meta font-semibold ' + claseOperacion(r.operacion)">
                      {{ etiquetaOperacion(r.operacion ?? '') }}
                    </span>
                    <span class="truncate font-mono text-meta text-muted sm:max-w-[16rem]">#{{ r.id }} {{ r.metodo }} {{ r.ruta }}</span>
                  </li>
                } @empty {
                  <li class="py-10 text-center text-meta text-muted">
                    Todavía no hay archivos cifrados para esta bitácora: la copia se escribe cada pocos segundos.
                  </li>
                }
              </ul>
              @if (c.truncado) {
                <p class="border-t border-line px-3.5 py-2 text-meta text-muted">Se muestran los registros más recientes.</p>
              }
            </div>
          }
        }
      </div>
    }
  `,
})
export class BitacoraVisor {
  /** Empresa de la cadena; null para la bitácora de la plataforma. */
  readonly idEmpresa = input<number | null>(null);

  private readonly api = inject(SaasApiService);
  protected readonly pase = inject(BitacoraPaseStore);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly operaciones = [{ value: '', label: 'Todas las operaciones' }, ...OPERACIONES_BITACORA];
  protected readonly resultados = [
    { value: '', label: 'Todos los resultados' },
    { value: 'EXITO', label: 'Exitosos' },
    { value: 'ERROR', label: 'Con error o rechazados' },
  ];
  protected filtro: FiltroBitacora = { ...FILTRO_VACIO };
  protected clave = '';

  protected readonly pestana = signal<'registros' | 'caja'>('registros');
  protected readonly registros = signal<RegistroBitacora[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected readonly tamano = signal(20);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly verificando = signal(false);
  protected readonly verificacion = signal<VerificacionBitacora | null>(null);
  protected readonly abriendo = signal(false);
  protected readonly errorClave = signal<string | null>(null);
  protected readonly caja = signal<CajaNegraBitacora | null>(null);
  protected readonly cargandoCaja = signal(false);

  /** La plataforma muestra sus registros sin clave; la caja negra y las empresas la piden. */
  protected readonly necesitaClave = computed(
    () => !this.pase.abierta() && (this.idEmpresa() !== null || this.pestana() === 'caja'),
  );

  protected readonly etiquetaOperacion = etiquetaOperacionBitacora;
  protected readonly claseOperacion = claseOperacionBitacora;

  constructor() {
    effect(() => {
      this.idEmpresa();
      untracked(() => {
        this.filtro = { ...FILTRO_VACIO };
        this.pagina.set(0);
        this.verificacion.set(null);
        this.caja.set(null);
        this.error.set(null);
        this.recargar();
      });
    });
  }

  protected recargar(): void {
    if (this.necesitaClave()) return;
    if (this.pestana() === 'registros') {
      this.cargar();
    } else {
      this.cargarCajaNegra();
    }
  }

  protected cambiarPestana(pestana: 'registros' | 'caja'): void {
    this.pestana.set(pestana);
    this.error.set(null);
    if (!this.necesitaClave()) {
      if (pestana === 'caja' && !this.caja()) this.cargarCajaNegra();
      if (pestana === 'registros' && this.registros().length === 0) this.cargar();
    }
  }

  protected abrir(): void {
    const clave = this.clave.trim();
    if (this.abriendo()) return;
    if (!clave) {
      this.errorClave.set('Escribe la clave de la bitácora para abrirla.');
      return;
    }
    this.abriendo.set(true);
    this.errorClave.set(null);
    this.api
      .desbloquearBitacoras(clave)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (respuesta) => {
          this.pase.guardar(respuesta.pase, respuesta.venceEn);
          this.clave = '';
          this.abriendo.set(false);
          this.recargar();
        },
        error: (err: HttpErrorResponse) => {
          this.abriendo.set(false);
          this.errorClave.set(err.error?.message ?? 'No se pudo abrir la bitácora. Inténtalo de nuevo.');
        },
      });
  }

  protected cerrarConClave(): void {
    this.pase.cerrar();
    this.caja.set(null);
    if (this.idEmpresa() !== null) {
      this.registros.set([]);
    }
  }

  protected buscar(): void {
    this.pagina.set(0);
    this.cargar();
  }

  protected limpiar(): void {
    this.filtro = { ...FILTRO_VACIO };
    this.buscar();
  }

  protected cambiarPagina(evento: PaginatorState): void {
    this.pagina.set(evento.page ?? 0);
    this.tamano.set(evento.rows ?? 20);
    this.cargar();
  }

  protected verificar(): void {
    this.verificando.set(true);
    this.api
      .verificarBitacora(this.idEmpresa(), this.paseSiHaceFalta())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (resultado) => {
          this.verificacion.set(resultado);
          this.verificando.set(false);
        },
        error: (err: HttpErrorResponse) => {
          this.verificando.set(false);
          if (!this.paseVencido(err)) {
            this.error.set(err.error?.message ?? 'No se pudo verificar la bitácora.');
          }
        },
      });
  }

  protected cargarCajaNegra(): void {
    const pase = this.pase.pase();
    if (!pase) return;
    this.cargandoCaja.set(true);
    this.error.set(null);
    this.api
      .cajaNegra(this.idEmpresa(), pase)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (caja) => {
          this.caja.set(caja);
          this.cargandoCaja.set(false);
        },
        error: (err: HttpErrorResponse) => {
          this.cargandoCaja.set(false);
          if (!this.paseVencido(err)) {
            this.error.set(err.error?.message ?? 'No se pudo leer la caja negra.');
          }
        },
      });
  }

  protected etiquetaEstado(estado: EstadoCajaNegra): string {
    return estado === 'COINCIDE' ? 'Coincide' : estado === 'DIFERENTE' ? 'Diferente' : 'Falta en la base';
  }

  protected claseEstado(estado: EstadoCajaNegra): string {
    return estado === 'COINCIDE'
      ? 'border-emerald-200 bg-emerald-50 text-emerald-700'
      : 'border-rose-200 bg-rose-50 text-rose-700';
  }

  private cargar(): void {
    this.cargando.set(true);
    this.error.set(null);
    this.api
      .consultarBitacora(this.idEmpresa(), this.paseSiHaceFalta(), this.filtro, this.pagina(), this.tamano())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (pagina) => {
          this.registros.set(pagina.registros);
          this.total.set(pagina.total);
          this.cargando.set(false);
        },
        error: (err: HttpErrorResponse) => {
          this.cargando.set(false);
          if (!this.paseVencido(err)) {
            this.error.set(err.error?.message ?? 'No se pudo cargar la bitácora.');
          }
        },
      });
  }

  private paseSiHaceFalta(): string | null {
    return this.idEmpresa() === null ? null : this.pase.pase();
  }

  /** Si el servidor dice que la bitácora está cerrada (pase vencido), vuelve a pedir la clave. */
  private paseVencido(err: HttpErrorResponse): boolean {
    if (err.status === 403 && err.error?.code === 'BITACORA_BLOQUEADA') {
      this.pase.cerrar();
      this.errorClave.set('La apertura venció. Escribe la clave de nuevo.');
      return true;
    }
    return false;
  }
}

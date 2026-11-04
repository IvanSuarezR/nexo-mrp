import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { SaasApiService } from '../../data/saas-api.service';
import { MovimientoPago } from '../../data/saas.models';

const MOVIMIENTOS: Record<string, string> = {
  PAGO_TARJETA: 'Pago con tarjeta',
  PAGO_COMPROBANTE: 'Comprobante aprobado solo',
  APROBAR_PAGO: 'Pago aprobado',
  RECHAZAR_PAGO: 'Pago rechazado',
  APROBAR_UPGRADE: 'Cambio de plan aprobado',
  RECHAZAR_UPGRADE: 'Cambio de plan rechazado',
  AJUSTE_SUPER_ADMIN: 'Ajuste de la plataforma',
  ALTA_PLATAFORMA: 'Alta desde la consola',
};

/** Cobros y decisiones de pago de todas las empresas. Los comprobantes aprobados solos se revisan aquí. */
@Component({
  selector: 'app-pagos-plataforma',
  standalone: true,
  imports: [DatePipe, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="mx-auto max-w-7xl space-y-4">
      <header>
        <h1 class="text-lg font-bold tracking-tight text-ink sm:text-xl">Pagos</h1>
        <p class="mt-0.5 text-meta text-muted">
          La tarjeta se cobra y se activa sola. Un comprobante de QR o transferencia se activa solo si la aprobación automática está encendida en Ajustes;
          confírmalo con tu extracto y, si no aparece, suspende la empresa desde su ficha.
        </p>
      </header>

      @if (error()) {
        <div role="alert" class="flex items-center justify-between gap-3 rounded-xl border border-rose-200 bg-rose-50 p-3 text-meta text-rose-800">
          <span>No se pudieron cargar los pagos.</span>
          <button type="button" class="font-semibold underline" (click)="cargar()">Reintentar</button>
        </div>
      }

      <section class="overflow-hidden rounded-xl border border-line bg-card shadow-xs" aria-label="Movimientos de pago">
        <div class="flex flex-col gap-3 border-b border-line p-3 sm:flex-row sm:items-end sm:justify-between">
          <label class="flex flex-col gap-1 text-meta font-semibold text-muted sm:w-80">
            Buscar
            <input type="search" placeholder="Empresa o comprobante" [value]="busqueda()" (input)="buscar($event)"
              class="h-9 rounded-lg border border-line bg-card px-3 text-meta text-ink outline-none focus:border-brand" />
          </label>
          <label class="inline-flex items-center gap-2 text-meta font-semibold text-ink">
            <input type="checkbox" class="h-4 w-4" [checked]="soloPorRevisar()" (change)="soloPorRevisar.set(!soloPorRevisar())" />
            Solo comprobantes por revisar en el extracto
          </label>
        </div>
        <ul class="divide-y divide-line">
          @for (m of filtrados(); track m.id) {
            <li class="grid gap-1 px-4 py-3 md:grid-cols-[9rem_minmax(0,1.3fr)_13rem_minmax(0,2.2fr)] md:items-center md:gap-4">
              <p class="text-meta text-muted">{{ m.fecha | date: 'dd/MM/yyyy HH:mm' }}</p>
              <a [routerLink]="['/saas-admin/empresas', m.idEmpresa]" class="truncate text-sm font-semibold text-ink hover:text-brand">{{ m.empresa }}</a>
              <p><span class="inline-block whitespace-nowrap rounded-full border px-2 py-0.5 text-meta font-semibold" [class]="clase(m.accion)">{{ movimiento(m.accion) }}</span></p>
              <p class="text-meta text-muted">{{ detalle(m) }}</p>
            </li>
          } @empty {
            <li class="p-10 text-center text-meta text-muted">
              {{ cargando() ? 'Cargando pagos…' : busqueda() || soloPorRevisar() ? 'Ningún movimiento coincide.' : 'Todavía no hay movimientos de pago.' }}
            </li>
          }
        </ul>
      </section>
    </div>
  `,
})
export class PagosPlataforma implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly movimientos = signal<MovimientoPago[]>([]);
  protected readonly cargando = signal(false);
  protected readonly error = signal(false);
  protected readonly busqueda = signal('');
  protected readonly soloPorRevisar = signal(false);
  protected readonly filtrados = computed(() => {
    const texto = this.busqueda().trim().toLowerCase();
    return this.movimientos().filter(
      (m) =>
        (!this.soloPorRevisar() || m.accion === 'PAGO_COMPROBANTE') &&
        (!texto || m.empresa.toLowerCase().includes(texto) || (m.detalle ?? '').toLowerCase().includes(texto)),
    );
  });

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    this.api
      .getPagosPlataforma()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (lista) => {
          this.movimientos.set(lista);
          this.cargando.set(false);
        },
        error: () => {
          this.error.set(true);
          this.cargando.set(false);
        },
      });
  }

  protected buscar(evento: Event): void {
    this.busqueda.set((evento.target as HTMLInputElement).value);
  }

  /** Los movimientos antiguos nombran al rol con su código. */
  protected detalle(m: MovimientoPago): string {
    return m.detalle?.replaceAll('SUPER_ADMIN', 'el Super Admin') || '—';
  }

  protected movimiento(accion: string): string {
    return MOVIMIENTOS[accion] ?? accion;
  }

  protected clase(accion: string): string {
    if (accion.startsWith('RECHAZAR')) return 'border-rose-200 bg-rose-50 text-rose-700';
    if (accion === 'PAGO_COMPROBANTE') return 'border-amber-200 bg-amber-50 text-amber-800';
    if (accion === 'AJUSTE_SUPER_ADMIN' || accion === 'ALTA_PLATAFORMA') return 'border-line bg-subtle text-ink';
    return 'border-emerald-200 bg-emerald-50 text-emerald-700';
  }
}

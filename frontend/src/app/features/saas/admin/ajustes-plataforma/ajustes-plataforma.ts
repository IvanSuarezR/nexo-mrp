import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { SelectModule } from 'primeng/select';
import { ToggleSwitchModule } from 'primeng/toggleswitch';
import { SaasApiService } from '../../data/saas-api.service';
import { AjustesPlataforma, ServicioPlataforma } from '../../data/saas.models';

const CLASE_CAMPO = 'h-9 w-full rounded-lg border border-line bg-card px-3 text-sm text-ink outline-none focus:border-brand';

/** Lo que el Super Admin cambia sin desplegar, y el estado de lo que vive en los secretos del despliegue. */
@Component({
  selector: 'app-ajustes-plataforma',
  standalone: true,
  imports: [FormsModule, SelectModule, ToggleSwitchModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="mx-auto max-w-3xl space-y-4">
      <header>
        <h1 class="text-lg font-bold tracking-tight text-ink sm:text-xl">Ajustes de la plataforma</h1>
        <p class="mt-0.5 text-meta text-muted">Cobros, registro de empresas y avisos. Se aplican al guardar, sin desplegar.</p>
      </header>

      @if (error(); as mensaje) {
        <div role="alert" class="flex items-center justify-between gap-3 rounded-xl border border-rose-200 bg-rose-50 p-3 text-meta text-rose-800">
          <span>{{ mensaje }}</span>
          <button type="button" class="font-semibold underline" (click)="cargar()">Reintentar</button>
        </div>
      }

      @if (ajustes(); as a) {
        <section class="space-y-3 rounded-xl border border-line bg-card p-4 shadow-xs" aria-labelledby="cobros-titulo">
          <h2 id="cobros-titulo" class="text-sm font-bold text-ink">Cobros</h2>
          <label class="flex items-start justify-between gap-4 rounded-lg border border-line p-3">
            <span>
              <span class="block text-meta font-semibold text-ink">Aprobar QR y transferencia automáticamente</span>
              <span class="mt-0.5 block text-meta text-muted">
                La tarjeta siempre se activa sola: Stripe confirma el cobro. Con QR o transferencia el banco no avisa a NexoMRP:
                encendido, el comprobante activa el plan al momento y lo revisas después en Pagos; apagado, espera tu aprobación.
              </span>
            </span>
            <p-toggleswitch class="shrink-0" [(ngModel)]="a.aprobarComprobantes" ariaLabel="Aprobar QR y transferencia automáticamente" />
          </label>
          <div class="grid gap-3 sm:grid-cols-2">
            <label class="flex flex-col gap-1 text-meta font-semibold text-ink">
              Banco
              <input type="text" maxlength="100" [(ngModel)]="a.banco" [class]="claseCampo" />
            </label>
            <label class="flex flex-col gap-1 text-meta font-semibold text-ink">
              Número de cuenta
              <input type="text" maxlength="60" [(ngModel)]="a.cuenta" [class]="claseCampo" />
            </label>
            <label class="flex flex-col gap-1 text-meta font-semibold text-ink">
              Titular de la cuenta
              <input type="text" maxlength="100" [(ngModel)]="a.titular" [class]="claseCampo" />
            </label>
            <div class="flex flex-col gap-1 text-meta font-semibold text-ink">
              Moneda de cobro
              <span class="flex h-9 items-center rounded-lg border border-line bg-subtle px-3 text-sm font-normal text-muted">{{ moneda() }}</span>
            </div>
          </div>
        </section>

        <section class="space-y-3 rounded-xl border border-line bg-card p-4 shadow-xs" aria-labelledby="registro-titulo">
          <h2 id="registro-titulo" class="text-sm font-bold text-ink">Registro y soporte</h2>
          <label class="flex items-start justify-between gap-4 rounded-lg border border-line p-3">
            <span>
              <span class="block text-meta font-semibold text-ink">Registro público de empresas</span>
              <span class="mt-0.5 block text-meta text-muted">Apagado, nadie se registra solo: creas las empresas desde Empresas.</span>
            </span>
            <p-toggleswitch class="shrink-0" [(ngModel)]="a.registroAbierto" ariaLabel="Registro público de empresas" />
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">
            Correo de soporte
            <input type="email" maxlength="150" [(ngModel)]="a.correoSoporte" [class]="claseCampo" />
            <span class="font-normal text-muted">Se muestra a quien encuentra el registro cerrado.</span>
          </label>
        </section>

        <section class="space-y-3 rounded-xl border border-line bg-card p-4 shadow-xs" aria-labelledby="aviso-titulo">
          <h2 id="aviso-titulo" class="text-sm font-bold text-ink">Aviso para todas las empresas</h2>
          <div class="grid gap-3 sm:grid-cols-[minmax(0,1fr)_10rem]">
            <label class="flex flex-col gap-1 text-meta font-semibold text-ink">
              Texto
              <input type="text" maxlength="300" placeholder="Ej.: Mantenimiento el domingo de 06:00 a 07:00" [(ngModel)]="a.avisoTexto" [class]="claseCampo" />
              <span class="font-normal text-muted">Vacío: no se muestra ningún aviso.</span>
            </label>
            <div class="flex flex-col gap-1 text-meta font-semibold text-ink">
              <label for="aviso-tipo">Tipo</label>
              <p-select inputId="aviso-tipo" [options]="tiposAviso" optionLabel="label" optionValue="value" [(ngModel)]="a.avisoTipo" class="w-full" appendTo="body" />
            </div>
          </div>
        </section>

        <div class="flex justify-end">
          <button type="button" (click)="guardar()" [disabled]="guardando()"
            class="h-9 rounded-lg bg-brand px-4 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong disabled:opacity-50">
            {{ guardando() ? 'Guardando…' : 'Guardar ajustes' }}
          </button>
        </div>

        <section class="overflow-hidden rounded-xl border border-line bg-card shadow-xs" aria-labelledby="servicios-titulo">
          <div class="border-b border-line px-4 py-3">
            <h2 id="servicios-titulo" class="text-sm font-bold text-ink">Servicios conectados</h2>
            <p class="text-meta text-muted">Sus claves viven en los secretos del despliegue: aquí se ve si están activos, no se cambian.</p>
          </div>
          <ul class="divide-y divide-line">
            @for (s of servicios(); track s.nombre) {
              <li class="flex items-start justify-between gap-3 px-4 py-2.5">
                <div class="min-w-0">
                  <p class="text-meta font-semibold text-ink">{{ s.nombre }}</p>
                  <p class="text-meta text-muted">{{ s.detalle }}</p>
                </div>
                <span class="shrink-0 rounded-full border px-2 py-0.5 text-meta font-semibold"
                  [class]="s.activo ? 'border-emerald-200 bg-emerald-50 text-emerald-700' : 'border-amber-200 bg-amber-50 text-amber-800'">
                  {{ s.activo ? 'Activo' : 'Sin configurar' }}
                </span>
              </li>
            }
          </ul>
        </section>
      } @else if (!error()) {
        <p class="rounded-xl border border-line bg-card p-10 text-center text-meta text-muted">Cargando ajustes…</p>
      }
    </div>
  `,
})
export class AjustesPlataformaPage implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly mensajes = inject(MessageService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly claseCampo = CLASE_CAMPO;
  protected readonly ajustes = signal<AjustesPlataforma | null>(null);
  protected readonly servicios = signal<ServicioPlataforma[]>([]);
  protected readonly moneda = signal('');
  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly tiposAviso = [
    { value: 'INFO', label: 'Informativo' },
    { value: 'ALERTA', label: 'Alerta' },
  ];

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.error.set(null);
    this.api
      .getAjustesPlataforma()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (r) => {
          this.ajustes.set(r.ajustes);
          this.servicios.set(r.servicios);
          this.moneda.set(r.monedaCobro);
        },
        error: () => this.error.set('No se pudieron cargar los ajustes.'),
      });
  }

  protected guardar(): void {
    const ajustes = this.ajustes();
    if (!ajustes) return;
    this.guardando.set(true);
    this.api
      .guardarAjustesPlataforma(ajustes)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (r) => {
          this.guardando.set(false);
          this.ajustes.set(r.ajustes);
          this.servicios.set(r.servicios);
          this.mensajes.add({ severity: 'success', summary: 'Ajustes guardados' });
        },
        error: (err: HttpErrorResponse) => {
          this.guardando.set(false);
          this.mensajes.add({ severity: 'error', summary: 'No se pudieron guardar', detail: err.error?.message ?? 'Revisa los datos e inténtalo de nuevo.' });
        },
      });
  }
}

import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  OnDestroy,
  effect,
  inject,
  input,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { loadStripe, type Stripe, type StripeCardElement } from '@stripe/stripe-js';
import QRCode from 'qrcode';
import { firstValueFrom } from 'rxjs';
import { environment } from '@env/environment';
import { SaasApiService } from '../data/saas-api.service';
import {
  InfoPagoQrResponse,
  MetodoPagoSaas,
  PeriodicidadSaas,
  PlanSuscripcionResponse,
} from '../data/saas.models';

export interface PagoConfirmado {
  metodoPago: MetodoPagoSaas;
  paymentIntentId?: string;
  comprobantePago?: string;
}

const COMPROBANTE_PATTERN = /^[A-Za-z0-9][A-Za-z0-9-]{5,59}$/;

/**
 * Selector de método de pago (Tarjeta con Stripe Elements / Transferencia-QR) reutilizado por el
 * registro público y el diálogo de upgrade. El padre invoca `confirmar()` y recibe los datos
 * de pago verificables por el backend; si falla, la promesa se rechaza con un mensaje legible.
 */
@Component({
  selector: 'app-pago-saas',
  standalone: true,
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="space-y-3">
      <span class="text-xs sm:text-sm font-semibold text-slate-700 block">
        Método de activación / pago
      </span>
      <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
        @for (opcion of opciones; track opcion.value) {
          <button
            type="button"
            [attr.data-testid]="'metodo-' + opcion.value"
            (click)="seleccionar(opcion.value)"
            class="p-3.5 rounded-xl border-2 cursor-pointer transition-all text-left flex flex-col gap-2"
            [class.border-blue-600]="metodo() === opcion.value"
            [class.bg-blue-50]="metodo() === opcion.value"
            [class.border-slate-200]="metodo() !== opcion.value"
            [class.bg-white]="metodo() !== opcion.value"
          >
            <i [class]="'pi ' + opcion.icon + ' text-base text-blue-600'"></i>
            <span class="text-xs font-bold text-slate-800">{{ opcion.label }}</span>
            <span class="text-[11px] text-slate-500">{{ opcion.desc }}</span>
          </button>
        }
      </div>

      @if (metodo() === 'TARJETA') {
        <div class="space-y-2">
          <div
            class="rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900"
            data-testid="ayuda-tarjeta"
          >
            Tarjeta de prueba: <strong>4242 4242 4242 4242</strong> | MM/AA: <strong>12/28</strong> |
            CVC: <strong>123</strong>
          </div>
          @if (stripeDisponible()) {
            <label class="text-xs font-medium text-slate-600 block">Datos de la tarjeta</label>
            <div
              #cardHost
              class="min-h-11 rounded-lg border border-[#d6e4f5] bg-white px-3 py-3"
            ></div>
          } @else {
            <div class="rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs text-slate-600">
              Stripe no está configurado en el frontend (<code>stripePublicKey</code>). Si el backend
              está en modo simulado, el cobro se confirmará sin tarjeta real.
            </div>
          }
        </div>
      } @else {
        <div class="space-y-3">
          @if (cargandoQr()) {
            <p class="text-xs text-slate-500">Generando datos de pago…</p>
          }
          @if (infoQr(); as info) {
            <div
              class="rounded-xl border border-slate-200 bg-white p-4 flex flex-col sm:flex-row gap-4 items-center"
              data-testid="tarjeta-qr"
            >
              @if (qrImagen()) {
                <img
                  [src]="qrImagen()"
                  alt="Código QR de pago"
                  class="w-40 h-40 shrink-0 rounded-lg border border-slate-200"
                />
              }
              <dl class="text-xs text-slate-700 space-y-1 w-full">
                <div>
                  <dt class="inline text-slate-400">Banco:</dt>
                  <dd class="inline font-semibold">{{ info.banco }}</dd>
                </div>
                <div>
                  <dt class="inline text-slate-400">Titular:</dt>
                  <dd class="inline font-semibold">{{ info.titular }}</dd>
                </div>
                <div>
                  <dt class="inline text-slate-400">N.° de cuenta:</dt>
                  <dd class="inline font-semibold">{{ info.numeroCuenta }}</dd>
                </div>
                <div>
                  <dt class="inline text-slate-400">Monto a pagar:</dt>
                  <dd class="inline font-bold text-blue-700">
                    {{ info.monto.toFixed(2) }} {{ info.moneda }}
                  </dd>
                </div>
                <div>
                  <dt class="inline text-slate-400">Glosa obligatoria:</dt>
                  <dd class="inline font-mono font-semibold">{{ info.glosa }}</dd>
                </div>
              </dl>
            </div>
          }
          <div>
            <label for="comprobantePago" class="text-xs font-medium text-slate-600 mb-1 block">
              N.° de Comprobante / Transacción Bancaria <span class="text-red-500">*</span>
            </label>
            <input
              id="comprobantePago"
              type="text"
              autocomplete="off"
              [formControl]="comprobante"
              placeholder="Ingrese el número de su comprobante"
              class="h-10 w-full rounded-lg border border-[#d6e4f5] bg-white px-3 text-xs sm:text-sm text-slate-800 placeholder:text-slate-400 focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition"
            />
            @if (comprobante.touched && comprobante.invalid) {
              <p class="mt-1 text-xs text-red-600" data-testid="error-comprobante">
                Ingresa un comprobante válido (mínimo 6 caracteres alfanuméricos).
              </p>
            }
          </div>
        </div>
      }
    </div>
  `,
})
export class PagoSaasComponent implements OnDestroy {
  readonly plan = input<PlanSuscripcionResponse | null>(null);
  readonly periodicidad = input<PeriodicidadSaas>('MENSUAL');
  readonly email = input<string>('');
  readonly nit = input<string>('');

  private readonly api = inject(SaasApiService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly cardHost = viewChild<ElementRef<HTMLDivElement>>('cardHost');

  readonly opciones: { value: MetodoPagoSaas; label: string; icon: string; desc: string }[] = [
    {
      value: 'TARJETA',
      label: 'Tarjeta de Crédito / Débito',
      icon: 'pi-credit-card',
      desc: 'Cobro inmediato con Stripe (sandbox)',
    },
    {
      value: 'QR',
      label: 'Transferencia Bancaria / QR',
      icon: 'pi-qrcode',
      desc: 'Pago por QR con comprobante bancario',
    },
  ];

  readonly metodo = signal<MetodoPagoSaas>('TARJETA');
  readonly infoQr = signal<InfoPagoQrResponse | null>(null);
  readonly qrImagen = signal<string | null>(null);
  readonly cargandoQr = signal(false);
  readonly stripeDisponible = signal(this.claveStripeValida());
  readonly comprobante = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(COMPROBANTE_PATTERN)],
  });

  private stripe: Stripe | null = null;
  private card: StripeCardElement | null = null;
  private cardMontada: HTMLDivElement | null = null;
  private qrSolicitud = 0;

  constructor() {
    effect(() => {
      const host = this.cardHost();
      untracked(() => {
        if (host && host.nativeElement !== this.cardMontada) {
          void this.montarCard(host.nativeElement);
        } else if (!host) {
          this.destruirCard();
        }
      });
    });

    effect(() => {
      const plan = this.plan();
      const periodo = this.periodicidad();
      const nit = this.nit();
      if (this.metodo() !== 'QR' || !plan) return;
      untracked(() => this.cargarInfoQr(plan.id, periodo, nit));
    });
  }

  ngOnDestroy(): void {
    this.destruirCard();
  }

  seleccionar(metodo: MetodoPagoSaas): void {
    this.metodo.set(metodo);
  }

  /** Ejecuta el pago del método elegido y devuelve los datos que valida el backend. */
  async confirmar(): Promise<PagoConfirmado> {
    const plan = this.plan();
    if (!plan) throw new Error('No se pudo determinar el plan seleccionado.');

    if (this.metodo() === 'QR') {
      this.comprobante.markAsTouched();
      if (this.comprobante.invalid) {
        throw new Error('Ingresa el N.° de comprobante (mínimo 6 caracteres alfanuméricos).');
      }
      return { metodoPago: 'QR', comprobantePago: this.comprobante.value.trim() };
    }

    const correo = this.email().trim();
    let intent;
    try {
      intent = await firstValueFrom(
        this.api.crearPaymentIntent({
          planId: plan.id,
          periodicidad: this.periodicidad(),
          email: correo || undefined,
        }),
      );
    } catch (error: unknown) {
      throw new Error(this.mensajeError(error), { cause: error });
    }

    if (intent.simulated) {
      return { metodoPago: 'TARJETA', paymentIntentId: intent.paymentIntentId };
    }
    if (!this.stripe || !this.card) {
      throw new Error('El formulario seguro de Stripe no está listo. Revisa stripePublicKey.');
    }

    const result = await this.stripe.confirmCardPayment(intent.clientSecret, {
      payment_method: { card: this.card, billing_details: { email: correo || undefined } },
    });
    if (result.error) {
      throw new Error(result.error.message ?? 'Stripe rechazó el pago.');
    }
    if (result.paymentIntent?.status !== 'succeeded') {
      throw new Error('El pago no fue confirmado por Stripe.');
    }
    return { metodoPago: 'TARJETA', paymentIntentId: result.paymentIntent.id };
  }

  private claveStripeValida(): boolean {
    const clave = environment.stripePublicKey;
    return (
      clave.startsWith('pk_test_') && clave !== 'pk_test_placeholder' && clave !== 'pk_test_mock'
    );
  }

  private async montarCard(host: HTMLDivElement): Promise<void> {
    this.cardMontada = host;
    try {
      const stripe = await loadStripe(environment.stripePublicKey);
      if (!stripe) throw new Error('Stripe no se pudo inicializar.');
      if (this.cardMontada !== host) return;
      const card = stripe.elements().create('card', { hidePostalCode: true });
      card.mount(host);
      this.stripe = stripe;
      this.card = card;
    } catch (error: unknown) {
      console.error('Error al montar Stripe Elements:', error);
      this.cardMontada = null;
      this.stripeDisponible.set(false);
    }
  }

  private destruirCard(): void {
    this.card?.destroy();
    this.card = null;
    this.cardMontada = null;
  }

  private cargarInfoQr(planId: number, periodo: PeriodicidadSaas, nit: string): void {
    const solicitud = ++this.qrSolicitud;
    this.cargandoQr.set(true);
    this.api
      .getInfoQr(planId, periodo, nit || undefined)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: async (info) => {
          if (solicitud !== this.qrSolicitud) return;
          this.infoQr.set(info);
          try {
            this.qrImagen.set(await QRCode.toDataURL(info.qrPayload, { width: 240, margin: 1 }));
          } catch {
            this.qrImagen.set(null);
          }
          this.cargandoQr.set(false);
        },
        error: () => {
          if (solicitud !== this.qrSolicitud) return;
          this.infoQr.set(null);
          this.qrImagen.set(null);
          this.cargandoQr.set(false);
        },
      });
  }

  private mensajeError(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      return error.error?.detail ?? error.error?.message ?? 'No se pudo iniciar el pago.';
    }
    return error instanceof Error ? error.message : 'No se pudo iniciar el pago.';
  }
}

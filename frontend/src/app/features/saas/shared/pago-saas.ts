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
import { FormControl, ReactiveFormsModule } from '@angular/forms';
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
  StripeConfigResponse,
} from '../data/saas.models';

export interface PagoConfirmado {
  metodoPago: MetodoPagoSaas;
  paymentIntentId?: string;
  comprobantePago?: string;
}

@Component({
  selector: 'app-pago-saas',
  standalone: true,
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="space-y-4">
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
        <div class="space-y-3 rounded-xl border border-slate-200 bg-white p-4">
          @if (simulated()) {
            <div
              data-testid="modo-simulado"
              class="flex items-start gap-2 rounded-lg border border-blue-200 bg-blue-50 p-3 text-xs text-blue-800"
            >
              <i class="pi pi-info-circle mt-0.5 text-blue-600"></i>
              <span>
                Modo de pago simulado: el backend registrará el pago sin realizar ningún cargo real.
              </span>
            </div>
          } @else if (cargandoConfiguracionStripe()) {
            <p class="text-xs text-slate-500">Preparando la pasarela de pago…</p>
          } @else if (stripeDisponible()) {
            <label class="text-xs font-medium text-slate-600 block mb-1">Datos de la tarjeta</label>
            <div
              #cardHost
              class="min-h-11 rounded-lg border border-[#d6e4f5] bg-white px-3 py-3"
            ></div>
          } @else {
            <div
              role="alert"
              class="flex items-start gap-2 rounded-lg border border-rose-200 bg-rose-50 p-3 text-xs text-rose-700"
            >
              <i class="pi pi-exclamation-circle mt-0.5"></i>
              <span>{{ errorStripe() || 'Stripe no está disponible. Usa QR o transferencia.' }}</span>
            </div>
          }
        </div>
      } @else {
        <div class="space-y-4">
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
                  class="w-36 h-36 shrink-0 rounded-lg border border-slate-200 p-1 bg-white shadow-sm"
                />
              }
              <dl class="text-xs text-slate-700 space-y-1.5 w-full">
                <div>
                  <dt class="inline text-slate-400">Banco:</dt>
                  <dd class="inline font-semibold text-slate-800">{{ info.banco }}</dd>
                </div>
                <div>
                  <dt class="inline text-slate-400">Titular:</dt>
                  <dd class="inline font-semibold text-slate-800">{{ info.titular }}</dd>
                </div>
                <div>
                  <dt class="inline text-slate-400">N.° de cuenta:</dt>
                  <dd class="inline font-semibold text-slate-800 font-mono">
                    {{ info.numeroCuenta }}
                  </dd>
                </div>
                <div>
                  <dt class="inline text-slate-400">Monto a pagar:</dt>
                  <dd class="inline font-bold text-blue-700">
                    {{ info.monto.toFixed(2) }} {{ info.moneda }}
                  </dd>
                </div>
                <div>
                  <dt class="inline text-slate-400">Glosa obligatoria:</dt>
                  <dd
                    class="inline font-mono font-semibold text-blue-900 bg-blue-50 px-1 py-0.5 rounded"
                  >
                    {{ info.glosa }}
                  </dd>
                </div>
              </dl>
            </div>
          }

          <!-- Subida de comprobante con Preview y Drag & Drop -->
          <div class="rounded-xl border border-slate-200 bg-white p-4 space-y-3">
            <span class="text-xs font-semibold text-slate-700 block">
              Comprobante de Pago <span class="text-red-500">*</span>
            </span>

            @if (previewComprobante()) {
              <div class="relative border rounded-lg p-2 flex items-center gap-3 bg-slate-50">
                <img
                  [src]="previewComprobante()"
                  alt="Comprobante cargado"
                  class="w-16 h-16 object-cover rounded-md border border-slate-200 bg-white"
                />
                <div class="flex-1 min-w-0">
                  <p class="text-xs font-medium text-slate-800 truncate">{{ nombreArchivo() }}</p>
                  <p
                    class="text-[11px] text-emerald-600 font-semibold flex items-center gap-1 mt-0.5"
                  >
                    <i class="pi pi-check-circle"></i> Imagen adjunta correctamente
                  </p>
                </div>
                <button
                  type="button"
                  (click)="quitarArchivo()"
                  class="p-2 text-slate-400 hover:text-red-600 transition cursor-pointer"
                  title="Quitar archivo"
                >
                  <i class="pi pi-trash text-sm"></i>
                </button>
              </div>
            } @else {
              <div
                (dragover)="onDragOver($event)"
                (dragleave)="onDragLeave($event)"
                (drop)="onFileDrop($event)"
                (click)="fileInput.click()"
                [class.border-blue-500]="isDragging()"
                [class.bg-blue-50]="isDragging()"
                class="border-2 border-dashed border-slate-300 rounded-lg p-4 text-center cursor-pointer hover:border-blue-400 hover:bg-slate-50/50 transition flex flex-col items-center justify-center gap-1.5"
              >
                <i class="pi pi-cloud-upload text-2xl text-blue-600 mb-1"></i>
                <p class="text-xs font-medium text-slate-700">
                  Arrastra tu comprobante aquí o
                  <span class="text-blue-600 underline">haz clic para examinar</span>
                </p>
                <p class="text-[11px] text-slate-400">
                  Formatos soportados: JPG, PNG o WebP (Máx. 5MB)
                </p>
                <input
                  #fileInput
                  type="file"
                  accept="image/png,image/jpeg,image/webp"
                  (change)="onFileSelected($event)"
                  class="hidden"
                />
              </div>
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
  readonly cargandoConfiguracionStripe = signal(true);
  readonly simulated = signal(false);
  readonly stripeDisponible = signal(false);
  readonly errorStripe = signal<string | null>(null);

  readonly previewComprobante = signal<string | null>(null);
  readonly nombreArchivo = signal<string | null>(null);
  readonly isDragging = signal(false);

  readonly comprobante = new FormControl('', { nonNullable: true });

  private readonly configuracionStripeLista: Promise<void>;
  private resolverConfiguracionStripe: (() => void) | null = null;
  private stripe: Stripe | null = null;
  private card: StripeCardElement | null = null;
  private cardMontada: HTMLDivElement | null = null;
  private montajeStripe: Promise<void> | null = null;
  private claveStripe: string | null = null;
  private qrSolicitud = 0;

  constructor() {
    this.configuracionStripeLista = new Promise<void>((resolve) => {
      this.resolverConfiguracionStripe = resolve;
    });
    this.cargarConfiguracionStripe();

    effect(() => {
      const host = this.cardHost()?.nativeElement;
      const metodo = this.metodo();
      const disponible = this.stripeDisponible();
      if (metodo !== 'TARJETA' || !disponible || !host) {
        untracked(() => this.destruirCard());
        return;
      }
      if (this.cardMontada === host && this.stripe && this.card) return;
      untracked(() => {
        this.montajeStripe = this.montarCard(host);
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

  onDragOver(event: DragEvent): void {
    event.preventDefault();
    this.isDragging.set(true);
  }

  onDragLeave(event: DragEvent): void {
    event.preventDefault();
    this.isDragging.set(false);
  }

  onFileDrop(event: DragEvent): void {
    event.preventDefault();
    this.isDragging.set(false);
    if (event.dataTransfer?.files && event.dataTransfer.files.length > 0) {
      this.procesarArchivo(event.dataTransfer.files[0]);
    }
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (input.files && input.files.length > 0) {
      this.procesarArchivo(input.files[0]);
    }
  }

  private procesarArchivo(file: File): void {
    if (!file.type.startsWith('image/')) return;
    this.nombreArchivo.set(file.name);

    const reader = new FileReader();
    reader.onload = () => {
      const base64 = reader.result as string;
      this.previewComprobante.set(base64);

      if (!this.comprobante.value.trim()) {
        const cleanName = file.name.replace(/[^A-Za-z0-9]/g, '').slice(0, 10);
        const autoRef = `IMG-${cleanName || 'QR'}-${Date.now().toString().slice(-6)}`;
        this.comprobante.setValue(autoRef);
      }
    };
    reader.readAsDataURL(file);
  }

  quitarArchivo(): void {
    this.previewComprobante.set(null);
    this.nombreArchivo.set(null);
  }

  async confirmar(): Promise<PagoConfirmado> {
    const plan = this.plan();
    if (!plan) throw new Error('No se pudo determinar el plan seleccionado.');

    if (this.metodo() === 'QR') {
      const comprobanteValor = this.comprobante.value.trim();
      if (!this.previewComprobante() && !comprobanteValor) {
        throw new Error('Por favor adjunta la captura o ingresa el código de comprobante de tu transferencia.');
      }
      const refAuto = comprobanteValor || `QR-${Date.now()}`;
      return { metodoPago: 'QR', comprobantePago: refAuto };
    }

    await this.configuracionStripeLista;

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

    const clave = (intent.publicKey || '').trim();
    if (!this.claveStripeValida(clave)) {
      throw new Error('Stripe no está configurado para confirmar el pago.');
    }
    if (this.claveStripe && this.claveStripe !== clave) {
      throw new Error('La clave pública de Stripe del frontend no coincide con la del backend.');
    }
    if (!this.claveStripe) {
      throw new Error('No se pudo preparar Stripe Elements. Recarga la página e inténtalo de nuevo.');
    }

    await this.asegurarStripeMontado();

    const result = await this.stripe!.confirmCardPayment(intent.clientSecret, {
      payment_method: { card: this.card!, billing_details: { email: correo || undefined } },
    });
    if (result.error) {
      throw new Error(result.error.message ?? 'Stripe rechazó el pago.');
    }
    if (result.paymentIntent?.status !== 'succeeded') {
      throw new Error(
        `Stripe no confirmó el pago (estado: ${result.paymentIntent?.status ?? 'desconocido'}).`,
      );
    }
    return { metodoPago: 'TARJETA', paymentIntentId: result.paymentIntent.id };
  }

  private cargarConfiguracionStripe(): void {
    const solicitud = this.api.getStripeConfig?.();
    if (!solicitud) {
      this.aplicarConfiguracionStripe({
        simulated: false,
        publicKey: environment.stripePublicKey,
        currency: 'USD',
      });
      return;
    }
    solicitud.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (config) => this.aplicarConfiguracionStripe(config),
      error: () =>
        this.aplicarConfiguracionStripe({
          simulated: false,
          publicKey: environment.stripePublicKey,
          currency: 'USD',
        }),
    });
  }

  private aplicarConfiguracionStripe(config: StripeConfigResponse): void {
    this.cargandoConfiguracionStripe.set(false);
    this.simulated.set(config.simulated);
    this.errorStripe.set(null);
    this.resolverConfiguracionStripe?.();
    this.resolverConfiguracionStripe = null;

    if (config.simulated) {
      this.stripeDisponible.set(false);
      return;
    }

    const clave = (config.publicKey || environment.stripePublicKey || '').trim();
    if (!this.claveStripeValida(clave)) {
      this.stripeDisponible.set(false);
      this.errorStripe.set(
        'Stripe no está configurado correctamente. Usa QR o contacta al administrador.',
      );
      return;
    }

    this.claveStripe = clave;
    this.stripeDisponible.set(true);
  }

  private claveStripeValida(clave: string): boolean {
    return (
      clave.startsWith('pk_test_') &&
      clave !== 'pk_test_placeholder' &&
      clave !== 'pk_test_mock'
    );
  }

  private async asegurarStripeMontado(): Promise<void> {
    if (this.stripe && this.card) return;
    if (this.montajeStripe) {
      await this.montajeStripe;
    }
    if (this.stripe && this.card) return;

    const host = this.cardHost()?.nativeElement;
    if (!host) {
      throw new Error('No se pudo preparar el formulario de tarjeta de Stripe.');
    }
    this.montajeStripe = this.montarCard(host);
    await this.montajeStripe;
    if (!this.stripe || !this.card) {
      throw new Error('No se pudo inicializar Stripe Elements. Recarga la página o usa QR.');
    }
  }

  private async montarCard(host: HTMLDivElement): Promise<void> {
    this.cardMontada = host;
    const clave = this.claveStripe;
    if (!clave) {
      this.errorStripe.set('Stripe no está configurado correctamente.');
      return;
    }
    try {
      const stripe = await loadStripe(clave);
      if (!stripe) throw new Error('Stripe no se pudo inicializar.');
      if (this.cardMontada !== host) return;
      const card = stripe.elements().create('card', {
        hidePostalCode: true,
      });
      card.mount(host);
      this.stripe = stripe;
      this.card = card;
      this.errorStripe.set(null);
    } catch (error: unknown) {
      console.error('Error al montar Stripe Elements:', error);
      this.cardMontada = null;
      this.stripeDisponible.set(false);
      this.errorStripe.set('No se pudo cargar Stripe. Revisa la conexión o usa QR.');
    } finally {
      this.montajeStripe = null;
    }
  }

  private destruirCard(): void {
    this.card?.destroy();
    this.card = null;
    this.stripe = null;
    this.cardMontada = null;
    this.montajeStripe = null;
  }

  private cargarInfoQr(planId: number, periodicidad: PeriodicidadSaas, nit: string): void {
    const idActual = ++this.qrSolicitud;
    this.cargandoQr.set(true);
    this.api
      .getInfoQr(planId, periodicidad, nit || undefined)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: async (info: InfoPagoQrResponse) => {
          if (idActual !== this.qrSolicitud) return;
          this.infoQr.set(info);
          try {
            const dataUrl = await QRCode.toDataURL(info.qrPayload, {
              margin: 1,
              width: 220,
              color: { dark: '#0f172a', light: '#ffffff' },
            });
            if (idActual === this.qrSolicitud) {
              this.qrImagen.set(dataUrl);
            }
          } catch {
            if (idActual === this.qrSolicitud) {
              this.qrImagen.set(null);
            }
          } finally {
            if (idActual === this.qrSolicitud) {
              this.cargandoQr.set(false);
            }
          }
        },
        error: () => {
          if (idActual === this.qrSolicitud) {
            this.infoQr.set(null);
            this.qrImagen.set(null);
            this.cargandoQr.set(false);
          }
        },
      });
  }

  private mensajeError(error: unknown): string {
    if (error instanceof HttpErrorResponse && error.error) {
      const backendError = error.error as { message?: string; detalle?: string };
      return backendError.detalle || backendError.message || error.message;
    }
    if (error instanceof Error) return error.message;
    return 'No se pudo procesar el pago con tarjeta.';
  }
}

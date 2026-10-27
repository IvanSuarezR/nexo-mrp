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
          <div
            class="flex items-center justify-between rounded-lg border border-blue-200 bg-blue-50/60 px-3 py-2 text-xs text-blue-900"
            data-testid="ayuda-tarjeta"
          >
            <div class="flex items-center gap-2">
              <i class="pi pi-shield text-blue-600"></i>
              <span>Modo Sandbox de Pruebas: <strong>4242 4242 4242 4242</strong></span>
            </div>
            <button
              type="button"
              (click)="autocompletarTarjetaPrueba()"
              class="text-[11px] font-semibold text-blue-600 hover:underline cursor-pointer"
            >
              Autocompletar
            </button>
          </div>

          @if (stripeDisponible()) {
            <label class="text-xs font-medium text-slate-600 block">Datos de la tarjeta</label>
            <div
              #cardHost
              class="min-h-11 rounded-lg border border-[#d6e4f5] bg-white px-3 py-3"
            ></div>
          } @else {
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
              <div class="sm:col-span-2">
                <label class="font-medium text-slate-600 block mb-1">Número de Tarjeta</label>
                <div class="relative">
                  <input
                    type="text"
                    [formControl]="numeroTarjetaSim"
                    placeholder="4242 4242 4242 4242"
                    maxlength="19"
                    class="h-10 w-full rounded-lg border border-[#d6e4f5] bg-slate-50/50 px-3 pl-9 text-slate-800 focus:bg-white focus:border-blue-600 focus:outline-none transition"
                  />
                  <i class="pi pi-credit-card absolute left-3 top-3 text-slate-400"></i>
                </div>
              </div>

              <div>
                <label class="font-medium text-slate-600 block mb-1">Vencimiento (MM/AA)</label>
                <input
                  type="text"
                  [formControl]="expiraTarjetaSim"
                  placeholder="12/28"
                  maxlength="5"
                  class="h-10 w-full rounded-lg border border-[#d6e4f5] bg-slate-50/50 px-3 text-slate-800 focus:bg-white focus:border-blue-600 focus:outline-none transition"
                />
              </div>

              <div>
                <label class="font-medium text-slate-600 block mb-1">CVC / CVV</label>
                <input
                  type="password"
                  [formControl]="cvcTarjetaSim"
                  placeholder="123"
                  maxlength="4"
                  class="h-10 w-full rounded-lg border border-[#d6e4f5] bg-slate-50/50 px-3 text-slate-800 focus:bg-white focus:border-blue-600 focus:outline-none transition"
                />
              </div>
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
                  <dd class="inline font-semibold text-slate-800"> {{ info.banco }}</dd>
                </div>
                <div>
                  <dt class="inline text-slate-400">Titular:</dt>
                  <dd class="inline font-semibold text-slate-800"> {{ info.titular }}</dd>
                </div>
                <div>
                  <dt class="inline text-slate-400">N.° de cuenta:</dt>
                  <dd class="inline font-semibold text-slate-800 font-mono"> {{ info.numeroCuenta }}</dd>
                </div>
                <div>
                  <dt class="inline text-slate-400">Monto a pagar:</dt>
                  <dd class="inline font-bold text-blue-700">
                    {{ info.monto.toFixed(2) }} {{ info.moneda }}
                  </dd>
                </div>
                <div>
                  <dt class="inline text-slate-400">Glosa obligatoria:</dt>
                  <dd class="inline font-mono font-semibold text-blue-900 bg-blue-50 px-1 py-0.5 rounded">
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
                  <p class="text-[11px] text-emerald-600 font-semibold flex items-center gap-1 mt-0.5">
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
                  Arrastra tu comprobante aquí o <span class="text-blue-600 underline">haz clic para examinar</span>
                </p>
                <p class="text-[11px] text-slate-400">Formatos soportados: JPG, PNG o WebP (Máx. 5MB)</p>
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
  readonly stripeDisponible = signal(this.claveStripeValida());

  readonly previewComprobante = signal<string | null>(null);
  readonly nombreArchivo = signal<string | null>(null);
  readonly isDragging = signal(false);

  readonly comprobante = new FormControl('', { nonNullable: true });

  readonly numeroTarjetaSim = new FormControl('4242 4242 4242 4242', { nonNullable: true });
  readonly expiraTarjetaSim = new FormControl('12/28', { nonNullable: true });
  readonly cvcTarjetaSim = new FormControl('123', { nonNullable: true });

  private stripe: Stripe | null = null;
  private card: StripeCardElement | null = null;
  private cardMontada: HTMLDivElement | null = null;
  private qrSolicitud = 0;

  constructor() {
    effect(() => {
      const host = this.cardHost()?.nativeElement;
      const metodo = this.metodo();
      const disponible = this.stripeDisponible();
      if (metodo !== 'TARJETA' || !disponible || !host) {
        untracked(() => this.destruirCard());
        return;
      }
      if (this.cardMontada === host) return;
      untracked(() => {
        void this.montarCard(host);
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

  autocompletarTarjetaPrueba(): void {
    this.numeroTarjetaSim.setValue('4242 4242 4242 4242');
    this.expiraTarjetaSim.setValue('12/28');
    this.cvcTarjetaSim.setValue('123');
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
      return { metodoPago: 'TARJETA', paymentIntentId: intent.paymentIntentId };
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
      typeof clave === 'string' &&
      clave.startsWith('pk_test_') &&
      clave !== 'pk_test_placeholder' &&
      clave !== 'pk_test_mock'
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
    this.stripe = null;
    this.cardMontada = null;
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

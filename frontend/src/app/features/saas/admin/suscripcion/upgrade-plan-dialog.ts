import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  DestroyRef,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ReactiveFormsModule } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { DialogModule } from 'primeng/dialog';
import { ProgressSpinner } from 'primeng/progressspinner';
import {
  MiSuscripcionResponse,
  PeriodicidadSaas,
  PlanSuscripcionResponse,
} from '../../data/saas.models';
import { SaasApiService } from '../../data/saas-api.service';
import { PagoConfirmado, PagoSaasComponent } from '../../shared/pago-saas';

@Component({
  selector: 'app-upgrade-plan-dialog',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, ButtonModule, DialogModule, PagoSaasComponent, ProgressSpinner],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './upgrade-plan-dialog.html',
})
export class UpgradePlanDialog {
  readonly visible = input(false);
  readonly suscripcion = input<any | null>(null);
  /** Plan y período ya elegidos (por ejemplo, en la página de inicio antes de registrarse). */
  readonly planInicial = input<number | null>(null);
  readonly periodoInicial = input<PeriodicidadSaas | null>(null);
  readonly visibleChange = output<boolean>();
  readonly actualizada = output<MiSuscripcionResponse>();

  private readonly api = inject(SaasApiService);
  private readonly messages = inject(MessageService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly pago = viewChild<PagoSaasComponent>('pago');

  readonly planes = signal<PlanSuscripcionResponse[]>([]);
  readonly cargandoPlanes = signal(false);
  readonly procesando = signal(false);
  readonly errorPago = signal<string | null>(null);
  readonly selectedPlanId = signal<number | null>(null);
  readonly periodicidad = signal<PeriodicidadSaas>('MENSUAL');
  /** Íconos de las tres primeras características del plan: usuarios, almacenes y artículos. */
  readonly iconosLimite = ['pi-users', 'pi-building', 'pi-box'];

  readonly planActual = computed(() => this.suscripcion()?.plan ?? null);

  readonly planSeleccionado = computed(
    () => this.planes().find((plan) => plan.id === this.selectedPlanId()) ?? null,
  );

  private plansLoaded = false;
  private planLoadAttempted = false;

  constructor() {
    effect(() => {
      if (!this.visible()) {
        this.planLoadAttempted = false;
      } else if (!this.plansLoaded && !this.planLoadAttempted && !this.cargandoPlanes()) {
        this.planLoadAttempted = true;
        this.cargarPlanes();
      }
    });
    // Los planes pueden llegar antes que la suscripción (al abrir desde el enlace del registro):
    // cuando se conoce el plan actual, una elección que resultó inferior se reemplaza.
    effect(() => {
      const planes = this.planes();
      const elegido = untracked(() => this.planSeleccionado());
      if (planes.length === 0 || (elegido && this.esSuperior(elegido))) return;
      const inicial = planes.find((p) => p.id === this.planInicial() && this.esSuperior(p));
      const siguiente = inicial ?? planes.find((p) => this.esSuperior(p));
      untracked(() => this.selectedPlanId.set(siguiente?.id ?? null));
    });
  }

  onVisibleChange(visible: boolean): void {
    this.visibleChange.emit(visible);
    if (!visible) {
      this.errorPago.set(null);
    }
  }

  cambiarPeriodo(periodo: PeriodicidadSaas): void {
    this.periodicidad.set(periodo);
  }

  /** El backend solo acepta cambiar a un plan superior al actual. */
  esSuperior(plan: PlanSuscripcionResponse): boolean {
    return (plan.precioMensual || 0) > (this.planActual()?.precioMensual || 0);
  }

  seleccionarPlan(id: number): void {
    const plan = this.planes().find((p) => p.id === id);
    if (!plan || !this.esSuperior(plan)) return;
    this.selectedPlanId.set(id);
  }

  calcularPrecio(plan: PlanSuscripcionResponse): number {
    return this.periodicidad() === 'ANUAL'
      ? (plan.precioAnual ?? plan.precioMensual * 10)
      : plan.precioMensual;
  }

  etiquetaBoton(): string {
    const pago = this.pago();
    if (pago?.metodo() === 'QR') return 'Confirmar y Enviar Solicitud';
    return pago?.simulated() ? 'Confirmar pago simulado' : 'Pagar con Tarjeta Segura';
  }

  async confirmarPago(): Promise<void> {
    const planId = this.selectedPlanId();
    const componente = this.pago();
    if (planId == null || !componente || this.procesando()) return;

    this.errorPago.set(null);
    this.procesando.set(true);
    try {
      const pago = await componente.confirmar();
      this.aplicarUpgrade(planId, pago);
    } catch (error: unknown) {
      console.error('Error en el pago de upgrade:', error);
      this.errorPago.set(this.mensajeError(error));
      this.procesando.set(false);
    }
  }

  private cargarPlanes(): void {
    this.cargandoPlanes.set(true);
    this.api
      .getPlanes()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (planes) => {
          // El plan a elegir lo decide el efecto del constructor.
          this.planes.set(planes);
          this.plansLoaded = true;
          if (this.periodoInicial()) {
            this.periodicidad.set(this.periodoInicial()!);
          }
          this.cargandoPlanes.set(false);
        },
        error: (error: unknown) => {
          this.errorPago.set(this.mensajeError(error));
          this.cargandoPlanes.set(false);
        },
      });
  }

  private aplicarUpgrade(planId: number, pago: PagoConfirmado): void {
    const planSolicitado = this.planSeleccionado()?.nombre ?? 'seleccionado';
    const requiereVerificacion = pago.metodoPago === 'QR' || pago.metodoPago === 'TRANSFERENCIA';
    this.api
      .actualizarPlan({
        nuevoPlanId: planId,
        periodicidad: this.periodicidad(),
        metodoPago: pago.metodoPago,
        paymentIntentId: pago.paymentIntentId,
        comprobantePago: pago.comprobantePago,
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (suscripcion) => {
          this.actualizada.emit(suscripcion);
          this.messages.add({
            severity: requiereVerificacion ? 'info' : 'success',
            summary: requiereVerificacion ? 'Solicitud enviada' : 'Plan actualizado',
            detail: requiereVerificacion
              ? `Tu solicitud para el plan ${planSolicitado} quedó pendiente de verificación.`
              : `Tu suscripción ahora corresponde al plan ${suscripcion.plan.nombre}.`,
          });
          this.procesando.set(false);
          this.onVisibleChange(false);
        },
        error: (error: unknown) => {
          this.errorPago.set(this.mensajeError(error));
          this.procesando.set(false);
        },
      });
  }

  private mensajeError(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      return error.error?.detail ?? error.error?.message ?? 'No se pudo completar la operación.';
    }
    return error instanceof Error ? error.message : 'No se pudo completar la operación.';
  }
}
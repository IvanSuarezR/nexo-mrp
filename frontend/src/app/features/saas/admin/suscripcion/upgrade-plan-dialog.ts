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
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { DialogModule } from 'primeng/dialog';
import { ProgressSpinner } from 'primeng/progressspinner';
import { SelectModule } from 'primeng/select';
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
  imports: [CommonModule, ReactiveFormsModule, ButtonModule, DialogModule, PagoSaasComponent, ProgressSpinner, SelectModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog
      [visible]="visible()"
      (visibleChange)="onVisibleChange($event)"
      [modal]="true"
      [dismissableMask]="!procesando()"
      [closeOnEscape]="!procesando()"
      [draggable]="false"
      [resizable]="false"
      [style]="{ width: '40rem', maxWidth: '95vw' }"
      header="Mejorar plan"
    >
      <div class="space-y-5">
        <p class="text-sm text-surface-500">
          Elige un plan superior y su periodicidad. Con tarjeta los nuevos límites se aplican al
          confirmar el pago; con QR o transferencia la solicitud queda pendiente de verificación.
        </p>

        @if (errorPago()) {
          <div role="alert" class="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
            {{ errorPago() }}
          </div>
        }

        @if (cargandoPlanes()) {
          <div class="flex justify-center py-8">
            <p-progress-spinner strokeWidth="4" />
          </div>
        } @else if (planesSuperiores().length === 0) {
          <div class="rounded-xl border border-blue-200 bg-blue-50 p-4 text-sm text-blue-800">
            Ya tienes el plan de mayor nivel disponible.
          </div>
        } @else {
          <form [formGroup]="form" (ngSubmit)="confirmarPago()" class="space-y-4">
            <div>
              <label for="upgrade-plan" class="mb-1 block text-xs font-semibold text-[#0F172A]">
                Plan nuevo <span class="text-red-500">*</span>
              </label>
              <p-select
                inputId="upgrade-plan"
                formControlName="nuevoPlanId"
                [options]="planesSuperiores()"
                optionLabel="nombre"
                optionValue="id"
                placeholder="Selecciona un plan"
                [appendTo]="'body'"
                styleClass="w-full"
              />
            </div>

            <div>
              <span class="mb-2 block text-xs font-semibold text-[#0F172A]">Periodicidad</span>
              <div class="grid grid-cols-2 gap-2">
                <button
                  type="button"
                  class="rounded-lg border px-3 py-2 text-sm transition-colors"
                  [class.border-primary-500]="form.controls.periodicidad.value === 'MENSUAL'"
                  [class.bg-primary-50]="form.controls.periodicidad.value === 'MENSUAL'"
                  (click)="form.controls.periodicidad.setValue('MENSUAL')"
                >
                  Mensual
                </button>
                <button
                  type="button"
                  class="rounded-lg border px-3 py-2 text-sm transition-colors"
                  [class.border-primary-500]="form.controls.periodicidad.value === 'ANUAL'"
                  [class.bg-primary-50]="form.controls.periodicidad.value === 'ANUAL'"
                  (click)="form.controls.periodicidad.setValue('ANUAL')"
                >
                  Anual
                </button>
              </div>
            </div>

            @if (planSeleccionado(); as plan) {
              <div class="rounded-xl border border-surface-200 bg-surface-50 p-4">
                <p class="text-sm font-semibold text-surface-800">{{ plan.nombre }}</p>
                <p class="mt-1 text-lg font-bold text-primary-700">
                  {{ montoSeleccionado() | currency: 'USD' }}
                  <span class="text-xs font-normal text-surface-500">
                    / {{ form.controls.periodicidad.value === 'ANUAL' ? 'año' : 'mes' }}
                  </span>
                </p>
              </div>
            }

            @if (planSeleccionado()) {
              <app-pago-saas
                #pago
                [plan]="planSeleccionado()"
                [periodicidad]="periodicidad()"
                [nit]="''"
              />
            }

            <div class="flex justify-end gap-2 border-t border-surface-200 pt-4">
              <p-button
                type="button"
                label="Cancelar"
                severity="secondary"
                [outlined]="true"
                [disabled]="procesando()"
                (onClick)="onVisibleChange(false)"
              />
              <p-button
                type="button"
                [label]="etiquetaBoton()"
                icon="pi pi-check"
                [loading]="procesando()"
                [disabled]="procesando() || form.invalid"
                (onClick)="confirmarPago()"
              />
            </div>
          </form>
        }
      </div>
    </p-dialog>
  `,
})
export class UpgradePlanDialog {
  readonly visible = input(false);
  readonly suscripcion = input<MiSuscripcionResponse | null>(null);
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
  readonly planesSuperiores = computed(() => {
    const nivelActual = this.nivelPlan(this.suscripcion()?.plan.nombre);
    return this.planes().filter((plan) => this.nivelPlan(plan.nombre) > nivelActual);
  });
  readonly planSeleccionado = computed(
    () => this.planes().find((plan) => plan.id === this.selectedPlanId()) ?? null,
  );
  readonly montoSeleccionado = computed(() => {
    const plan = this.planSeleccionado();
    if (!plan) return 0;
    return this.periodicidad() === 'ANUAL'
      ? (plan.precioAnual ?? plan.precioMensual * 12)
      : plan.precioMensual;
  });

  readonly form = new FormGroup({
    nuevoPlanId: new FormControl<number | null>(null, Validators.required),
    periodicidad: new FormControl<PeriodicidadSaas>('MENSUAL', { nonNullable: true }),
  });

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

    this.form.controls.nuevoPlanId.valueChanges.pipe(takeUntilDestroyed()).subscribe((planId) => {
      this.selectedPlanId.set(planId);
    });
    this.form.controls.periodicidad.valueChanges.pipe(takeUntilDestroyed()).subscribe((periodicidad) => {
      this.periodicidad.set(periodicidad);
    });
  }

  onVisibleChange(visible: boolean): void {
    this.visibleChange.emit(visible);
    if (!visible) {
      this.errorPago.set(null);
    }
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
          this.planes.set(planes);
          this.plansLoaded = true;
          const firstUpgrade = this.planesSuperiores()[0];
          if (firstUpgrade) this.form.controls.nuevoPlanId.setValue(firstUpgrade.id);
          this.cargandoPlanes.set(false);
        },
        error: (error: unknown) => {
          this.errorPago.set(this.mensajeError(error));
          this.cargandoPlanes.set(false);
        },
      });
  }

  etiquetaBoton(): string {
    return this.pago()?.metodo() === 'QR' ? 'Enviar solicitud' : 'Pagar y actualizar plan';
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
              ? `Tu solicitud para el plan ${planSolicitado} quedó pendiente de verificación. El plan actual no cambió.`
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

  private nivelPlan(nombre?: string): number {
    switch (nombre?.toUpperCase()) {
      case 'GRATIS':
        return 0;
      case 'BASICO':
        return 1;
      case 'INTERMEDIO':
        return 2;
      case 'AVANZADO':
        return 3;
      default:
        return -1;
    }
  }

  private mensajeError(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      return error.error?.detail ?? error.error?.message ?? 'No se pudo completar la operación.';
    }
    return error instanceof Error ? error.message : 'No se pudo completar la operación.';
  }
}

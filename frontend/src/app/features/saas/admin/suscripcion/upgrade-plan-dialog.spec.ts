import { TestBed } from '@angular/core/testing';
import { MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { SaasApiService } from '../../data/saas-api.service';
import { PlanSuscripcionResponse } from '../../data/saas.models';
import { UpgradePlanDialog } from './upgrade-plan-dialog';

const planes = [
  { id: 4, nombre: 'GRATIS', precioMensual: 0 },
  { id: 1, nombre: 'BASICO', precioMensual: 19, precioAnual: 182.4 },
  { id: 2, nombre: 'INTERMEDIO', precioMensual: 49, precioAnual: 470.4 },
  { id: 3, nombre: 'AVANZADO', precioMensual: 99, precioAnual: 950.4 },
] as PlanSuscripcionResponse[];

function configurar() {
  TestBed.configureTestingModule({
    imports: [UpgradePlanDialog],
    providers: [
      MessageService,
      {
        provide: SaasApiService,
        useValue: {
          getPlanes: vi.fn().mockReturnValue(of(planes)),
          getStripeConfig: vi.fn().mockReturnValue(
            of({ simulated: true, publicKey: 'pk_test_mock', currency: 'USD' }),
          ),
        },
      },
    ],
  });
  return TestBed.createComponent(UpgradePlanDialog);
}

function abrir(planActualId: number, planInicial: number | null = null) {
  const fixture = configurar();
  fixture.componentRef.setInput('suscripcion', { plan: planes.find((p) => p.id === planActualId) });
  fixture.componentRef.setInput('planInicial', planInicial);
  fixture.componentRef.setInput('visible', true);
  fixture.detectChanges();
  return fixture.componentInstance;
}

describe('UpgradePlanDialog', () => {
  it('solo deja elegir planes superiores al actual', () => {
    const dialogo = abrir(2);

    expect(dialogo.selectedPlanId()).toBe(3);
    dialogo.seleccionarPlan(1);
    dialogo.seleccionarPlan(4);
    dialogo.seleccionarPlan(2);
    expect(dialogo.selectedPlanId()).toBe(3);
  });

  it('respeta el plan elegido antes si es superior', () => {
    expect(abrir(4, 2).selectedPlanId()).toBe(2);
  });

  it('ignora un plan elegido antes que es inferior', () => {
    expect(abrir(2, 1).selectedPlanId()).toBe(3);
  });

  it('sin un plan superior no deja ninguno seleccionado', () => {
    expect(abrir(3).selectedPlanId()).toBeNull();
  });

  it('si la suscripción llega después de los planes, cambia una elección que resultó inferior', () => {
    const fixture = configurar();
    fixture.componentRef.setInput('planInicial', 1);
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();
    expect(fixture.componentInstance.selectedPlanId()).toBe(1);

    fixture.componentRef.setInput('suscripcion', { plan: planes[2] });
    fixture.detectChanges();
    expect(fixture.componentInstance.selectedPlanId()).toBe(3);
  });

  it('al elegir un plan pasa al pago, y vuelve a elegir con Cambiar', () => {
    const dialogo = abrir(4);
    expect(dialogo.paso()).toBe('plan');
    dialogo.elegirYContinuar(2);
    expect(dialogo.selectedPlanId()).toBe(2);
    expect(dialogo.paso()).toBe('pago');
  });

  it('si el plan ya venía elegido (desde el registro), empieza en el pago', () => {
    expect(abrir(4, 3).paso()).toBe('pago');
  });

  it('las tarjetas muestran solo los planes superiores al actual', () => {
    const dialogo = abrir(1);
    expect(dialogo.superiores().map((r) => r.plan.id)).toEqual([2, 3]);
  });
});

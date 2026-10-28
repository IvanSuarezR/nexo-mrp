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

function abrir(planActualId: number, planInicial: number | null = null) {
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
  const fixture = TestBed.createComponent(UpgradePlanDialog);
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
});

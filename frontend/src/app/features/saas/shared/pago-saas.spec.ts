import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { SaasApiService } from '../data/saas-api.service';
import {
  PaymentIntentResponse,
  PlanSuscripcionResponse,
  StripeConfigResponse,
} from '../data/saas.models';
import { PagoSaasComponent } from './pago-saas';

const plan = { id: 2, nombre: 'BASICO', precioMensual: 29 } as PlanSuscripcionResponse;

const configSimulada: StripeConfigResponse = {
  simulated: true,
  publicKey: 'pk_test_mock',
  currency: 'USD',
};

function crear(api: Partial<SaasApiService>, config: StripeConfigResponse = configSimulada) {
  TestBed.configureTestingModule({
    imports: [PagoSaasComponent],
    providers: [
      {
        provide: SaasApiService,
        useValue: {
          getStripeConfig: vi.fn().mockReturnValue(of(config)),
          ...api,
        },
      },
    ],
  });
  const fixture = TestBed.createComponent(PagoSaasComponent);
  fixture.componentRef.setInput('plan', plan);
  fixture.componentRef.setInput('email', 'a@b.com');
  fixture.detectChanges();
  return fixture;
}

function intentReal(publicKey = 'pk_test_abc123'): PaymentIntentResponse {
  return {
    paymentIntentId: 'pi_real_1',
    clientSecret: 'pi_real_1_secret',
    amount: 29,
    currency: 'USD',
    simulated: false,
    publicKey,
  };
}

describe('PagoSaasComponent', () => {
  it('muestra el aviso de modo simulado cuando el backend simula el pago', () => {
    const fixture = crear({});
    expect(fixture.nativeElement.querySelector('[data-testid="modo-simulado"]')).toBeTruthy();
    expect(fixture.nativeElement.textContent).toContain('ningún cargo real');
  });

  it('monta el formulario de Stripe cuando el backend usa claves reales', () => {
    const fixture = crear(
      {},
      { simulated: false, publicKey: 'pk_test_abc123', currency: 'USD' },
    );
    expect(fixture.componentInstance.stripeDisponible()).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Datos de la tarjeta');
  });

  it('QR exige el número de transacción, sin valor prellenado', async () => {
    const fixture = crear({
      getInfoQr: vi.fn().mockReturnValue(of({
        monto: 29, moneda: 'USD', banco: 'B', numeroCuenta: '1', titular: 'T', glosa: 'G', qrPayload: 'x',
      })),
    });
    fixture.componentInstance.seleccionar('QR');
    fixture.detectChanges();
    expect(fixture.componentInstance.comprobante.value).toBe('');
    await expect(fixture.componentInstance.confirmar()).rejects.toThrow(/número de transacción/i);
    fixture.componentInstance.comprobante.setValue('123');
    await expect(fixture.componentInstance.confirmar()).rejects.toThrow(/número de transacción/i);
    fixture.componentInstance.comprobante.setValue(' tx-123456 ');
    await expect(fixture.componentInstance.confirmar()).resolves.toEqual({
      metodoPago: 'QR',
      comprobantePago: 'TX-123456',
    });
  });

  it('TARJETA simulada devuelve el paymentIntentId sin Stripe', async () => {
    const fixture = crear({
      crearPaymentIntent: vi.fn().mockReturnValue(of({
        ...intentReal('pk_test_mock'),
        simulated: true,
        paymentIntentId: 'pi_mock_1',
      })),
    });
    await expect(fixture.componentInstance.confirmar()).resolves.toEqual({
      metodoPago: 'TARJETA',
      paymentIntentId: 'pi_mock_1',
    });
  });

  it('TARJETA real no devuelve un intento sin confirmar cuando Stripe no está montado', async () => {
    const fixture = crear(
      {
        crearPaymentIntent: vi.fn().mockReturnValue(of(intentReal())),
      },
      { simulated: false, publicKey: 'pk_test_placeholder', currency: 'USD' },
    );

    await expect(fixture.componentInstance.confirmar()).rejects.toThrow(
      /Stripe Elements|Stripe no está configurado/i,
    );
  });
});

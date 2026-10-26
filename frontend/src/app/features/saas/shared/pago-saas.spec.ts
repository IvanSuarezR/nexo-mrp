import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { SaasApiService } from '../data/saas-api.service';
import { PlanSuscripcionResponse } from '../data/saas.models';
import { PagoSaasComponent } from './pago-saas';

const plan = { id: 2, nombre: 'BASICO', precioMensual: 29 } as PlanSuscripcionResponse;

function crear(api: Partial<SaasApiService>) {
  TestBed.configureTestingModule({
    imports: [PagoSaasComponent],
    providers: [{ provide: SaasApiService, useValue: api }],
  });
  const fixture = TestBed.createComponent(PagoSaasComponent);
  fixture.componentRef.setInput('plan', plan);
  fixture.componentRef.setInput('email', 'a@b.com');
  fixture.detectChanges();
  return fixture;
}

describe('PagoSaasComponent', () => {
  it('muestra la ayuda de tarjeta de prueba por defecto', () => {
    const fixture = crear({});
    expect(fixture.nativeElement.querySelector('[data-testid="ayuda-tarjeta"]')).toBeTruthy();
  });

  it('QR exige comprobante sin valor prellenado', async () => {
    const fixture = crear({
      getInfoQr: vi.fn().mockReturnValue(of({
        monto: 29, moneda: 'USD', banco: 'B', numeroCuenta: '1', titular: 'T', glosa: 'G', qrPayload: 'x',
      })),
    });
    fixture.componentInstance.seleccionar('QR');
    fixture.detectChanges();
    expect(fixture.componentInstance.comprobante.value).toBe('');
    await expect(fixture.componentInstance.confirmar()).rejects.toThrow(/comprobante/i);
    fixture.componentInstance.comprobante.setValue('TX-123456');
    await expect(fixture.componentInstance.confirmar()).resolves.toEqual({
      metodoPago: 'QR',
      comprobantePago: 'TX-123456',
    });
  });

  it('TARJETA simulada devuelve el paymentIntentId sin Stripe', async () => {
    const fixture = crear({
      crearPaymentIntent: vi.fn().mockReturnValue(of({ simulated: true, paymentIntentId: 'pi_mock_1' })),
    });
    await expect(fixture.componentInstance.confirmar()).resolves.toEqual({
      metodoPago: 'TARJETA',
      paymentIntentId: 'pi_mock_1',
    });
  });
});

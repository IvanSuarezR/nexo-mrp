import {
  HttpClient,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { MessageService } from 'primeng/api';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '@core/auth/auth.service';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor 402', () => {
  let http: HttpClient;
  let httpTesting: HttpTestingController;
  let router: { url: string; navigateByUrl: ReturnType<typeof vi.fn> };
  let messages: { add: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    router = { url: '/dashboard', navigateByUrl: vi.fn() };
    messages = { add: vi.fn() };

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: Router, useValue: router },
        { provide: MessageService, useValue: messages },
        {
          provide: AuthService,
          useValue: { token: () => null, hasRole: () => false, logout: vi.fn() },
        },
      ],
    });

    http = TestBed.inject(HttpClient);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  it('nunca envía X-Tenant-Id: ningún nivel cambia de empresa desde el navegador', () => {
    http.get('/api/articulos').subscribe();

    const req = httpTesting.expectOne('/api/articulos');
    expect(req.request.headers.has('X-Tenant-Id')).toBe(false);
    req.flush([]);
  });

  it('distingue un pago QR pendiente de verificación de un plan vencido', () => {
    http.get('/api/articulos').subscribe({ error: () => undefined });

    httpTesting.expectOne('/api/articulos').flush(
      { codigo: 'SUSCRIPCION_PENDIENTE_VERIFICACION' },
      { status: 402, statusText: 'Payment Required' },
    );

    expect(messages.add).toHaveBeenCalledWith(
      expect.objectContaining({
        severity: 'info',
        summary: 'Pago pendiente de verificación',
        detail: expect.stringContaining('pendiente de verificación'),
      }),
    );
    expect(router.navigateByUrl).toHaveBeenCalledWith('/administracion/suscripcion');
    httpTesting.verify();
  });

  it('mantiene el aviso de plan vencido cuando la suscripción está inactiva', () => {
    http.get('/api/articulos').subscribe({ error: () => undefined });

    httpTesting.expectOne('/api/articulos').flush(
      { codigo: 'SUSCRIPCION_INACTIVA' },
      { status: 402, statusText: 'Payment Required' },
    );

    expect(messages.add).toHaveBeenCalledWith(
      expect.objectContaining({
        severity: 'warn',
        summary: 'Suscripción inactiva',
        detail: 'Tu plan ha vencido o no está activo. Renueva tu suscripción.',
      }),
    );
    expect(router.navigateByUrl).toHaveBeenCalledWith('/administracion/suscripcion');
    httpTesting.verify();
  });
});

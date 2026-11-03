import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { reintentoInterceptor } from './reintento.interceptor';

describe('reintentoInterceptor', () => {
  let http: HttpClient;
  let httpTesting: HttpTestingController;

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([reintentoInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
    vi.useRealTimers();
  });

  it('reintenta una consulta si Cloud Run está relevando la instancia', () => {
    const recibido = vi.fn();
    http.get('/api/datos').subscribe(recibido);

    httpTesting.expectOne('/api/datos').flush('', { status: 429, statusText: 'Too Many Requests' });
    expect(recibido).not.toHaveBeenCalled();
    vi.advanceTimersByTime(1500);
    httpTesting.expectOne('/api/datos').flush('', { status: 503, statusText: 'Service Unavailable' });
    vi.advanceTimersByTime(3000);
    httpTesting.expectOne('/api/datos').flush({ ok: true });

    expect(recibido).toHaveBeenCalledWith({ ok: true });
  });

  it('se rinde tras dos reintentos y entrega el error', () => {
    const fallo = vi.fn();
    http.get('/api/datos').subscribe({ error: fallo });

    httpTesting.expectOne('/api/datos').flush('', { status: 429, statusText: 'Too Many Requests' });
    vi.advanceTimersByTime(1500);
    httpTesting.expectOne('/api/datos').flush('', { status: 429, statusText: 'Too Many Requests' });
    vi.advanceTimersByTime(3000);
    httpTesting.expectOne('/api/datos').flush('', { status: 429, statusText: 'Too Many Requests' });

    expect(fallo).toHaveBeenCalledTimes(1);
    expect(fallo.mock.calls[0][0].status).toBe(429);
  });

  it('no reintenta otros errores', () => {
    const fallo = vi.fn();
    http.get('/api/datos').subscribe({ error: fallo });

    httpTesting.expectOne('/api/datos').flush('', { status: 500, statusText: 'Server Error' });

    expect(fallo.mock.calls[0][0].status).toBe(500);
  });

  it('no repite lo que cambia datos: podría aplicarse dos veces', () => {
    const fallo = vi.fn();
    http.post('/api/datos', {}).subscribe({ error: fallo });

    httpTesting.expectOne('/api/datos').flush('', { status: 429, statusText: 'Too Many Requests' });
    vi.advanceTimersByTime(5000);

    expect(fallo.mock.calls[0][0].status).toBe(429);
  });
});

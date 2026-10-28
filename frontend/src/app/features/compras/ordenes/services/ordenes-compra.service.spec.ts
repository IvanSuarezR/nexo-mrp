import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { environment } from '@env/environment';
import { OrdenesCompraService } from './ordenes-compra.service';

describe('OrdenesCompraService', () => {
  let service: OrdenesCompraService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), OrdenesCompraService],
    });
    service = TestBed.inject(OrdenesCompraService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('envía filtros y paginación al listar órdenes pendientes', () => {
    service.listar(true, 2, 20).subscribe((page) => {
      expect(page.content).toEqual([]);
      expect(page.totalPages).toBe(0);
    });

    const request = http.expectOne(
      (req) => req.url === `${environment.apiUrl}/api/ordenes-compra`
        && req.params.get('pendientes') === 'true'
        && req.params.get('pagina') === '2'
        && req.params.get('tamano') === '20',
    );
    expect(request.request.method).toBe('GET');
    request.flush({ content: [], number: 2, size: 20, totalElements: 0, totalPages: 0, first: true, last: true });
  });

  it('envía la clave idempotente, almacén y cantidades de recepción sin alterar el contrato', () => {
    const body = {
      idAlmacen: 7,
      claveIdempotencia: 'idempotency-key',
      detalles: [{ idDetalle: 12, cantidad: 2.5 }],
    };
    service.recibir(4, body).subscribe((response) => {
      expect(response.id).toBe(19);
    });

    const request = http.expectOne(`${environment.apiUrl}/api/ordenes-compra/4/recepciones`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(body);
    request.flush({
      id: 19,
      idOrdenCompra: 4,
      idAlmacen: 7,
      nombreAlmacen: 'Principal',
      emailUsuario: 'almacen@test.local',
      claveIdempotencia: 'idempotency-key',
      recibidaEn: '2026-01-01T00:00:00Z',
      detalles: [],
    });
  });

  it('consulta recepciones previas para mantener trazabilidad', () => {
    service.listarRecepciones(4).subscribe((recepciones) => {
      expect(recepciones).toEqual([]);
    });
    const request = http.expectOne(`${environment.apiUrl}/api/ordenes-compra/4/recepciones`);
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });
});

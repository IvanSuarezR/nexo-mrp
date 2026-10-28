import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { TOKEN_KEY, USER_KEY } from '@core/auth/auth.service';
import { ProveedoresService } from '../../proveedores/services/proveedores.service';
import { OrdenesCompraService } from '../services/ordenes-compra.service';
import { RecepcionesPage } from './recepciones';

function seedSession(): void {
  const b64 = (value: object) =>
    btoa(JSON.stringify(value)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
  sessionStorage.setItem(
    TOKEN_KEY,
    `${b64({ alg: 'HS256' })}.${b64({ roles: ['ALMACENERO'], permisos: ['PROVEEDORES_CONSULTAR'] })}.sig`,
  );
  sessionStorage.setItem(
    USER_KEY,
    JSON.stringify({ id: '1', fullName: 'Almacenero', email: 'almacen@test.local', roles: ['ALMACENERO'] }),
  );
}

describe('RecepcionesPage', () => {
  let ordenesMock: Partial<OrdenesCompraService>;
  let proveedoresMock: Partial<ProveedoresService>;
  let messageServiceMock: MessageService;

  beforeEach(() => {
    sessionStorage.clear();
    seedSession();
    ordenesMock = {
      listar: vi.fn().mockReturnValue(of({
        content: [],
        number: 0,
        size: 20,
        totalElements: 0,
        totalPages: 0,
        first: true,
        last: true,
      })),
      obtener: vi.fn().mockReturnValue(of({})),
      listarRecepciones: vi.fn().mockReturnValue(of([])),
      getAlmacenes: vi.fn().mockReturnValue(of([])),
      crear: vi.fn().mockReturnValue(of({})),
      recibir: vi.fn().mockReturnValue(of({})),
    };
    proveedoresMock = {
      getProveedores: vi.fn().mockReturnValue(of([])),
      getArticulosDeProveedor: vi.fn().mockReturnValue(of([])),
    };
    messageServiceMock = { add: vi.fn(), clear: vi.fn() } as unknown as MessageService;
  });

  it('carga órdenes pendientes y distingue una respuesta vacía de error/carga', () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideRouter([]),
        { provide: OrdenesCompraService, useValue: ordenesMock },
        { provide: ProveedoresService, useValue: proveedoresMock },
        { provide: MessageService, useValue: messageServiceMock },
      ],
    });
    const fixture = TestBed.createComponent(RecepcionesPage);
    fixture.detectChanges();

    expect(ordenesMock.listar).toHaveBeenCalledWith(true, 0);
    expect(fixture.nativeElement.textContent).toContain('No hay órdenes pendientes de recepción.');
    expect(fixture.nativeElement.textContent).not.toContain('Cargando órdenes');
  });
});

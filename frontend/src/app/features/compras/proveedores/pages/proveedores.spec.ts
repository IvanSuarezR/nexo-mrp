import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { TOKEN_KEY, USER_KEY } from '@core/auth/auth.service';
import { ProveedorResponse } from '../models/proveedor.models';
import { ProveedoresService } from '../services/proveedores.service';
import { ProveedoresStore } from '../services/proveedores.store';
import { ProveedoresPage } from './proveedores';

const mockProveedor: ProveedorResponse = {
  id: 1,
  razonSocial: 'Acero Boliviano S.A.',
  contacto: 'Juan Pérez',
  telefono: '700-00000',
  email: 'ventas@acerobo.example',
  leadTimeDias: 5,
  activo: true,
};

function seedSession(roles: string[], permisos: string[]): void {
  const b64 = (o: object) =>
    btoa(JSON.stringify(o)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
  sessionStorage.setItem(TOKEN_KEY, `${b64({ alg: 'HS256' })}.${b64({ roles, permisos })}.sig`);
  sessionStorage.setItem(
    USER_KEY,
    JSON.stringify({ id: '1', fullName: 'Test User', email: 'test@example.com', roles }),
  );
}

describe('ProveedoresPage - Catálogo y Permisos (HU-25)', () => {
  let proveedoresServiceMock: Partial<ProveedoresService>;
  let confirmationServiceMock: ConfirmationService;
  let messageServiceMock: MessageService;

  function render(roles: string[], permisos: string[]) {
    seedSession(roles, permisos);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideRouter([]),
        { provide: ProveedoresService, useValue: proveedoresServiceMock },
        { provide: ConfirmationService, useValue: confirmationServiceMock },
        { provide: MessageService, useValue: messageServiceMock },
        ProveedoresStore,
      ],
    });
    const fixture = TestBed.createComponent(ProveedoresPage);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    sessionStorage.clear();
    proveedoresServiceMock = {
      getProveedores: vi.fn().mockReturnValue(of([mockProveedor])),
      desactivarProveedor: vi.fn().mockReturnValue(of(void 0)),
      activarProveedor: vi.fn().mockReturnValue(of({ ...mockProveedor, activo: true })),
      crearProveedor: vi.fn().mockReturnValue(of(mockProveedor)),
      actualizarProveedor: vi.fn().mockReturnValue(of(mockProveedor)),
      getArticulosDeProveedor: vi.fn().mockReturnValue(of([])),
      getArticulos: vi.fn().mockReturnValue(of([])),
      asociarArticulo: vi.fn().mockReturnValue(of({})),
      actualizarArticulo: vi.fn().mockReturnValue(of({})),
      quitarArticulo: vi.fn().mockReturnValue(of(void 0)),
    };
    confirmationServiceMock = {
      confirm: vi.fn().mockImplementation((options: { accept?: () => void }) => {
        options.accept?.();
        return confirmationServiceMock;
      }),
      close: vi.fn(),
    } as unknown as ConfirmationService;
    messageServiceMock = {
      add: vi.fn(),
      clear: vi.fn(),
    } as unknown as MessageService;
  });

  it('sin permisos de edición/creación/desactivación oculta las acciones protegidas', () => {
    const fixture = render(['COMPRADOR'], ['PROVEEDORES_CONSULTAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).not.toContain('Nuevo proveedor');
    expect(el.querySelector('button[aria-label="Editar proveedor"]')).toBeNull();
    expect(el.querySelector('button[aria-label="Desactivar proveedor"]')).toBeNull();
    expect(el.querySelector('button[aria-label="Ver detalle del proveedor"]')).not.toBeNull();
    expect(el.querySelector('button[aria-label="Artículos suministrados"]')).not.toBeNull();
  });

  it('con PROVEEDORES_CREAR muestra el botón "Nuevo proveedor"', () => {
    const fixture = render(['COMPRADOR'], ['PROVEEDORES_CONSULTAR', 'PROVEEDORES_CREAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).toContain('Nuevo proveedor');
    expect(el.querySelector('button .pi-plus')).not.toBeNull();
  });

  it('con PROVEEDORES_EDITAR muestra el botón editar en la tabla', () => {
    const fixture = render(['COMPRADOR'], ['PROVEEDORES_CONSULTAR', 'PROVEEDORES_EDITAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.querySelector('button[aria-label="Editar proveedor"]')).not.toBeNull();
    expect(el.querySelector('button[aria-label="Desactivar proveedor"]')).toBeNull();
  });

  it('con PROVEEDORES_DESACTIVAR muestra el botón desactivar en la tabla', () => {
    const fixture = render(['COMPRADOR'], ['PROVEEDORES_CONSULTAR', 'PROVEEDORES_DESACTIVAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.querySelector('button[aria-label="Desactivar proveedor"]')).not.toBeNull();
    expect(el.querySelector('button[aria-label="Editar proveedor"]')).toBeNull();
  });

  it('ADMINISTRADOR tiene acceso a todas las acciones', () => {
    const fixture = render(['ADMINISTRADOR'], []);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).toContain('Nuevo proveedor');
    expect(el.querySelector('button[aria-label="Editar proveedor"]')).not.toBeNull();
    expect(el.querySelector('button[aria-label="Desactivar proveedor"]')).not.toBeNull();
  });

  it('desactivar un proveedor dispara el servicio de baja lógica', () => {
    const fixture = render(['COMPRADOR'], ['PROVEEDORES_CONSULTAR', 'PROVEEDORES_DESACTIVAR']);
    const comp = fixture.componentInstance;

    comp.desactivar(mockProveedor);

    expect(confirmationServiceMock.confirm).toHaveBeenCalled();
    expect(proveedoresServiceMock.desactivarProveedor).toHaveBeenCalledWith(1);
    expect(messageServiceMock.add).toHaveBeenCalledWith(
      expect.objectContaining({ summary: 'Proveedor desactivado' }),
    );
  });

  it('reactivar un proveedor inactivo llama a activarProveedor', () => {
    const fixture = render(['COMPRADOR'], ['PROVEEDORES_CONSULTAR', 'PROVEEDORES_DESACTIVAR']);
    const comp = fixture.componentInstance;
    const inactivo = { ...mockProveedor, activo: false };

    comp.reactivar(inactivo);

    expect(confirmationServiceMock.confirm).toHaveBeenCalled();
    expect(proveedoresServiceMock.activarProveedor).toHaveBeenCalledWith(1);
    expect(messageServiceMock.add).toHaveBeenCalledWith(
      expect.objectContaining({ summary: 'Proveedor reactivado' }),
    );
  });

  it('limpiar filtros restablece los valores del store', () => {
    const fixture = render(['ADMINISTRADOR'], []);
    const comp = fixture.componentInstance;

    comp.onEstadoChange('ACTIVOS');
    expect(comp.store.estado()).toBe('ACTIVOS');

    comp.limpiarFiltros();
    expect(comp.store.estado()).toBe('TODOS');
    expect(comp.store.q()).toBe('');
    expect(comp.searchTerm()).toBe('');
  });
});

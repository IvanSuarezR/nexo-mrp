import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { AuthService } from '../../../core/auth/auth.service';
import { LoginResponse } from '../../../core/auth/auth.models';
import { SaasApiService } from '../data/saas-api.service';
import { PlanSuscripcionResponse } from '../data/saas.models';
import { RegistroEmpresaPage } from './registro-empresa';

function crear(api: Partial<SaasApiService>, consulta: Record<string, string> = {}) {
  const setSession = vi.fn();
  TestBed.configureTestingModule({
    imports: [RegistroEmpresaPage],
    providers: [
      provideRouter([]),
      { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap(consulta) } } },
      { provide: SaasApiService, useValue: api },
      { provide: AuthService, useValue: { setSession } },
    ],
  });
  const router = TestBed.inject(Router);
  const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
  const fixture = TestBed.createComponent(RegistroEmpresaPage);
  fixture.detectChanges();
  return { fixture, setSession, navigate };
}

function completarCampos(page: RegistroEmpresaPage, nit: string): void {
  page.form.patchValue({
    adminNombre: 'Carlos',
    adminApellido: 'Mendez',
    adminEmail: 'carlos@example.test',
    adminPassword: 'ClaveSegura123!',
    razonSocial: 'Industrias META',
    nit,
    ciudad: 'Cochabamba',
    correoEmpresa: 'Ventas@Meta.example.test',
    telefonoEmpresa: '+591 4 4123456',
  });
  // El NIT está en el segundo paso del registro: primero se validan los datos del administrador.
  page.avanzar();
}

describe('RegistroEmpresaPage NIT', () => {
  it('rechaza NIT vacío antes de consultar planes o registrar', () => {
    const api = { getPlanes: vi.fn(), registrarEmpresa: vi.fn() };
    const { fixture } = crear(api);
    completarCampos(fixture.componentInstance, '');

    fixture.componentInstance.enviarRegistro();
    fixture.detectChanges();

    expect(fixture.componentInstance.f.nit.invalid).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('El NIT es obligatorio.');
    expect(api.getPlanes).not.toHaveBeenCalled();
    expect(api.registrarEmpresa).not.toHaveBeenCalled();
  });

  it('rechaza letras o longitudes fuera del rango de 7 a 12 dígitos', () => {
    const api = { getPlanes: vi.fn(), registrarEmpresa: vi.fn() };
    const { fixture } = crear(api);
    completarCampos(fixture.componentInstance, '123AB67');

    fixture.componentInstance.enviarRegistro();
    fixture.detectChanges();

    expect(fixture.componentInstance.f.nit.invalid).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Ingresa solo dígitos, entre 7 y 12 caracteres.');
    expect(api.getPlanes).not.toHaveBeenCalled();
  });

  it('envía el NIT ingresado en el campo nit', () => {
    const login = { accessToken: 'token', tokenType: 'Bearer', expiresAt: '', user: { roles: [] } };
    const api = {
      getPlanes: vi.fn().mockReturnValue(of([{ id: 1, nombre: 'GRATIS' } as PlanSuscripcionResponse])),
      registrarEmpresa: vi.fn().mockReturnValue(of(login as unknown as LoginResponse)),
    };
    const { fixture, setSession, navigate } = crear(api);
    completarCampos(fixture.componentInstance, '1234567890');

    fixture.componentInstance.enviarRegistro();

    expect(api.registrarEmpresa).toHaveBeenCalledWith(expect.objectContaining({ nit: '1234567890' }));
    expect(setSession).toHaveBeenCalledWith(login);
    expect(navigate).toHaveBeenCalledWith(['/dashboard']);
  });

  it('con un plan de pago elegido, registra la prueba y lleva a pagar ese plan', () => {
    const login = { accessToken: 'token', tokenType: 'Bearer', expiresAt: '', user: { roles: [] } };
    const api = {
      getPlanes: vi.fn().mockReturnValue(of([
        { id: 1, nombre: 'GRATIS', precioMensual: 0 },
        { id: 2, nombre: 'INTERMEDIO', precioMensual: 49, precioAnual: 470.4 },
      ] as PlanSuscripcionResponse[])),
      registrarEmpresa: vi.fn().mockReturnValue(of(login as unknown as LoginResponse)),
    };
    const { fixture, navigate } = crear(api, { planId: '2', periodo: 'ANUAL' });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Plan elegido: INTERMEDIO · USD 470.40 / año');
    completarCampos(fixture.componentInstance, '1234567890');
    fixture.componentInstance.enviarRegistro();

    expect(api.registrarEmpresa).toHaveBeenCalledWith(expect.objectContaining({ planId: 1 }));
    expect(navigate).toHaveBeenCalledWith(['/administracion/suscripcion'], {
      queryParams: { plan: 2, periodo: 'ANUAL' },
    });
  });

  it('envía la ciudad, el correo y el teléfono de la empresa', () => {
    const login = { accessToken: 'token', tokenType: 'Bearer', expiresAt: '', user: { roles: [] } };
    const api = {
      getPlanes: vi.fn().mockReturnValue(of([{ id: 1, nombre: 'GRATIS' } as PlanSuscripcionResponse])),
      registrarEmpresa: vi.fn().mockReturnValue(of(login as unknown as LoginResponse)),
    };
    const { fixture } = crear(api);
    completarCampos(fixture.componentInstance, '1234567890');

    fixture.componentInstance.enviarRegistro();

    expect(api.registrarEmpresa).toHaveBeenCalledWith(expect.objectContaining({
      ciudad: 'Cochabamba',
      correoEmpresa: 'ventas@meta.example.test',
      telefonoEmpresa: '+591 4 4123456',
    }));
  });

  it('exige la ciudad y un correo y teléfono válidos de la empresa', () => {
    const api = { getPlanes: vi.fn(), registrarEmpresa: vi.fn() };
    const { fixture } = crear(api);
    completarCampos(fixture.componentInstance, '1234567890');
    fixture.componentInstance.form.patchValue({ ciudad: '', correoEmpresa: 'no-es-correo', telefonoEmpresa: 'llamar' });

    fixture.componentInstance.enviarRegistro();
    fixture.detectChanges();

    const texto = fixture.nativeElement.textContent;
    expect(texto).toContain('Indica la ciudad de la empresa.');
    expect(texto).toContain('Ingresa un correo válido.');
    expect(texto).toContain('Usa dígitos, espacios, +, - o paréntesis (mínimo 6).');
    expect(api.getPlanes).not.toHaveBeenCalled();
  });

  it('muestra junto al campo el conflicto de NIT o correo devuelto por el backend', () => {
    const api = {
      getPlanes: vi.fn().mockReturnValue(of([{ id: 1, nombre: 'GRATIS' } as PlanSuscripcionResponse])),
      registrarEmpresa: vi.fn().mockReturnValue(throwError(() => new HttpErrorResponse({
        status: 409,
        error: { message: 'El NIT o el correo ya están registrados' },
      }))),
    };
    const { fixture } = crear(api);
    completarCampos(fixture.componentInstance, '1234567890');

    fixture.componentInstance.enviarRegistro();
    fixture.detectChanges();

    expect(fixture.componentInstance.nitErrorMensaje()).toContain('El NIT o el correo ya están registrados');
    expect(fixture.componentInstance.errorMensaje()).toBeNull();
  });
});

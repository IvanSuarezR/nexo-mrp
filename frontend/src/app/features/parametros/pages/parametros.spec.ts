import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '../../../core/auth/auth.service';
import { ConfiguracionService } from '../services/configuracion.service';
import { Parametros } from './parametros';

describe('Parametros Component', () => {
  let component: Parametros;
  let mockConfigService: any;
  let mockAuthService: any;

  const mockConfigData = {
    id: 1,
    horizonteSemanas: 16,
    unidadTiempoDefecto: 'SEMANA',
    moneda: 'BOB',
    creadoEn: '2026-10-01T10:00:00Z',
    actualizadoEn: '2026-10-05T15:30:00Z',
  };

  beforeEach(async () => {
    mockConfigService = {
      getConfiguracion: vi.fn().mockReturnValue(of(mockConfigData)),
      updateConfiguracion: vi.fn().mockReturnValue(of(mockConfigData)),
    };

    mockAuthService = {
      hasAnyRole: vi.fn().mockReturnValue(true),
    };

    await TestBed.configureTestingModule({
      imports: [Parametros],
      providers: [
        provideRouter([]),
        { provide: ConfiguracionService, useValue: mockConfigService },
        { provide: AuthService, useValue: mockAuthService },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(Parametros);
    component = fixture.componentInstance;
  });

  it('debe cargar la configuración inicial correctamente', () => {
    component.ngOnInit();

    expect(mockConfigService.getConfiguracion).toHaveBeenCalled();
    expect(component.configuracion()).toEqual(mockConfigData);
    expect(component.formHorizonte()).toBe(16);
    expect(component.formUnidadTiempo()).toBe('SEMANA');
    expect(component.formMoneda()).toBe('BOB');
    expect(component.isLoading()).toBe(false);
  });

  it('debe validar que el horizonte sea un entero >= 1', () => {
    component.ngOnInit();
    expect(component.isValid()).toBe(true);

    component.onHorizonteChange(0);
    expect(component.errorHorizonte()).toBe(
      'El horizonte debe ser un número entero mayor o igual a 1 semana.'
    );
    expect(component.isValid()).toBe(false);

    component.onHorizonteChange(12);
    expect(component.errorHorizonte()).toBeNull();
    expect(component.isValid()).toBe(true);
  });

  it('debe detectar cambios pendientes (isDirty)', () => {
    component.ngOnInit();
    expect(component.isDirty()).toBe(false);

    component.onHorizonteChange(24);
    expect(component.isDirty()).toBe(true);

    component.cancelarCambios();
    expect(component.isDirty()).toBe(false);
    expect(component.formHorizonte()).toBe(16);
  });

  it('debe restablecer valores por defecto (12 semanas, SEMANA, BOB)', () => {
    component.ngOnInit();
    component.onHorizonteChange(30);
    component.onMonedaChange('USD');

    component.restablecerValoresPorDefecto();
    expect(component.formHorizonte()).toBe(12);
    expect(component.formUnidadTiempo()).toBe('SEMANA');
    expect(component.formMoneda()).toBe('BOB');
  });

  it('debe guardar cambios y emitir mensaje de éxito', () => {
    component.ngOnInit();
    component.onHorizonteChange(20);

    const updatedData = { ...mockConfigData, horizonteSemanas: 20 };
    mockConfigService.updateConfiguracion.mockReturnValue(of(updatedData));

    component.guardarConfiguracion();

    expect(mockConfigService.updateConfiguracion).toHaveBeenCalledWith({
      horizonteSemanas: 20,
      unidadTiempoDefecto: 'SEMANA',
      moneda: 'BOB',
    });
    expect(component.configuracion()?.horizonteSemanas).toBe(20);
    expect(component.toastMessage()?.type).toBe('success');
  });

  it('debe manejar errores de actualización conservando los valores del formulario', () => {
    component.ngOnInit();
    component.onHorizonteChange(25);

    mockConfigService.updateConfiguracion.mockReturnValue(
      throwError(() => ({ error: { message: 'Error de prueba' } }))
    );

    component.guardarConfiguracion();

    expect(component.formHorizonte()).toBe(25);
    expect(component.toastMessage()?.type).toBe('error');
    expect(component.toastMessage()?.text).toBe('Error de prueba');
  });
});

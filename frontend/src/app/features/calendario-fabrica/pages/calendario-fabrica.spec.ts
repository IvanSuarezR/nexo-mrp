import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '../../../core/auth/auth.service';
import { CalendarioResponse } from '../models/calendario-fabrica.model';
import { CalendarioFabricaService } from '../services/calendario-fabrica.service';
import { CalendarioFabrica } from './calendario-fabrica';

describe('CalendarioFabrica Component', () => {
  let component: CalendarioFabrica;
  let mockCalService: any;
  let mockAuthService: any;

  const mockDias: CalendarioResponse[] = [
    {
      id: 10,
      fecha: '2026-11-02',
      esLaborable: false,
      motivoNoLaborable: 'Todos los Santos',
    },
    {
      id: 11,
      fecha: '2026-11-15',
      esLaborable: true,
      motivoNoLaborable: null,
    },
  ];

  beforeEach(async () => {
    mockCalService = {
      getCalendario: vi.fn().mockReturnValue(of(mockDias)),
      createDia: vi.fn().mockImplementation((req) => of({ id: 99, ...req })),
      updateDia: vi.fn().mockImplementation((id, req) => of({ id, fecha: '2026-11-02', ...req })),
      deleteDia: vi.fn().mockReturnValue(of(undefined)),
    };

    mockAuthService = {
      hasAnyRole: vi.fn().mockReturnValue(true),
    };

    await TestBed.configureTestingModule({
      imports: [CalendarioFabrica],
      providers: [
        provideRouter([]),
        { provide: CalendarioFabricaService, useValue: mockCalService },
        { provide: AuthService, useValue: mockAuthService },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(CalendarioFabrica);
    component = fixture.componentInstance;

    component.anioActual.set(2026);
    component.mesActual.set(11);
  });

  it('debe cargar los días del rango y computar la cuadrícula mensual', () => {
    component.ngOnInit();

    expect(mockCalService.getCalendario).toHaveBeenCalled();
    expect(component.registros()).toEqual(mockDias);
    expect(component.isLoading()).toBe(false);

    const grid = component.diasGrid();
    expect(grid.length).toBeGreaterThanOrEqual(28);

    const diaFeriado = grid.find((d) => d.fechaIso === '2026-11-02');
    expect(diaFeriado).toBeDefined();
    expect(diaFeriado?.esLaborable).toBe(false);
    expect(diaFeriado?.motivo).toBe('Todos los Santos');
    expect(diaFeriado?.tieneRegistro).toBe(true);

    const diaSinRegistro = grid.find((d) => d.fechaIso === '2026-11-03');
    expect(diaSinRegistro).toBeDefined();
    expect(diaSinRegistro?.esLaborable).toBe(true);
    expect(diaSinRegistro?.tieneRegistro).toBe(false);
  });

  it('debe cambiar de mes y recargar datos', () => {
    component.ngOnInit();
    component.cambiarMes(1);

    expect(component.mesActual()).toBe(12);
    expect(component.anioActual()).toBe(2026);
    expect(mockCalService.getCalendario).toHaveBeenCalledTimes(2);
  });

  it('debe seleccionar un día existente y habilitar modo edición', () => {
    component.ngOnInit();
    const diaGrid = component.diasGrid().find((d) => d.fechaIso === '2026-11-02')!;

    component.seleccionarDiaDesdeGrid(diaGrid);

    expect(component.isEditing()).toBe(true);
    expect(component.editingId()).toBe(10);
    expect(component.formFecha()).toBe('2026-11-02');
    expect(component.formEsLaborable()).toBe(false);
    expect(component.formMotivo()).toBe('Todos los Santos');
  });

  it('debe registrar un nuevo día exitosamente', () => {
    component.ngOnInit();
    component.abrirCrearNuevo();
    component.onFechaFormChange('2026-11-20');
    component.onEsLaborableFormChange(false);
    component.onMotivoFormChange('Día no laborable especial');

    component.guardarDia();

    expect(mockCalService.createDia).toHaveBeenCalledWith({
      fecha: '2026-11-20',
      esLaborable: false,
      motivoNoLaborable: 'Día no laborable especial',
    });
    expect(component.toastMessage()?.type).toBe('success');
  });

  it('debe manejar error 409 de fecha duplicada mostrando mensaje claro', () => {
    component.ngOnInit();
    component.abrirCrearNuevo();
    component.onFechaFormChange('2026-11-02');
    component.onEsLaborableFormChange(false);
    component.onMotivoFormChange('Duplicado');

    mockCalService.createDia.mockReturnValue(
      throwError(() => ({
        status: 409,
        error: { message: 'Ya existe una entrada en el calendario para la fecha: 2026-11-02' },
      }))
    );

    component.guardarDia();

    expect(component.errorFecha()).toBe(
      'Ya existe una entrada en el calendario para la fecha: 2026-11-02'
    );
    expect(component.toastMessage()?.type).toBe('error');
  });

  it('debe eliminar un día tras confirmación', () => {
    component.ngOnInit();
    const item = mockDias[0];
    component.solicitarEliminar(item);
    expect(component.itemParaEliminar()).toEqual(item);

    component.confirmarEliminar();

    expect(mockCalService.deleteDia).toHaveBeenCalledWith(10);
    expect(component.itemParaEliminar()).toBeNull();
    expect(component.toastMessage()?.type).toBe('success');
  });
});

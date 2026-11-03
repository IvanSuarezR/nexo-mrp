import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ConfirmationService, MessageService } from 'primeng/api';
import { AuthService } from '@core/auth/auth.service';
import { CalendarioResponse } from '../models/calendario-fabrica.model';
import { CalendarioFabricaService } from '../services/calendario-fabrica.service';
import { CalendarioStore } from '../services/calendario.store';
import { CalendarioFabrica } from './calendario-fabrica';

describe('CalendarioFabrica Component', () => {
  let component: CalendarioFabrica;
  let store: CalendarioStore;
  let mockCalService: any;
  let mockAuthService: any;
  let confirmationService: ConfirmationService;
  let messageService: MessageService;

  const mockDias: CalendarioResponse[] = [
    {
      id: 10,
      fecha: '2026-11-02',
      esLaborable: false,
      motivoNoLaborable: 'Todos los Santos',
    },
    {
      id: 11,
      fecha: '2026-11-14', // Sábado laborable especial
      esLaborable: true,
      motivoNoLaborable: null,
    },
  ];

  beforeEach(async () => {
    mockCalService = {
      getSemanaLaboral: vi.fn().mockReturnValue(of({ diasLaborables: null })),
      getCalendario: vi.fn().mockReturnValue(of(mockDias)),
      createDia: vi.fn().mockImplementation((req) => of({ id: 99, ...req })),
      updateDia: vi.fn().mockImplementation((id, req) =>
        of({ id, fecha: '2026-11-02', ...req })
      ),
      deleteDia: vi.fn().mockReturnValue(of(undefined)),
    };

    mockAuthService = {
      hasPermission: vi.fn().mockReturnValue(true),
      hasAnyRole: vi.fn().mockReturnValue(true),
    };

    await TestBed.configureTestingModule({
      imports: [CalendarioFabrica],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        ConfirmationService,
        MessageService,
        { provide: CalendarioFabricaService, useValue: mockCalService },
        { provide: AuthService, useValue: mockAuthService },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(CalendarioFabrica);
    component = fixture.componentInstance;
    store = TestBed.inject(CalendarioStore);
    confirmationService = TestBed.inject(ConfirmationService);
    messageService = TestBed.inject(MessageService);

    // Fijar mes en noviembre 2026 para consistencia en las pruebas
    store.fechaVisible.set(new Date(2026, 10, 1, 12, 0, 0));
  });

  it('debe inicializarse y cargar excepciones del mes visible', () => {
    component.ngOnInit();

    expect(mockCalService.getCalendario).toHaveBeenCalled();
    expect(store.excepciones().length).toBe(2);
    expect(store.loading()).toBe(false);
  });

  it('debe computar la cuadrícula mensual y el resumen del mes', () => {
    component.ngOnInit();

    const grid = store.diasMesGrid();
    expect(grid.length).toBeGreaterThanOrEqual(28);

    const diaFeriado = grid.find((d) => d.fechaIso === '2026-11-02');
    expect(diaFeriado).toBeDefined();
    expect(diaFeriado?.esLaborable).toBe(false);
    expect(diaFeriado?.motivo).toBe('Todos los Santos');
    expect(diaFeriado?.tieneExcepcion).toBe(true);

    const resumen = store.resumenMes();
    expect(resumen.diasNoLaborables).toBeGreaterThanOrEqual(1);
    expect(resumen.diasLaborales).toBeGreaterThan(0);
  });

  it('debe cambiar de vista (mes, semana, lista)', () => {
    component.ngOnInit();

    component.onVistaChange('semana');
    expect(store.vistaActiva()).toBe('semana');
    expect(store.diasSemanaGrid().length).toBe(7);

    component.onVistaChange('lista');
    expect(store.vistaActiva()).toBe('lista');
    expect(store.excepcionesMesLista().length).toBe(2);
  });

  it('debe abrir modal de registro y guardar día especial', () => {
    const toastSpy = vi.spyOn(messageService, 'add');
    component.ngOnInit();

    component.abrirCrear('2026-11-20');
    expect(component.showDialog()).toBe(true);
    expect(component.fechaInicialModal()).toBe('2026-11-20');

    component.guardarDiaEspecial({
      payload: {
        fecha: '2026-11-20',
        esLaborable: false,
        motivoNoLaborable: 'Feriado adicional',
      },
    });

    expect(mockCalService.createDia).toHaveBeenCalled();
    expect(toastSpy).toHaveBeenCalledWith(
      expect.objectContaining({
        severity: 'success',
        summary: 'Día especial registrado',
      })
    );
    expect(component.showDialog()).toBe(false);
  });

  it('debe abrir modal de edición y actualizar día especial', () => {
    const toastSpy = vi.spyOn(messageService, 'add');
    component.ngOnInit();

    const item = mockDias[0];
    component.abrirEditar(item);
    expect(component.showDialog()).toBe(true);
    expect(component.itemSeleccionado()).toEqual(item);

    component.guardarDiaEspecial({
      id: item.id,
      payload: {
        esLaborable: true,
        motivoNoLaborable: null,
      },
    });

    expect(mockCalService.updateDia).toHaveBeenCalledWith(10, {
      esLaborable: true,
      motivoNoLaborable: null,
    });
    expect(toastSpy).toHaveBeenCalledWith(
      expect.objectContaining({
        severity: 'success',
        summary: 'Día especial actualizado',
      })
    );
  });

  it('debe confirmar y eliminar un día especial', () => {
    const confirmSpy = vi
      .spyOn(confirmationService, 'confirm')
      .mockImplementation((opts: any) => {
        opts.accept();
        return confirmationService;
      });
    const toastSpy = vi.spyOn(messageService, 'add');

    component.ngOnInit();
    const item = mockDias[0];
    component.confirmarEliminar(item);

    expect(confirmSpy).toHaveBeenCalled();
    expect(mockCalService.deleteDia).toHaveBeenCalledWith(item.id);
    expect(toastSpy).toHaveBeenCalledWith(
      expect.objectContaining({
        severity: 'success',
        summary: 'Día especial eliminado',
      })
    );
  });
});

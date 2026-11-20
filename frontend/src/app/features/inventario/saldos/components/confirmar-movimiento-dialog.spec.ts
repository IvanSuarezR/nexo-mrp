import { ComponentFixture, TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { ConfirmarMovimientoDialog, ConfirmarMovimientoData } from './confirmar-movimiento-dialog';
import { SalidaFefoPreviewResponse } from '@shared/models/lote.model';

describe('ConfirmarMovimientoDialog (HU-14 Vista previa FEFO)', () => {
  let fixture: ComponentFixture<ConfirmarMovimientoDialog>;
  let component: ConfirmarMovimientoDialog;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ConfirmarMovimientoDialog],
    }).compileComponents();

    fixture = TestBed.createComponent(ConfirmarMovimientoDialog);
    component = fixture.componentInstance;
  });

  it('permite confirmar salidas estándar sin trazabilidad por lotes', () => {
    fixture.componentRef.setInput('visible', true);
    fixture.componentRef.setInput('data', {
      tipo: 'SALIDA',
      cantidad: 15,
      unidad: 'un',
      codigoArticulo: 'ART-NORMAL',
      nombreAlmacen: 'Almacén Central',
      saldoActual: 50,
      saldoResultante: 35,
      fefoActivo: false,
    } as ConfirmarMovimientoData);

    fixture.detectChanges();

    expect(component.puedeConfirmar()).toBe(false); // No está deshabilitado
  });

  it('renderiza la vista previa FEFO y permite confirmar si la disponibilidad es suficiente', () => {
    const preview: SalidaFefoPreviewResponse = {
      idArticulo: 10,
      idAlmacen: 1,
      cantidadSolicitada: 40,
      cantidadTotalAsignada: 40,
      cantidadDisponibleAlmacen: 80,
      suficiente: true,
      asignaciones: [
        {
          idLote: 101,
          numeroLote: 'LOTE-001',
          fechaVencimiento: '2026-12-31',
          estadoLote: 'ACTIVO',
          saldoDisponibleLote: 25,
          cantidadAExtraer: 25,
        },
        {
          idLote: 102,
          numeroLote: 'LOTE-002',
          fechaVencimiento: null,
          estadoLote: 'ACTIVO',
          saldoDisponibleLote: 55,
          cantidadAExtraer: 15,
        },
      ],
    };

    fixture.componentRef.setInput('visible', true);
    fixture.componentRef.setInput('data', {
      tipo: 'SALIDA',
      cantidad: 40,
      unidad: 'kg',
      codigoArticulo: 'PROD-001',
      nombreAlmacen: 'Almacén Principal',
      saldoActual: 80,
      saldoResultante: 40,
      fefoActivo: true,
      previewFefo: preview,
    } as ConfirmarMovimientoData);

    fixture.detectChanges();

    expect(component.puedeConfirmar()).toBe(false); // Habilitado para confirmar
    const nativeElement = fixture.nativeElement as HTMLElement;
    expect(nativeElement.textContent).toContain('LOTE-001');
    expect(nativeElement.textContent).toContain('LOTE-002');
    expect(nativeElement.textContent).toContain('Sin vencimiento');
    expect(nativeElement.textContent).toContain('Coincidencia exacta');
  });

  it('impide la confirmación si la disponibilidad en lotes aptos es insuficiente', () => {
    const previewInsuficiente: SalidaFefoPreviewResponse = {
      idArticulo: 10,
      idAlmacen: 1,
      cantidadSolicitada: 50,
      cantidadTotalAsignada: 30,
      cantidadDisponibleAlmacen: 30,
      suficiente: false,
      asignaciones: [
        {
          idLote: 201,
          numeroLote: 'LOTE-ESC-1',
          fechaVencimiento: '2027-01-01',
          estadoLote: 'ACTIVO',
          saldoDisponibleLote: 30,
          cantidadAExtraer: 30,
        },
      ],
    };

    fixture.componentRef.setInput('visible', true);
    fixture.componentRef.setInput('data', {
      tipo: 'SALIDA',
      cantidad: 50,
      unidad: 'un',
      codigoArticulo: 'PROD-001',
      nombreAlmacen: 'Almacén Principal',
      saldoActual: 30,
      saldoResultante: -20,
      fefoActivo: true,
      previewFefo: previewInsuficiente,
    } as ConfirmarMovimientoData);

    fixture.detectChanges();

    // Debe bloquear la confirmación
    expect(component.puedeConfirmar()).toBe(true); // Deshabilitado
    const nativeElement = fixture.nativeElement as HTMLElement;
    expect(nativeElement.textContent).toContain('Existencias aptas insuficientes');
    expect(nativeElement.textContent).toContain('Saldo insuficiente');
  });
});

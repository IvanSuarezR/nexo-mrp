import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { SaasApiService } from '../../data/saas-api.service';
import { ReportePlataformaResponse, TenantResumenDto } from '../../data/saas.models';
import { TenantsDashboard } from './tenants-dashboard';

function empresa(id: number, razonSocial: string, plan: string, estado: string, ciudad: string): TenantResumenDto {
  return {
    idEmpresa: id,
    razonSocial,
    nit: `${1000000 + id}`,
    ciudad,
    correoContacto: `contacto${id}@empresa.test`,
    telefono: '70000000',
    fechaRegistro: '2026-10-01',
    adminNombre: 'Admin',
    adminEmail: `admin${id}@empresa.test`,
    planActual: plan,
    periodicidad: 'MENSUAL',
    estadoSuscripcion: estado,
    fechaVencimiento: null,
    totalUsuarios: 2,
    totalArticulos: 10,
  };
}

const reporte: ReportePlataformaResponse = {
  fecha: '2026-10-28',
  empresas: 2,
  empresasActivas: 1,
  usuarios: 4,
  articulos: 20,
  ingresoMensualEstimado: 18,
  vencenEn30Dias: 1,
  nuevasEn30Dias: 2,
  porPlan: [
    { clave: 'GRATIS', empresas: 1 },
    { clave: 'BASICO', empresas: 1 },
  ],
  porEstado: [
    { clave: 'ACTIVA', empresas: 1 },
    { clave: 'SUSPENDIDA', empresas: 1 },
  ],
};

function crear() {
  const api = {
    getTenantsSuperAdmin: vi.fn().mockReturnValue(
      of([
        empresa(1, 'Industrias Norte', 'GRATIS', 'ACTIVA', 'Tarija'),
        empresa(2, 'Muebles Sur', 'BASICO', 'SUSPENDIDA', 'Sucre'),
      ]),
    ),
    getReportePlataforma: vi.fn().mockReturnValue(of(reporte)),
    exportarReportePlataforma: vi.fn().mockReturnValue(of(new Blob(['reporte']))),
  };
  TestBed.configureTestingModule({
    imports: [TenantsDashboard],
    providers: [provideRouter([]), MessageService, ConfirmationService, { provide: SaasApiService, useValue: api }],
  });
  const fixture = TestBed.createComponent(TenantsDashboard);
  fixture.detectChanges();
  return { fixture, api };
}

function evento(valor: string): Event {
  return { target: { value: valor } } as unknown as Event;
}

describe('TenantsDashboard', () => {
  afterEach(() => vi.restoreAllMocks());

  it('muestra los indicadores de la plataforma por plan y por estado', () => {
    const { fixture, api } = crear();
    const texto = fixture.nativeElement.textContent as string;

    expect(api.getReportePlataforma).toHaveBeenCalled();
    expect(texto).toContain('USD 18.00');
    expect(texto).toContain('Empresas por plan');
    expect(texto).toContain('Suscripciones por estado');
    expect(texto).toContain('Tarija');
  });

  it('filtra la tabla y el reporte con los mismos criterios', () => {
    const { fixture, api } = crear();
    const consola = fixture.componentInstance;

    consola.filtrarPlan(evento('BASICO'));
    fixture.detectChanges();

    expect(consola.tenantsFiltrados().map((t) => t.razonSocial)).toEqual(['Muebles Sur']);
    expect(api.getReportePlataforma).toHaveBeenLastCalledWith(expect.objectContaining({ plan: 'BASICO' }));

    consola.filtrarPlan(evento(''));
    consola.buscar(evento('tarija'));
    expect(consola.tenantsFiltrados().map((t) => t.razonSocial)).toEqual(['Industrias Norte']);
  });

  it('exporta a Excel y PDF con los filtros aplicados', () => {
    const { fixture, api } = crear();
    vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:reporte');
    vi.spyOn(URL, 'revokeObjectURL').mockReturnValue(undefined);
    const clic = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockReturnValue(undefined);
    const consola = fixture.componentInstance;

    consola.filtrarEstado(evento('ACTIVA'));
    consola.exportar('xlsx');
    consola.exportar('pdf');

    expect(api.exportarReportePlataforma).toHaveBeenCalledWith('xlsx', expect.objectContaining({ estado: 'ACTIVA' }));
    expect(api.exportarReportePlataforma).toHaveBeenCalledWith('pdf', expect.objectContaining({ estado: 'ACTIVA' }));
    expect(clic).toHaveBeenCalledTimes(2);
    expect(consola.exportando()).toBeNull();
  });
});

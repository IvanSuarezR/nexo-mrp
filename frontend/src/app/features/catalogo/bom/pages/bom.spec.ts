import { provideHttpClient } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ConfirmationService, MessageService } from 'primeng/api';
// TODO: quitar en FASE 5 (mismo dominio catalogo)
import { ArticulosService } from '../../articulos/services/articulos.service';
import { EstadoBom, ExplosionNodoResponse, ImplosionItemResponse } from '@shared/models/explosion.model';
import { BomResponse } from '../models/bom.model';
import { BomService } from '../services/bom.service';
import { Bom } from './bom';

const mockBom: BomResponse = {
  id: 1,
  idArticulo: 10,
  codigoArticulo: 'BIC-001',
  descripcionArticulo: 'Bicicleta de Montaña',
  fecha: '2026-03-24',
  estado: 'ACTIVO',
  componentes: [
    {
      id: 101,
      idComponente: 20,
      codigoComponente: 'CUA-001',
      descripcionComponente: 'Cuadro de Aluminio',
      unidadMedidaComponente: 'u',
      cantidad: 1,
      merma: 2,
    },
  ],
};

const mockExplosion: ExplosionNodoResponse = {
  nivel: 0,
  idArticulo: 10,
  codigo: 'BIC-001',
  descripcion: 'Bicicleta de Montaña',
  unidadMedida: 'u',
  cantidadPorUnidad: 1,
  merma: 0,
  cantidadRequeridaAcumulada: 1,
  leadTime: 3,
  lowLevelCode: 0,
  componentes: [
    {
      nivel: 1,
      idArticulo: 20,
      codigo: 'CUA-001',
      descripcion: 'Cuadro de Aluminio',
      unidadMedida: 'u',
      cantidadPorUnidad: 1,
      merma: 2,
      cantidadRequeridaAcumulada: 1.02,
      leadTime: 2,
      lowLevelCode: 1,
      componentes: [],
    },
  ],
};

const mockImplosion: ImplosionItemResponse[] = [
  {
    idBom: 1,
    idArticuloPadre: 10,
    codigoPadre: 'BIC-001',
    descripcionPadre: 'Bicicleta de Montaña',
    cantidadRequerida: 1,
    merma: 2,
    estadoBom: 'ACTIVO',
  },
];

function seedSession(roles: string[], permisos: string[]): void {
  const b64 = (o: object) =>
    btoa(JSON.stringify(o))
      .replace(/=+$/, '')
      .replace(/\+/g, '-')
      .replace(/\//g, '_');
  sessionStorage.setItem('nexomrp.accessToken', `${b64({ alg: 'HS256' })}.${b64({ roles, permisos })}.sig`);
  sessionStorage.setItem(
    'nexomrp.currentUser',
    JSON.stringify({ id: '1', fullName: 'Test User', email: 'test@nexo.local', roles }),
  );
}

describe('Bom - Componente de Estructuras (BOM)', () => {
  let bomServiceMock: Record<string, ReturnType<typeof vi.fn>>;
  let articulosServiceMock: Record<string, ReturnType<typeof vi.fn>>;
  let messageService: MessageService;
  let confirmationService: ConfirmationService;

  beforeEach(() => {
    sessionStorage.clear();
    bomServiceMock = {
      listBoms: vi.fn().mockReturnValue(of([mockBom])),
      getBom: vi.fn().mockReturnValue(of(mockBom)),
      createBom: vi.fn().mockReturnValue(of(mockBom)),
      updateBom: vi.fn().mockReturnValue(of(mockBom)),
      disableBom: vi.fn().mockReturnValue(of(void 0)),
      getExplosion: vi.fn().mockReturnValue(of(mockExplosion)),
      getImplosion: vi.fn().mockReturnValue(of(mockImplosion)),
    };
    articulosServiceMock = {
      getArticulos: vi.fn().mockReturnValue(of([
        { id: 10, codigo: 'BIC-001', descripcion: 'Bicicleta de Montaña', activo: true, tipo: 'PRODUCTO_TERMINADO' },
        { id: 20, codigo: 'CUA-001', descripcion: 'Cuadro de Aluminio', activo: true, tipo: 'COMPONENTE' },
      ])),
    };
  });

  function render(roles: string[], permisos: string[]) {
    seedSession(roles, permisos);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideRouter([]),
        MessageService,
        ConfirmationService,
        { provide: BomService, useValue: bomServiceMock },
        { provide: ArticulosService, useValue: articulosServiceMock },
      ],
    });
    const fixture = TestBed.createComponent(Bom);
    messageService = TestBed.inject(MessageService);
    confirmationService = TestBed.inject(ConfirmationService);
    fixture.detectChanges();
    return fixture;
  }

  it('carga la lista de estructuras y selecciona la primera por defecto', () => {
    const fixture = render(['ADMINISTRADOR'], []);
    const comp = fixture.componentInstance;
    expect(bomServiceMock['listBoms']).toHaveBeenCalled();
    expect(comp.boms().length).toBe(1);
    expect(comp.selectedBom()?.id).toBe(1);
    expect(comp.explosionTreeNodes().length).toBeGreaterThan(0);
  });

  it('con permisos BOM_CONSULTAR oculta el botón de crear estructura', () => {
    const fixture = render(['PLANIFICADOR'], ['BOM_CONSULTAR']);
    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).not.toContain('Nueva estructura');
  });

  it('con permisos BOM_CREAR muestra el botón de crear estructura', () => {
    const fixture = render(['PLANIFICADOR'], ['BOM_CREAR', 'BOM_CONSULTAR']);
    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('Nueva estructura');
  });

  it('filtra estructuras por término de búsqueda y estado', () => {
    const fixture = render(['ADMINISTRADOR'], []);
    const comp = fixture.componentInstance;

    comp.filtroTextoInput.set('BIC');
    comp.aplicarFiltros();
    expect(comp.bomsFiltradas().length).toBe(1);

    comp.filtroTextoInput.set('INEXISTENTE');
    comp.aplicarFiltros();
    expect(comp.bomsFiltradas().length).toBe(0);

    comp.limpiarFiltros();
    expect(comp.bomsFiltradas().length).toBe(1);
  });

  it('alterna correctamente entre vistas de explosión e implosión', () => {
    const fixture = render(['ADMINISTRADOR'], []);
    const comp = fixture.componentInstance;

    expect(comp.vistaActiva()).toBe('explosion');
    comp.setVistaActiva('implosion');
    expect(comp.vistaActiva()).toBe('implosion');
    expect(bomServiceMock['getImplosion']).toHaveBeenCalledWith(10);
  });

  it('abre y valida el formulario antes de guardar', () => {
    const fixture = render(['ADMINISTRADOR'], []);
    const comp = fixture.componentInstance;

    comp.abrirModalCrear();
    expect(comp.showModal()).toBe(true);

    // Intentar guardar sin datos válidos
    comp.formIdArticuloPadre = null;
    comp.guardarEstructura();
    expect(bomServiceMock['createBom']).not.toHaveBeenCalled();
  });

  it('permite exportar a PDF y a Excel sin errores', () => {
    const fixture = render(['ADMINISTRADOR'], []);
    const comp = fixture.componentInstance;

    const printSpy = vi.spyOn(window, 'print').mockImplementation(() => {});
    comp.exportarPdf();
    expect(printSpy).toHaveBeenCalled();

    const createUrlSpy = vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:mock');
    const revokeUrlSpy = vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => {});
    expect(() => comp.exportarExcel()).not.toThrow();
  });

  it('oculta el botón desactivar si la estructura ya está INACTIVO y muestra el aviso de no explosión', () => {
    const bomInactiva: BomResponse = {
      ...mockBom,
      id: 51,
      codigoArticulo: 'PROD-051',
      estado: 'INACTIVO',
    };
    bomServiceMock['listBoms'] = vi.fn().mockReturnValue(of([bomInactiva]));
    const fixture = render(['ADMINISTRADOR'], []);
    const el = fixture.nativeElement as HTMLElement;

    // Botón desactivar oculto en la tabla
    expect(el.querySelector('button[title="Desactivar"]')).toBeNull();

    // Mensaje en el árbol de explosión
    expect(el.textContent).toContain('Las estructuras inactivas no se explotan');
  });
});

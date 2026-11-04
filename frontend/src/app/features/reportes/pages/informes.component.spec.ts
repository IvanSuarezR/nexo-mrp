import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { AuthService } from '@core/auth/auth.service';
import { ReportesService } from '../services/reportes.service';
import { AsistenteVoz } from '../components/asistente-voz/asistente-voz';
import { CatalogoReportes } from '../components/catalogo-reportes/catalogo-reportes';
import { QbeEstado } from '../services/qbe-estado';
import { InformesComponent } from './informes.component';

const METADATOS = [
  {
    entidad: 'ARTICULOS',
    etiqueta: 'Catálogo de Artículos y Materiales',
    descripcion: '',
    campos: [
      { campo: 'codigo', etiqueta: 'Código SKU', tipo: 'TEXTO', opciones: [] },
      { campo: 'tipo', etiqueta: 'Tipo de Artículo', tipo: 'OPCION', opciones: ['PRODUCTO_TERMINADO'] },
      { campo: 'clasificacionAbc', etiqueta: 'Clase ABC', tipo: 'OPCION', opciones: ['A', 'B', 'C'] },
      { campo: 'activo', etiqueta: 'Estado Activo', tipo: 'BOOLEANO', opciones: ['true', 'false'] },
    ],
  },
];

const GUARDADA = {
  id: 7,
  nombre: 'Terminados clase A',
  descripcion: '',
  entidad: 'ARTICULOS',
  configuracionJson: JSON.stringify({
    entidad: 'ARTICULOS',
    filtros: [{ campo: 'tipo', operador: 'IGUAL', valor: 'PRODUCTO_TERMINADO' }],
    pregunta: 'productos terminados',
  }),
  usuarioEmail: 'admin@empresa.test',
  fechaCreacion: '2026-10-30T10:00:00Z',
};

function articuloAbc(codigo: string, costoUnitario: number | null, valorTotalEstimado: number | null) {
  return {
    idArticulo: codigo.length,
    codigo,
    descripcion: codigo,
    unidad: 'und',
    tipo: 'PRODUCTO_TERMINADO',
    origen: 'FABRICADO',
    clasificacionAbc: 'A',
    costoUnitario,
    stockSeguridad: 0,
    loteMinimo: 0,
    stockActual: 1,
    valorTotalEstimado,
  };
}

function crear(modulos: string[]) {
  const servicio = {
    getCorridas: vi.fn().mockReturnValue(of([])),
    getMetadatosQbe: vi.fn().mockReturnValue(of(METADATOS)),
    consultarQbe: vi.fn().mockReturnValue(
      of({
        entidad: 'ARTICULOS',
        totalRegistros: 1,
        pagina: 0,
        totalPaginas: 1,
        columnas: ['codigo', 'tipo', 'clasificacionAbc', 'activo'],
        filas: [{ codigo: 'PT-1', tipo: 'PRODUCTO_TERMINADO', clasificacionAbc: 'A', activo: true }],
      }),
    ),
    interpretarQbe: vi.fn(),
    getSugerenciasQbe: vi.fn().mockReturnValue(of(['Pedidos confirmados de Hotel Los Tajibos'])),
    getConsultasQbeGuardadas: vi.fn().mockReturnValue(of([GUARDADA])),
    guardarConsultaQbe: vi.fn().mockImplementation((r: { nombre: string }) => of({ ...GUARDADA, id: 8, nombre: r.nombre })),
    eliminarConsultaQbe: vi.fn().mockReturnValue(of(undefined)),
    getAnaliticaParetoAbc: vi.fn().mockReturnValue(
      of({
        capitalTotalInventario: 429069.33,
        moneda: 'BOB',
        articulosSinCosto: 2,
        totalArticulos: 3,
        categorias: [{ clase: 'A', totalArticulos: 3, valorTotal: 429069.33, porcentajeCapital: 100 }],
        topArticulos: [
          {
            codigo: 'PT-ROP-001',
            descripcion: 'Ropero',
            clase: 'A',
            existencia: 36,
            costoUnitario: 1556.33,
            valorTotal: 56028.04,
            porcentajeAcumulado: 13.1,
          },
        ],
      }),
    ),
    getArticulosAbc: vi.fn().mockReturnValue(
      of({
        codigoReporte: 'CATALOGO_ABC',
        nombreReporte: 'Catálogo',
        totalRegistros: 3,
        paginaActual: 0,
        totalPaginas: 1,
        tamanoPagina: 15,
        datos: [
          articuloAbc('PT-ROP-001', 1556.3268, 56028.04),
          articuloAbc('MP-TOR-002', 0.28, 700),
          articuloAbc('PT-SIL-006', null, null),
        ],
      }),
    ),
    consultarAsistenteIa: vi.fn().mockReturnValue(
      of({
        habilitadoPorPlan: true,
        intencion: 'QUIEBRES_STOCK',
        preguntaOriginal: 'Resumen de estado de inventario',
        mensajeTexto: '**Alerta:** se detectaron **2 artículos** en riesgo <b>.',
        mensajeVoz: 'Se detectaron 2 artículos en riesgo.',
        tipoVisualizacion: 'TABLA',
        metadata: {},
        datos: [{ codigo: 'CA-1', cantidadFaltante: 186, semanaQuiebre: 45 }],
      }),
    ),
  };
  TestBed.configureTestingModule({
    imports: [InformesComponent],
    providers: [
      provideRouter([]),
      { provide: ReportesService, useValue: servicio },
      {
        provide: AuthService,
        useValue: {
          hasModule: (modulo: string) => modulos.includes(modulo),
          hasPermission: () => true,
          hasAnyRole: () => true,
        },
      },
    ],
  });
  const fixture = TestBed.createComponent(InformesComponent);
  fixture.detectChanges();
  return { fixture, servicio };
}

const qbeDe = (f: ComponentFixture<InformesComponent>) => f.debugElement.injector.get(QbeEstado);
const catalogoDe = (f: ComponentFixture<InformesComponent>): CatalogoReportes =>
  f.debugElement.query(By.directive(CatalogoReportes)).componentInstance;
const asistenteDe = (f: ComponentFixture<InformesComponent>): AsistenteVoz =>
  f.debugElement.query(By.directive(AsistenteVoz)).componentInstance;

describe('InformesComponent', () => {
  it('con el plan Avanzado muestra el asistente por voz y lo abre con un resumen', () => {
    const { fixture, servicio } = crear(['REPORTES', 'REPORTES_IA']);
    const pestana: HTMLButtonElement = fixture.nativeElement.querySelector('[data-testid="pestana-asistente"]');
    expect(pestana).toBeTruthy();

    pestana.click();
    fixture.detectChanges();

    expect(servicio.consultarAsistenteIa).toHaveBeenCalledWith('Resumen de estado de inventario');
    const respuesta: HTMLElement = fixture.nativeElement.querySelector('[data-testid="respuesta-asistente"]');
    // El énfasis se ve en negrita, sin asteriscos, y el texto del servidor no se interpreta como HTML.
    expect(respuesta.textContent).toBe('Alerta: se detectaron 2 artículos en riesgo <b>.');
    expect(respuesta.querySelectorAll('strong').length).toBe(2);
    const encabezados = [...fixture.nativeElement.querySelector('app-asistente-voz').querySelectorAll('th')].map((th: Element) => th.textContent?.trim());
    expect(encabezados).toEqual(['Código', 'Cantidad faltante', 'Semana de quiebre']);
    expect(fixture.nativeElement.textContent).toContain('Quiebres stock');
  });

  it('el asistente no lee en voz alta hasta que se activa, y recuerda la preferencia', () => {
    const clave = 'nexomrp.reportes.leerEnVozAlta';
    localStorage.removeItem(clave);
    const { fixture } = crear(['REPORTES', 'REPORTES_IA']);

    qbeDe(fixture).cambiarPestana('asistente');
    fixture.detectChanges();
    const leer = vi.spyOn(asistenteDe(fixture), 'reproducirAudio').mockImplementation(() => undefined);
    expect(asistenteDe(fixture).lecturaEnVozAlta()).toBe(false);
    expect(fixture.nativeElement.querySelector('[data-testid="leer-en-voz-alta"]').textContent).toContain(
      'Leer en voz alta',
    );
    expect(leer).not.toHaveBeenCalled();

    asistenteDe(fixture).cambiarLecturaEnVozAlta(true);
    asistenteDe(fixture).consultarAsistente('¿Cuánto vale mi inventario?');
    expect(leer).toHaveBeenCalledWith('Se detectaron 2 artículos en riesgo.');
    expect(localStorage.getItem(clave)).toBe('true');
    localStorage.removeItem(clave);
  });

  it('el filtro de quiebres críticos tiene su título como los demás filtros', () => {
    const { fixture } = crear(['REPORTES']);
    const filtro: HTMLElement = fixture.nativeElement.querySelector('[data-testid="filtro-quiebres"]');
    expect(filtro.querySelector('span')?.textContent).toBe('Quiebres críticos');
    expect(filtro.textContent).toContain('Mostrar solo quiebres');
  });

  it('el catálogo valorizado muestra los montos en la moneda de la empresa y avisa lo que no tiene costo', () => {
    const { fixture } = crear(['REPORTES']);
    catalogoDe(fixture).reporteFijoSeleccionado.set('CATALOGO_ABC');
    catalogoDe(fixture).cargarReporteAbc();
    fixture.detectChanges();

    const html: HTMLElement = fixture.nativeElement;
    const texto = html.textContent ?? '';
    expect(texto).toContain('Capital Total: BOB 429,069.33');
    expect(texto).not.toContain('$');
    expect(html.querySelector('[data-testid="aviso-sin-costo"]')?.textContent).toContain(
      '2 artículos con existencias no tienen costo',
    );

    const encabezados = [...html.querySelectorAll('th')].map((th) => th.textContent?.trim());
    expect(encabezados).toContain('Costo Unit. (BOB)');
    expect(encabezados).toContain('Valor Estimado (BOB)');

    const filas = [...html.querySelectorAll('tbody tr')].map((tr) =>
      [...tr.querySelectorAll('td')].map((td) => td.textContent?.trim()),
    );
    const fila = (codigo: string) => filas.find((celdas) => celdas[0] === codigo) ?? [];
    expect(fila('PT-ROP-001').slice(6)).toEqual(['1,556.33', '0.00', '1.00', '56,028.04']);
    // Lo barato conserva sus decimales y lo que no tiene costo queda en blanco, no en cero.
    expect(fila('MP-TOR-002')[6]).toBe('0.28');
    expect(fila('PT-SIL-006').slice(6)).toEqual(['—', '0.00', '1.00', '—']);
  });

  it('el catálogo pide la clase con el nombre que entiende el backend y Faltantes descarga faltantes', () => {
    const { fixture, servicio } = crear(['REPORTES']);
    servicio.getCorridas.mockReturnValue(of([]));
    const exportarFaltantes = vi.fn().mockReturnValue(of(new Blob()));
    const exportarInventario = vi.fn().mockReturnValue(of(new Blob()));
    Object.assign(servicio, {
      exportarFaltantesCriticos: exportarFaltantes,
      exportarInventarioProyectado: exportarInventario,
      descargarArchivo: vi.fn(),
    });

    catalogoDe(fixture).filtroAbcClase.set('A');
    catalogoDe(fixture).cargarReporteAbc();
    expect(servicio.getArticulosAbc).toHaveBeenLastCalledWith(expect.objectContaining({ clasificacionAbc: 'A' }));

    catalogoDe(fixture).corridaSeleccionadaId.set(3);
    catalogoDe(fixture).reporteFijoSeleccionado.set('FALTANTES_CRITICOS');
    catalogoDe(fixture).soloFaltantesCriticos.set(false);
    catalogoDe(fixture).exportar('pdf');
    expect(exportarFaltantes).toHaveBeenCalled();
    expect(exportarInventario).not.toHaveBeenCalled();
  });

  it('sin artículos sin costo no muestra el aviso', () => {
    const { fixture, servicio } = crear(['REPORTES']);
    servicio.getAnaliticaParetoAbc.mockReturnValue(
      of({ capitalTotalInventario: 0, moneda: 'USD', articulosSinCosto: 0, totalArticulos: 0, categorias: [], topArticulos: [] }),
    );
    catalogoDe(fixture).reporteFijoSeleccionado.set('CATALOGO_ABC');
    catalogoDe(fixture).cargarReporteAbc();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="aviso-sin-costo"]')).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('Capital Total: USD 0.00');
  });

  it('sin artículos con valor explica qué falta, y el atajo a Proveedores es para quien tiene el módulo', () => {
    const paretoVacio = { capitalTotalInventario: 0, moneda: 'BOB', articulosSinCosto: 3, totalArticulos: 3, categorias: [], topArticulos: [] };
    for (const [modulos, conAtajo] of [[['REPORTES', 'PROVEEDORES'], true], [['REPORTES'], false]] as const) {
      TestBed.resetTestingModule();
      const { fixture, servicio } = crear([...modulos]);
      servicio.getAnaliticaParetoAbc.mockReturnValue(of(paretoVacio));
      catalogoDe(fixture).reporteFijoSeleccionado.set('CATALOGO_ABC');

      // Mientras no llegan los datos no se anuncia que falta algo
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="top-sin-valor"]')).toBeNull();

      catalogoDe(fixture).cargarReporteAbc();
      fixture.detectChanges();
      const vacio: HTMLElement = fixture.nativeElement.querySelector('[data-testid="top-sin-valor"]');
      expect(vacio.textContent).toContain('Todavía no hay artículos con valor');
      expect(vacio.querySelector('a')?.getAttribute('href') ?? null).toBe(conAtajo ? '/compras/proveedores' : null);
    }
  });

  it('sin el módulo de voz del plan no muestra la pestaña', () => {
    const { fixture } = crear(['REPORTES']);
    expect(fixture.nativeElement.querySelector('[data-testid="pestana-asistente"]')).toBeNull();
  });

  it('QBE: muestra cómo entendió la pregunta traducida con IA, con nombres legibles', () => {
    const { fixture, servicio } = crear(['REPORTES']);
    servicio.interpretarQbe.mockReturnValue(
      of({
        consulta: {
          entidad: 'ARTICULOS',
          filtros: [{ campo: 'clasificacionAbc', operador: 'IGUAL', valor: 'A' }],
          pagina: 0,
          tamano: 25,
        },
        explicacion: 'Consulta sobre catálogo de artículos y materiales.',
        entidadDetectada: 'ARTICULOS',
        sugerencias: [],
        motor: 'IA',
        entendido: true,
      }),
    );
    qbeDe(fixture).cambiarPestana('qbe');
    qbeDe(fixture).interpretarPromptIa('productos clase A');
    fixture.detectChanges();

    const html: HTMLElement = fixture.nativeElement;
    expect(html.querySelector('[data-testid="qbe-traducido-ia"]')).toBeTruthy();
    expect(html.querySelector('[data-testid="qbe-criterio"]')?.textContent?.trim()).toBe('Clase ABC es A');
    expect(html.textContent).toContain('Catálogo de Artículos y Materiales');
    const encabezados = [...html.querySelector('app-consultas-qbe')!.querySelectorAll('th')].map((th) => th.textContent?.trim());
    expect(encabezados).toEqual(['Código SKU', 'Tipo de Artículo', 'Clase ABC', 'Estado Activo']);
    const celdas = [...html.querySelector('app-consultas-qbe')!.querySelectorAll('tbody td')].map((td) => td.textContent?.trim());
    expect(celdas).toEqual(['PT-1', 'Producto terminado', 'A', 'Sí']);
  });

  it('Tablero BI: campos y categorías en palabras; el filtro del gráfico usa el valor real', () => {
    const { fixture, servicio } = crear(['REPORTES']);
    servicio.consultarQbe.mockReturnValue(
      of({
        entidad: 'ARTICULOS',
        totalRegistros: 3,
        pagina: 0,
        totalPaginas: 1,
        columnas: ['codigo', 'tipo', 'clasificacionAbc', 'leadTime'],
        filas: [
          { codigo: 'PT-1', tipo: 'PRODUCTO_TERMINADO', clasificacionAbc: 'A', leadTime: 2 },
          { codigo: 'PT-2', tipo: 'PRODUCTO_TERMINADO', clasificacionAbc: 'B', leadTime: 3 },
          { codigo: 'MP-1', tipo: 'MATERIA_PRIMA', clasificacionAbc: 'A', leadTime: 5 },
        ],
      }),
    );
    qbeDe(fixture).cambiarPestana('bi');
    qbeDe(fixture).qbeCampoAgrupacion.set('tipo');
    fixture.detectChanges();

    expect(qbeDe(fixture).qbeTipoGrafico()).toBe('barras');
    expect(qbeDe(fixture).qbeDatosGrafico().map((d) => [d.clave, d.etiqueta, d.registros])).toEqual([
      ['PRODUCTO_TERMINADO', 'Producto terminado', 2],
      ['MATERIA_PRIMA', 'Materia prima', 1],
    ]);
    const html: HTMLElement = fixture.nativeElement;
    expect(html.textContent).toContain('Cálculo: conteo de registros');
    expect(html.querySelector('#biEjeSelect')?.textContent).toContain('Clase ABC');
    expect(html.textContent).not.toContain('PRODUCTO_TERMINADO');
    expect(html.textContent).not.toContain('clasificacionAbc');

    qbeDe(fixture).filtrarPorCategoriaGrafico('MATERIA_PRIMA');
    fixture.detectChanges();
    expect(qbeDe(fixture).qbeFilasFiltradasPorGrafico().map((f) => f['codigo'])).toEqual(['MP-1']);
    expect(html.textContent).toContain('"Materia prima"');
  });

  it('Tablero BI: cada sector del donut empieza donde termina el anterior', () => {
    const { fixture, servicio } = crear(['REPORTES']);
    servicio.consultarQbe.mockReturnValue(
      of({
        entidad: 'ARTICULOS',
        totalRegistros: 4,
        pagina: 0,
        totalPaginas: 1,
        columnas: ['codigo', 'clasificacionAbc'],
        filas: [
          { codigo: 'A-1', clasificacionAbc: 'A' },
          { codigo: 'A-2', clasificacionAbc: 'A' },
          { codigo: 'A-3', clasificacionAbc: 'A' },
          { codigo: 'B-1', clasificacionAbc: 'B' },
        ],
      }),
    );
    qbeDe(fixture).cambiarPestana('bi');
    qbeDe(fixture).seleccionarTipoGraficoQbe('donut');
    fixture.detectChanges();

    const sectores = [...fixture.nativeElement.querySelectorAll('svg circle[stroke-dashoffset]')] as Element[];
    const desplazamientos = sectores.map((c) => Number(c.getAttribute('stroke-dashoffset')));
    expect(desplazamientos).toHaveLength(2);
    expect(desplazamientos[0]).toBe(0);
    expect(desplazamientos[1]).toBeCloseTo(-179.07, 2);
  });

  it('Tablero BI: agrupar por un código no dibuja una barra por registro, y lo dice', () => {
    const { fixture, servicio } = crear(['REPORTES']);
    const filas = Array.from({ length: 40 }, (_, i) => ({ codigo: `A-${i}`, clasificacionAbc: 'A' }));
    servicio.consultarQbe.mockReturnValue(
      of({ entidad: 'ARTICULOS', totalRegistros: 40, pagina: 0, totalPaginas: 1, columnas: ['codigo', 'clasificacionAbc'], filas }),
    );
    qbeDe(fixture).cambiarPestana('bi');
    qbeDe(fixture).qbeCampoAgrupacion.set('codigo');
    fixture.detectChanges();

    expect(qbeDe(fixture).qbeCategoriasGrafico()).toHaveLength(30);
    expect(qbeDe(fixture).qbeKpiSumaMetrica()).toBe(40);
    expect(fixture.nativeElement.textContent).toContain('Se grafican las 30 categorías mayores de 40.');
  });

  it('Tablero BI: calcula sobre todas las filas y las tablas muestran las primeras 100', () => {
    const { fixture, servicio } = crear(['REPORTES']);
    const filas = Array.from({ length: 150 }, (_, i) => ({ codigo: `A-${i}`, tipo: 'MATERIA_PRIMA', clasificacionAbc: 'A' }));
    servicio.consultarQbe.mockReturnValue(
      of({ entidad: 'ARTICULOS', totalRegistros: 150, pagina: 0, totalPaginas: 1, columnas: ['codigo', 'tipo', 'clasificacionAbc'], filas }),
    );
    qbeDe(fixture).cambiarPestana('bi');
    fixture.detectChanges();

    expect(servicio.consultarQbe).toHaveBeenLastCalledWith(expect.objectContaining({ tamano: 5000 }));
    expect(qbeDe(fixture).qbeKpiSumaMetrica()).toBe(150);
    expect(qbeDe(fixture).qbeAnalisisParcial()).toBe(false);
    const html: HTMLElement = fixture.nativeElement;
    expect(html.textContent).toContain('Mostrando 100 de 150 registros');

    qbeDe(fixture).cambiarPestana('qbe');
    fixture.detectChanges();
    expect(html.querySelector('app-consultas-qbe')!.querySelectorAll('tbody tr')).toHaveLength(100);
    expect(html.textContent).toContain('se muestran los primeros 100');
  });

  it('QBE: si no entiende la pregunta no consulta nada y ofrece ejemplos con nombres reales', () => {
    const { fixture, servicio } = crear(['REPORTES']);
    servicio.interpretarQbe.mockReturnValue(
      of({
        consulta: { entidad: 'ARTICULOS', filtros: [], pagina: 0, tamano: 25 },
        explicacion: '',
        entidadDetectada: 'ARTICULOS',
        sugerencias: ['Pedidos confirmados de Hotel Los Tajibos'],
        motor: 'LOCAL',
        entendido: false,
      }),
    );
    qbeDe(fixture).cambiarPestana('qbe');
    const consultasAlAbrir = servicio.consultarQbe.mock.calls.length;
    qbeDe(fixture).interpretarPromptIa('receta de cocina');
    fixture.detectChanges();

    expect(servicio.consultarQbe.mock.calls.length).toBe(consultasAlAbrir);
    const aviso: HTMLElement = fixture.nativeElement.querySelector('[data-testid="qbe-no-entendido"]');
    expect(aviso.textContent).toContain('No entendimos la pregunta');
    expect(aviso.textContent).toContain('Pedidos confirmados de Hotel Los Tajibos');
  });

  it('QBE: guarda la consulta actual, la vuelve a aplicar y la borra tras confirmar', () => {
    const { fixture, servicio } = crear(['REPORTES']);
    qbeDe(fixture).cambiarPestana('qbe');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="qbe-guardadas"]').textContent).toContain(
      'Terminados clase A',
    );

    // Aplicar: entidad, criterios y pregunta guardados, y se ejecuta la consulta.
    qbeDe(fixture).aplicarConsultaGuardadaQbe(GUARDADA);
    expect(qbeDe(fixture).qbeFiltros()).toEqual([{ campo: 'tipo', operador: 'IGUAL', valor: 'PRODUCTO_TERMINADO' }]);
    expect(qbeDe(fixture).qbePromptIa()).toBe('productos terminados');
    expect(servicio.consultarQbe).toHaveBeenLastCalledWith(
      expect.objectContaining({ entidad: 'ARTICULOS', filtros: qbeDe(fixture).qbeFiltros() }),
    );

    // Guardar con un nombre.
    qbeDe(fixture).abrirGuardarConsultaQbe();
    qbeDe(fixture).qbeNombreGuardar.set('Mis terminados');
    qbeDe(fixture).guardarConsultaQbe();
    const pedido = servicio.guardarConsultaQbe.mock.calls[0][0];
    expect(pedido.nombre).toBe('Mis terminados');
    expect(JSON.parse(pedido.configuracionJson).filtros).toEqual(qbeDe(fixture).qbeFiltros());
    expect(qbeDe(fixture).qbeConsultasGuardadas().map((c) => c.nombre)).toEqual(['Mis terminados', 'Terminados clase A']);

    // Borrar pide confirmación en la misma fila.
    qbeDe(fixture).qbeBorrandoId.set(GUARDADA.id);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="qbe-guardadas"]').textContent).toContain('Borrar');
    qbeDe(fixture).eliminarConsultaGuardadaQbe(GUARDADA);
    expect(servicio.eliminarConsultaQbe).toHaveBeenCalledWith(7);
    expect(qbeDe(fixture).qbeConsultasGuardadas().map((c) => c.nombre)).toEqual(['Mis terminados']);
  });
});

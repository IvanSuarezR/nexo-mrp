import { legible } from '@shared/pipes/legible.pipe';
import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { TableModule } from 'primeng/table';
import { SelectModule } from 'primeng/select';
import { ToggleSwitchModule } from 'primeng/toggleswitch';
import { TooltipModule } from 'primeng/tooltip';
import { MessageService } from 'primeng/api';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { MrpCorridaResponse, MrpMatrizFilaResponse } from '../../../mrp/models/mrp.models';
import {
  AnaliticaCarteraPedidosDto,
  AnaliticaInventarioEvolucionDto,
  AnaliticaKardexFlujoDto,
  AnaliticaMpsCumplimientoDto,
  AnaliticaParetoAbcDto,
  ArticuloAbcReporteItem,
  FaltanteCriticoItem,
  FilaInventarioProyectadoUi,
  InventarioProyectadoReportResponse,
  KardexMovimientoItem,
  MpsCumplimientoItem,
  PedidoClienteReporteItem,
  ReportePaginadoResponse,
} from '../../models/reportes.models';
import { ReportesService } from '../../services/reportes.service';

export type CodigoReporteFijo =
  | 'INVENTARIO_PROYECTADO'
  | 'FALTANTES_CRITICOS'
  | 'CATALOGO_ABC'
  | 'KARDEX_MOVIMIENTOS'
  | 'MPS_CUMPLIMIENTO'
  | 'PEDIDOS_CLIENTES';

export interface DefinicionReporteFijo {
  codigo: CodigoReporteFijo;
  titulo: string;
  modulo: string;
  descripcion: string;
  icono: string;
}

export interface OpcionItem<T = string> {
  label: string;
  value: T;
}

interface OpcionCorrida {
  label: string;
  value: number;
}

interface OpcionAbc {
  label: string;
  value: string;
}

/** Pestaña 1: reportes definidos del sistema, con sus filtros, analítica y descargas. */
@Component({
  selector: 'app-catalogo-reportes',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, TableModule, SelectModule, ToggleSwitchModule, TooltipModule],
  templateUrl: './catalogo-reportes.html',
  host: { class: 'block' },
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CatalogoReportes implements OnInit {
  private readonly reportesService = inject(ReportesService);
  private readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);
  protected readonly legible = legible;

  ngOnInit(): void {
    this.cargarCorridas();
  }

  readonly canExportar = computed(() => {
    return (
      this.auth.hasPermission(Permissions.REPORTES_EXPORTAR) ||
      this.auth.hasAnyRole(['ADMINISTRADOR', 'PLANIFICADOR', 'JEFE_PRODUCCION'])
    );
  });

  readonly catalogoReportes: DefinicionReporteFijo[] = [
    {
      codigo: 'INVENTARIO_PROYECTADO',
      titulo: 'Inventario Proyectado MRP',
      modulo: 'MRP / Planificación',
      descripcion: 'Evolución período a período del inventario proyectado, necesidades brutas y recepciones.',
      icono: 'pi-chart-line',
    },
    {
      codigo: 'FALTANTES_CRITICOS',
      titulo: 'Faltantes Críticos & Quiebres',
      modulo: 'MRP / Alertas',
      descripcion: 'Detección temprana de quiebres de stock con semana estimada y acción de mitigación.',
      icono: 'pi-exclamation-triangle',
    },
    {
      codigo: 'CATALOGO_ABC',
      titulo: 'Catálogo de Artículos Valorizado ABC',
      modulo: 'Catálogo',
      descripcion: 'Padrón de artículos con clasificación ABC de Pareto, existencias y valoración estimada.',
      icono: 'pi-tags',
    },
    {
      codigo: 'KARDEX_MOVIMIENTOS',
      titulo: 'Kárdex de Movimientos',
      modulo: 'Inventario',
      descripcion: 'Trazabilidad de entradas, salidas, ajustes y transferencias con almacén y usuario.',
      icono: 'pi-history',
    },
    {
      codigo: 'MPS_CUMPLIMIENTO',
      titulo: 'Programa Maestro de Producción (MPS)',
      modulo: 'Producción',
      descripcion: 'Plan Maestro consolidado con pronósticos, pedidos firmes, MPS final y cálculo ATP.',
      icono: 'pi-calendar',
    },
    {
      codigo: 'PEDIDOS_CLIENTES',
      titulo: 'Cartera de Pedidos de Clientes',
      modulo: 'Ventas / Demanda',
      descripcion: 'Registro de compromisos comerciales, estados de entrega, líneas y cantidades demandadas.',
      icono: 'pi-shopping-bag',
    },
  ];

  readonly reporteFijoSeleccionado = signal<CodigoReporteFijo>('INVENTARIO_PROYECTADO');

  readonly reporteFijoActual = computed(() => {
    const cod = this.reporteFijoSeleccionado();
    return this.catalogoReportes.find((r) => r.codigo === cod) ?? this.catalogoReportes[0];
  });

  // Resultados de datos para reportes generales
  readonly reporteAbc = signal<ReportePaginadoResponse<ArticuloAbcReporteItem> | null>(null);

  readonly reporteKardex = signal<ReportePaginadoResponse<KardexMovimientoItem> | null>(null);

  readonly reporteMps = signal<ReportePaginadoResponse<MpsCumplimientoItem> | null>(null);

  readonly reportePedidos = signal<ReportePaginadoResponse<PedidoClienteReporteItem> | null>(null);

  // Señales analíticas de alto impacto para toma de decisiones
  readonly analiticaInventario = signal<AnaliticaInventarioEvolucionDto | null>(null);

  readonly analiticaParetoAbc = signal<AnaliticaParetoAbcDto | null>(null);

  readonly analiticaMps = signal<AnaliticaMpsCumplimientoDto | null>(null);

  readonly analiticaKardexFlujo = signal<AnaliticaKardexFlujoDto | null>(null);

  readonly analiticaCarteraPedidos = signal<AnaliticaCarteraPedidosDto | null>(null);

  // Filtros de reportes generales
  readonly filtroAbcClase = signal<string>('');

  readonly filtroAbcTipo = signal<string>('');

  readonly filtroAbcOrigen = signal<string>('');

  readonly filtroAbcSoloActivos = signal<boolean>(true);

  readonly filtroKardexTipoMovimiento = signal<string>('');

  readonly filtroKardexFechaInicio = signal<string>('');

  readonly filtroKardexFechaFin = signal<string>('');

  readonly filtroMpsAnio = signal<number | null>(new Date().getFullYear());

  readonly filtroPedidosEstado = signal<string>('');

  readonly filtroPedidosCliente = signal<string>('');

  // Paginación común para reportes generales
  readonly paginaGeneral = signal<number>(0);

  readonly tamanoPaginaGeneral = signal<number>(15);

  // Opciones para Selects de filtros generales
  readonly opcionesTipoArticulo: OpcionItem[] = [
    { label: 'Todos los tipos', value: '' },
    { label: 'Producto Terminado', value: 'PRODUCTO_TERMINADO' },
    { label: 'Materia Prima', value: 'MATERIA_PRIMA' },
    { label: 'Componente / Subensamble', value: 'COMPONENTE' },
    { label: 'Suministro', value: 'SUMINISTRO' },
  ];

  readonly opcionesOrigenArticulo: OpcionItem[] = [
    { label: 'Todos los orígenes', value: '' },
    { label: 'Fabricado (Interno)', value: 'FABRICADO' },
    { label: 'Comprado (Proveedor)', value: 'COMPRADO' },
  ];

  readonly opcionesTipoMovimientoKardex: OpcionItem[] = [
    { label: 'Todos los movimientos', value: '' },
    { label: 'Entrada por Recepción / Compra', value: 'ENTRADA' },
    { label: 'Salida a Producción / Despacho', value: 'SALIDA' },
    { label: 'Ajuste de Inventario', value: 'AJUSTE' },
    { label: 'Transferencia entre Almacenes', value: 'TRASLADO' },
  ];

  readonly opcionesEstadoPedido: OpcionItem[] = [
    { label: 'Todos los estados', value: '' },
    { label: 'Borrador', value: 'BORRADOR' },
    { label: 'Confirmado', value: 'CONFIRMADO' },
    { label: 'En Producción', value: 'EN_PRODUCCION' },
    { label: 'Completado', value: 'COMPLETADO' },
    { label: 'Cancelado', value: 'CANCELADO' },
  ];

  /** Quien puede cargar precios ve el atajo a Proveedores cuando todavía no hay nada que valorizar. */
  readonly puedeRegistrarPrecios = computed(
    () => this.auth.hasModule('PROVEEDORES') && this.auth.hasPermission(Permissions.PROVEEDORES_EDITAR),
  );

  /** Moneda de la empresa para los encabezados de los montos del catálogo valorizado. */
  readonly sufijoMonedaAbc = computed(() => {
    const moneda = this.analiticaParetoAbc()?.moneda;
    return moneda ? ` (${moneda})` : '';
  });

  readonly loading = signal(false);

  readonly exportando = signal(false);

  readonly error = signal<string | null>(null);

  readonly corridas = signal<MrpCorridaResponse[]>([]);

  readonly corridaSeleccionadaId = signal<number | null>(null);

  readonly inventarioReporte = signal<InventarioProyectadoReportResponse | null>(null);

  readonly faltantesCriticos = signal<FaltanteCriticoItem[]>([]);

  readonly matrizMrp = signal<MrpMatrizFilaResponse[]>([]);

  readonly filtroTexto = signal('');

  readonly soloFaltantesCriticos = signal(false);

  readonly filtroAbc = signal('');

  readonly opcionesAbc: OpcionAbc[] = [
    { label: 'Todas las clases ABC', value: '' },
    { label: 'Clase A (Alto valor)', value: 'A' },
    { label: 'Clase B (Medio valor)', value: 'B' },
    { label: 'Clase C (Bajo valor)', value: 'C' },
  ];

  readonly opcionesCorridas = computed<OpcionCorrida[]>(() => {
    return this.corridas().map((c) => {
      const fecha = c.fechaEjecucion ? new Date(c.fechaEjecucion).toLocaleDateString('es-ES') : '';
      return {
        label: `${c.codigo} - ${this.legible(c.tipo)} (${fecha})`,
        value: c.id,
      };
    });
  });

  readonly filasProyectadas = computed<FilaInventarioProyectadoUi[]>(() => {
    const reporte = this.inventarioReporte();
    if (!reporte || !reporte.items || reporte.items.length === 0) {
      return [];
    }

    const matriz = this.matrizMrp();
    const mapaMatriz = new Map<string, MrpMatrizFilaResponse>();
    for (const fila of matriz) {
      mapaMatriz.set(`${fila.articuloId}_${fila.periodoSemana}`, fila);
    }

    const resultado: FilaInventarioProyectadoUi[] = [];

    for (const art of reporte.items) {
      for (const p of art.periodos) {
        const datosMatriz = mapaMatriz.get(`${art.articuloId}_${p.semana}`);

        const invInicial = Number(art.stockActual);
        const necBrutas = datosMatriz?.necesidadesBrutas != null ? Number(datosMatriz.necesidadesBrutas) : 0;
        const recepciones = datosMatriz?.recepcionesProgramadas != null ? Number(datosMatriz.recepcionesProgramadas) : 0;
        const invProyectado = Number(p.inventarioProyectado);
        const stockSeguridad = Number(art.stockSeguridad);

        const esCritico = p.alerta === 'QUIEBRE' || invProyectado < 0;

        let accionRecomendada = '-';

        if (esCritico) {
          accionRecomendada = art.clasificacionAbc === 'A' ? 'Adelantar LOP Urgente' : 'Revisar Proveedor';
        } else if (p.alerta === 'SEGURIDAD') {
          accionRecomendada = 'Monitorear Colchón SS';
        }

        resultado.push({
          articuloId: art.articuloId,
          codigo: art.codigo,
          descripcion: art.descripcion,
          unidad: art.unidad,
          clasificacionAbc: art.clasificacionAbc,
          periodoSemana: p.semana,
          anio: p.anio,
          fechaInicio: p.fechaInicio,
          inventarioInicial: invInicial,
          necesidadesBrutas: necBrutas,
          recepciones: recepciones,
          inventarioProyectado: invProyectado,
          stockSeguridad: stockSeguridad,
          alerta: p.alerta,
          esCritico: esCritico,
          accionRecomendada: accionRecomendada,
        });
      }
    }

    return resultado;
  });

  readonly filasFiltradas = computed<FilaInventarioProyectadoUi[]>(() => {
    let lista = this.filasProyectadas();
    const texto = this.filtroTexto().trim().toLowerCase();
    const soloQuiebres = this.soloFaltantesCriticos();

    if (soloQuiebres) {
      lista = lista.filter((f) => f.esCritico || f.alerta === 'QUIEBRE');
    }

    if (texto) {
      lista = lista.filter(
        (f) =>
          f.codigo.toLowerCase().includes(texto) ||
          f.descripcion.toLowerCase().includes(texto) ||
          f.unidad.toLowerCase().includes(texto)
      );
    }

    return lista;
  });

  cargarCorridas(): void {
    this.loading.set(true);
    this.error.set(null);

    this.reportesService.getCorridas().subscribe({
      next: (data) => {
        const corridasCompletadas = (data ?? []).filter((c) => c.estado === 'COMPLETADA');
        this.corridas.set(corridasCompletadas);

        if (corridasCompletadas.length > 0) {
          const seleccionada = this.corridaSeleccionadaId();
          const corridaExiste = corridasCompletadas.some((c) => c.id === seleccionada);

          if (!seleccionada || !corridaExiste) {
            // Una simulación no es lo vigente: se elige a mano.
            this.corridaSeleccionadaId.set((corridasCompletadas.find((c) => c.tipo === 'OFICIAL') ?? corridasCompletadas[0]).id);
          }
          this.cargarReporte();
        } else {
          this.loading.set(false);
          this.error.set('No se encontraron ejecuciones MRP completadas en el sistema.');
        }
      },
      error: (err) => {
        this.loading.set(false);
        this.error.set(err?.error?.message ?? 'Error al consultar las ejecuciones MRP.');
      },
    });
  }

  cargarReporte(): void {
    const corridaId = this.corridaSeleccionadaId();
    if (!corridaId) return;

    this.loading.set(true);
    this.error.set(null);

    this.reportesService.getInventarioProyectado(corridaId, this.filtroAbc()).subscribe({
      next: (data) => {
        this.inventarioReporte.set(data);

        this.reportesService.getMatrizCorrida(corridaId).subscribe({
          next: (matrizData) => {
            this.matrizMrp.set(matrizData ?? []);
          },
          error: () => {
            this.matrizMrp.set([]);
          },
        });

        this.reportesService.getAnaliticaInventario(corridaId).subscribe({
          next: (analitica) => this.analiticaInventario.set(analitica),
          error: () => this.analiticaInventario.set(null),
        });

        this.reportesService.getFaltantesCriticos(corridaId, this.filtroAbc()).subscribe({
          next: (faltantes) => {
            this.faltantesCriticos.set(faltantes ?? []);
            this.loading.set(false);
          },
          error: () => {
            this.faltantesCriticos.set([]);
            this.loading.set(false);
          },
        });
      },
      error: (err) => {
        this.loading.set(false);
        this.error.set(err?.error?.message ?? 'No se pudo cargar el reporte de inventario.');
      },
    });
  }

  onCorridaChange(event: any): void {
    const id = event?.value ?? event;
    if (id) {
      this.corridaSeleccionadaId.set(id);
      this.cargarReporte();
    }
  }

  onAbcChange(event: any): void {
    const abc = event?.value ?? event ?? '';
    this.filtroAbc.set(abc);
    this.cargarReporte();
  }

  exportar(formato: 'xlsx' | 'pdf'): void {
    const corridaId = this.corridaSeleccionadaId();
    if (!corridaId) return;

    this.exportando.set(true);
    const soloQuiebres = this.reporteFijoSeleccionado() === 'FALTANTES_CRITICOS' || this.soloFaltantesCriticos();

    const request$ = soloQuiebres
      ? this.reportesService.exportarFaltantesCriticos(corridaId, formato, this.filtroAbc())
      : this.reportesService.exportarInventarioProyectado(corridaId, formato, this.filtroAbc());

    const prefijo = soloQuiebres ? 'Faltantes_Criticos' : 'Inventario_Proyectado';
    const timestamp = new Date().toISOString().replace(/[-:T]/g, '').slice(0, 14);
    const nombreArchivo = `${prefijo}_Corrida_${corridaId}_${timestamp}.${formato}`;

    request$.subscribe({
      next: (blob) => {
        this.reportesService.descargarArchivo(blob, nombreArchivo);
        this.exportando.set(false);
        this.messageService.add({
          severity: 'success',
          summary: 'Descarga Completa',
          detail: `Reporte descargado correctamente en formato ${formato.toUpperCase()}.`,
        });
      },
      error: () => {
        this.exportando.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'Fallo de Exportación',
          detail: 'No se pudo generar el archivo de exportación solicitado.',
        });
      },
    });
  }

  seleccionarReporteFijo(codigo: CodigoReporteFijo): void {
    this.reporteFijoSeleccionado.set(codigo);
    this.paginaGeneral.set(0);
    this.error.set(null);

    switch (codigo) {
      case 'INVENTARIO_PROYECTADO':
      case 'FALTANTES_CRITICOS':
        if (this.corridas().length === 0) {
          this.cargarCorridas();
        } else if (!this.inventarioReporte()) {
          this.cargarReporte();
        }
        break;
      case 'CATALOGO_ABC':
        if (!this.reporteAbc()) {
          this.cargarReporteAbc();
        }
        break;
      case 'KARDEX_MOVIMIENTOS':
        if (!this.reporteKardex()) {
          this.cargarReporteKardex();
        }
        break;
      case 'MPS_CUMPLIMIENTO':
        if (!this.reporteMps()) {
          this.cargarReporteMps();
        }
        break;
      case 'PEDIDOS_CLIENTES':
        if (!this.reportePedidos()) {
          this.cargarReportePedidos();
        }
        break;
    }
  }

  ejecutarReporteFijo(): void {
    const cod = this.reporteFijoSeleccionado();
    switch (cod) {
      case 'INVENTARIO_PROYECTADO':
      case 'FALTANTES_CRITICOS':
        this.cargarReporte();
        break;
      case 'CATALOGO_ABC':
        this.cargarReporteAbc();
        break;
      case 'KARDEX_MOVIMIENTOS':
        this.cargarReporteKardex();
        break;
      case 'MPS_CUMPLIMIENTO':
        this.cargarReporteMps();
        break;
      case 'PEDIDOS_CLIENTES':
        this.cargarReportePedidos();
        break;
    }
  }

  cargarReporteAbc(): void {
    this.loading.set(true);
    this.error.set(null);

    this.reportesService.getAnaliticaParetoAbc().subscribe({
      next: (analitica) => this.analiticaParetoAbc.set(analitica),
      error: () => this.analiticaParetoAbc.set(null),
    });

    this.reportesService
      .getArticulosAbc({
        page: this.paginaGeneral(),
        size: this.tamanoPaginaGeneral(),
        clasificacionAbc: this.filtroAbcClase(),
        tipo: this.filtroAbcTipo(),
        origen: this.filtroAbcOrigen(),
        soloActivos: this.filtroAbcSoloActivos(),
      })
      .subscribe({
        next: (data) => {
          this.reporteAbc.set(data);
          this.loading.set(false);
        },
        error: (err) => {
          this.loading.set(false);
          this.error.set(err?.error?.message ?? 'Error al cargar el Catálogo Valorizado ABC.');
        },
      });
  }

  cargarReporteKardex(): void {
    this.loading.set(true);
    this.error.set(null);

    this.reportesService.getAnaliticaKardexFlujo().subscribe({
      next: (analitica) => this.analiticaKardexFlujo.set(analitica),
      error: () => this.analiticaKardexFlujo.set(null),
    });

    this.reportesService
      .getKardexMovimientos({
        page: this.paginaGeneral(),
        size: this.tamanoPaginaGeneral(),
        tipoMovimiento: this.filtroKardexTipoMovimiento(),
        fechaInicio: this.filtroKardexFechaInicio(),
        fechaFin: this.filtroKardexFechaFin(),
      })
      .subscribe({
        next: (data) => {
          this.reporteKardex.set(data);
          this.loading.set(false);
        },
        error: (err) => {
          this.loading.set(false);
          this.error.set(err?.error?.message ?? 'Error al cargar el Kárdex de Movimientos.');
        },
      });
  }

  cargarReporteMps(): void {
    this.loading.set(true);
    this.error.set(null);

    this.reportesService.getAnaliticaMpsCumplimiento(this.filtroMpsAnio() ?? undefined).subscribe({
      next: (analitica) => this.analiticaMps.set(analitica),
      error: () => this.analiticaMps.set(null),
    });

    this.reportesService
      .getMpsCumplimiento({
        page: this.paginaGeneral(),
        size: this.tamanoPaginaGeneral(),
        anio: this.filtroMpsAnio(),
      })
      .subscribe({
        next: (data) => {
          this.reporteMps.set(data);
          this.loading.set(false);
        },
        error: (err) => {
          this.loading.set(false);
          this.error.set(err?.error?.message ?? 'Error al cargar el reporte de Cumplimiento MPS.');
        },
      });
  }

  cargarReportePedidos(): void {
    this.loading.set(true);
    this.error.set(null);

    this.reportesService.getAnaliticaCarteraPedidos().subscribe({
      next: (analitica) => this.analiticaCarteraPedidos.set(analitica),
      error: () => this.analiticaCarteraPedidos.set(null),
    });

    this.reportesService
      .getPedidosClientes({
        page: this.paginaGeneral(),
        size: this.tamanoPaginaGeneral(),
        estado: this.filtroPedidosEstado(),
        cliente: this.filtroPedidosCliente(),
      })
      .subscribe({
        next: (data) => {
          this.reportePedidos.set(data);
          this.loading.set(false);
        },
        error: (err) => {
          this.loading.set(false);
          this.error.set(err?.error?.message ?? 'Error al cargar la Cartera de Pedidos.');
        },
      });
  }

  cambiarPaginaGeneral(delta: number): void {
    const actual = this.paginaGeneral();
    const nueva = Math.max(0, actual + delta);
    if (nueva !== actual) {
      this.paginaGeneral.set(nueva);
      this.ejecutarReporteFijo();
    }
  }

  cambiarTamanoGeneral(event: any): void {
    const val = Number(event?.target?.value ?? event?.value ?? 15);
    this.tamanoPaginaGeneral.set(val);
    this.paginaGeneral.set(0);
    this.ejecutarReporteFijo();
  }

  exportarReporteFijo(formato: 'xlsx' | 'pdf'): void {
    const codigo = this.reporteFijoSeleccionado();

    if (codigo === 'INVENTARIO_PROYECTADO' || codigo === 'FALTANTES_CRITICOS') {
      this.exportar(formato);
      return;
    }

    this.exportando.set(true);
    const filtros: Record<string, any> = {};

    if (codigo === 'CATALOGO_ABC') {
      filtros['clasificacionAbc'] = this.filtroAbcClase();
      filtros['tipo'] = this.filtroAbcTipo();
      filtros['origen'] = this.filtroAbcOrigen();
      filtros['soloActivos'] = this.filtroAbcSoloActivos();
    } else if (codigo === 'KARDEX_MOVIMIENTOS') {
      filtros['tipoMovimiento'] = this.filtroKardexTipoMovimiento();
      filtros['fechaInicio'] = this.filtroKardexFechaInicio();
      filtros['fechaFin'] = this.filtroKardexFechaFin();
    } else if (codigo === 'MPS_CUMPLIMIENTO') {
      filtros['anio'] = this.filtroMpsAnio();
    } else if (codigo === 'PEDIDOS_CLIENTES') {
      filtros['estado'] = this.filtroPedidosEstado();
      filtros['cliente'] = this.filtroPedidosCliente();
    }

    const timestamp = new Date().toISOString().replace(/[-:T]/g, '').slice(0, 14);
    const nombreArchivo = `Reporte_${codigo}_${timestamp}.${formato}`;

    this.reportesService.exportarReporteGeneral(codigo, formato, filtros).subscribe({
      next: (blob) => {
        this.reportesService.descargarArchivo(blob, nombreArchivo);
        this.exportando.set(false);
        this.messageService.add({
          severity: 'success',
          summary: 'Descarga Completa',
          detail: `Reporte descargado correctamente en formato ${formato.toUpperCase()}.`,
        });
      },
      error: () => {
        this.exportando.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'Fallo de Exportación',
          detail: 'No se pudo generar el archivo de exportación solicitado.',
        });
      },
    });
  }
}

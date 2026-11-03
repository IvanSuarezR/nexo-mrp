import { CommonModule, DatePipe, DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnDestroy,
  OnInit,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { SelectModule } from 'primeng/select';
import { TableModule } from 'primeng/table';
import { ToastModule } from 'primeng/toast';
import { ToggleSwitchModule } from 'primeng/toggleswitch';
import { TooltipModule } from 'primeng/tooltip';
import { RouterLink } from '@angular/router';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { LegiblePipe } from '@shared/pipes/legible.pipe';
import { MrpCorridaResponse, MrpMatrizFilaResponse } from '../../mrp/models/mrp.models';
import {
  AnaliticaCarteraPedidosDto,
  AnaliticaInventarioEvolucionDto,
  AnaliticaKardexFlujoDto,
  AnaliticaMpsCumplimientoDto,
  AnaliticaParetoAbcDto,
  ArticuloAbcReporteItem,
  AsistenteIaConsultaResponse,
  BiDashboardResponse,
  CatalogoReporteItem,
  FaltanteCriticoItem,
  FilaInventarioProyectadoUi,
  InventarioProyectadoReportResponse,
  KardexMovimientoItem,
  MpsCumplimientoItem,
  PedidoClienteReporteItem,
  QbeConsultaRequest,
  QbeEntidadMetadato,
  QbeFiltro,
  ConsultaQbeGuardadaItem,
  ConfiguracionConsultaQbe,
  FormatoExportacionQbe,
  QbeGraficoSerieItem,
  QbeResultadoResponse,
  ReportePaginadoResponse,
  TipoAgregacionQbe,
  TipoGraficoQbe,
} from '../models/reportes.models';
import { ReportesService } from '../services/reportes.service';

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

const SIN_ASIGNAR = '(Sin asignar)';
/** El tablero calcula sobre todas las filas (hasta el tope del servidor); las tablas muestran las primeras. */
const FILAS_QBE = 5000;
const FILAS_EN_TABLA = 100;
const CATEGORIAS_EN_GRAFICO = 30;

/** Valor con el que se agrupa una fila en el gráfico del tablero. */
function claveGrupoQbe(valor: unknown): string {
  return valor !== undefined && valor !== null && String(valor).trim() !== '' ? String(valor) : SIN_ASIGNAR;
}

@Component({
  selector: 'app-informes',
  standalone: true,
  imports: [
    CommonModule,
    DecimalPipe,
    FormsModule,
    RouterLink,
    TableModule,
    SelectModule,
    ToggleSwitchModule,
    TooltipModule,
    ToastModule,
  ],
  providers: [MessageService],
  templateUrl: './informes.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class InformesComponent implements OnInit, OnDestroy {
  private readonly codigoLegible = new LegiblePipe();
  private readonly reportesService = inject(ReportesService);
  private readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);

  // Navegación por pestañas de los 4 niveles de reporte
  readonly pestanaActiva = signal<'inventario' | 'qbe' | 'bi' | 'asistente'>('inventario');

  // Permisos
  readonly canExportar = computed(() => {
    return (
      this.auth.hasPermission(Permissions.REPORTES_EXPORTAR) ||
      this.auth.hasAnyRole(['ADMINISTRADOR', 'PLANIFICADOR', 'JEFE_PRODUCCION'])
    );
  });

  // =========================================================================
  // ESTADO: CATÁLOGO DE REPORTES FIJOS / GENERALES
  // =========================================================================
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

  // Métricas computadas para los reportes generales
  readonly metricasAbc = computed(() => {
    const data = this.reporteAbc()?.datos ?? [];
    const totalReg = this.reporteAbc()?.totalRegistros ?? 0;
    const valorTotal = data.reduce((acc, it) => acc + (Number(it.valorTotalEstimado) || 0), 0);
    const cantA = data.filter((it) => it.clasificacionAbc === 'A').length;
    const cantB = data.filter((it) => it.clasificacionAbc === 'B').length;
    const cantC = data.filter((it) => it.clasificacionAbc === 'C').length;
    return { totalReg, valorTotal, cantA, cantB, cantC };
  });

  readonly metricasKardex = computed(() => {
    const data = this.reporteKardex()?.datos ?? [];
    const totalReg = this.reporteKardex()?.totalRegistros ?? 0;
    const totalEntradas = data.filter((it) => it.tipoMovimiento === 'ENTRADA').length;
    const totalSalidas = data.filter((it) => it.tipoMovimiento === 'SALIDA').length;
    return { totalReg, totalEntradas, totalSalidas };
  });

  readonly metricasMps = computed(() => {
    const data = this.reporteMps()?.datos ?? [];
    const totalReg = this.reporteMps()?.totalRegistros ?? 0;
    const totalMpsFinal = data.reduce((acc, it) => acc + (Number(it.mpsFinal) || 0), 0);
    const totalPedidosFirmes = data.reduce((acc, it) => acc + (Number(it.pedidosFirmes) || 0), 0);
    return { totalReg, totalMpsFinal, totalPedidosFirmes };
  });

  readonly metricasPedidos = computed(() => {
    const data = this.reportePedidos()?.datos ?? [];
    const totalReg = this.reportePedidos()?.totalRegistros ?? 0;
    const totalUnidades = data.reduce((acc, it) => acc + (Number(it.cantidadTotal) || 0), 0);
    const confirmados = data.filter((it) => it.estado === 'CONFIRMADO' || it.estado === 'EN_PRODUCCION').length;
    return { totalReg, totalUnidades, confirmados };
  });

  readonly faltantesRequierenFabricacion = computed(() => {
    return this.faltantesCriticos().filter((f) => f.tipoAccionRecomendada === 'PRODUCCION').length;
  });


  // =========================================================================
  // ESTADO NIVEL 1: INVENTARIO PROYECTADO Y FALTANTES
  // =========================================================================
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

  readonly metricas = computed(() => {
    const reporte = this.inventarioReporte();
    const faltantes = this.faltantesCriticos();

    const totalArticulos = reporte?.items?.length ?? 0;
    const totalQuiebres = faltantes.length;
    const itemsEnSeguridad = (reporte?.items ?? []).filter((item) =>
      item.periodos.some((p) => p.alerta === 'SEGURIDAD')
    ).length;

    const articulosNormales = Math.max(0, totalArticulos - totalQuiebres - itemsEnSeguridad);
    const tasaSalud = totalArticulos > 0 ? Math.round((articulosNormales / totalArticulos) * 100) : 100;

    return {
      totalArticulos,
      totalQuiebres,
      itemsEnSeguridad,
      tasaSalud,
    };
  });

  // =========================================================================
  // ESTADO NIVEL 2: QBE (QUERY BY EXAMPLE) & TEXT-TO-QBE CON IA
  // =========================================================================
  readonly qbeLoading = signal(false);
  readonly qbeExportando = signal(false);
  readonly qbeInterpretandoIa = signal(false);
  readonly qbePromptIa = signal('');
  readonly qbeExplicacionIa = signal<string | null>(null);
  readonly qbeSugerenciasIa = signal<string[]>([
    'Artículos fabricados de clase A con lead time mayor a 3 días',
    'Existencias en almacén con menos de 50 unidades',
    'Pedidos de clientes en estado CONFIRMADO',
    'Programa MPS semana 43 con cálculo ATP',
    'Órdenes de compra sugeridas por MRP',
  ]);
  readonly qbeMostrarConstructorManual = signal(false);
  readonly qbeDictandoPrompt = signal(false);
  readonly qbeEntidades = signal<QbeEntidadMetadato[]>([]);
  readonly qbeEntidadSeleccionada = signal<string>('ARTICULOS');
  // Sin filtros al abrir: la consulta y el tablero BI muestran todos los registros de la empresa.
  readonly qbeFiltros = signal<QbeFiltro[]>([]);
  readonly qbeResultado = signal<QbeResultadoResponse | null>(null);
  /** IA si la última pregunta la tradujo el modelo de lenguaje; null al editar a mano. */
  readonly qbeMotor = signal<'IA' | 'LOCAL' | null>(null);
  /** La última pregunta no se relacionó con ninguna entidad. */
  readonly qbeNoEntendido = signal(false);
  readonly qbeConsultasGuardadas = signal<ConsultaQbeGuardadaItem[]>([]);
  readonly qbeMostrarGuardar = signal(false);
  readonly qbeNombreGuardar = signal('');
  readonly qbeGuardando = signal(false);
  /** Consulta guardada a la que se le pidió confirmar el borrado. */
  readonly qbeBorrandoId = signal<number | null>(null);
  readonly formatosExportacionQbe: { formato: FormatoExportacionQbe; etiqueta: string }[] = [
    { formato: 'xlsx', etiqueta: 'Excel' },
    { formato: 'csv', etiqueta: 'CSV' },
    { formato: 'pdf', etiqueta: 'PDF' },
  ];

  // Configuración del Graficador Dinámico QBE
  readonly qbeTipoGrafico = signal<TipoGraficoQbe>('tabla');
  readonly qbeCampoAgrupacion = signal<string>('');
  readonly qbeCampoMetrica = signal<string>('');
  readonly qbeTipoAgregacion = signal<TipoAgregacionQbe>('CONTEO');
  readonly qbeFiltroSeleccionGrafico = signal<string | null>(null);

  readonly qbeEntidadActual = computed(() => {
    const id = this.qbeEntidadSeleccionada();
    return this.qbeEntidades().find((e) => e.entidad === id) ?? null;
  });

  readonly qbeCamposCategoricos = computed(() => {
    const cols = this.qbeResultado()?.columnas ?? [];
    return cols.filter((c) =>
      !['id', 'idArticulo', 'idAlmacen', 'idPedido', 'cantidadDisponible', 'cantidadReservada', 'cantidadSugerida', 'cantidadMpsFinal', 'disponibleParaPrometer', 'leadTime'].includes(c)
    );
  });

  readonly qbeCamposNumericos = computed(() => {
    const cols = this.qbeResultado()?.columnas ?? [];
    return cols.filter((c) =>
      ['cantidadDisponible', 'cantidadReservada', 'cantidadSugerida', 'cantidadMpsFinal', 'disponibleParaPrometer', 'leadTime', 'cantidadPronosticada', 'cantidadPedidosFirmes', 'anio', 'semanaPeriodo'].includes(c)
    );
  });

  readonly qbeDatosGrafico = computed<QbeGraficoSerieItem[]>(() => {
    const res = this.qbeResultado();
    if (!res || !res.filas || res.filas.length === 0) return [];

    let campoEje = this.qbeCampoAgrupacion();
    if (!campoEje) {
      const categ = this.qbeCamposCategoricos();
      campoEje = categ.length > 0 ? categ[0] : res.columnas[0];
    }

    const tipoAgreg = this.qbeTipoAgregacion();
    const campoMetr = this.qbeCampoMetrica();

    const paleta = [
      '#4F46E5', '#06B6D4', '#10B981', '#F59E0B', '#EF4444',
      '#8B5CF6', '#EC4899', '#3B82F6', '#14B8A6', '#64748B'
    ];

    const grupos = new Map<string, { total: number; sum: number; count: number }>();
    for (const f of res.filas) {
      const key = claveGrupoQbe(f[campoEje]);

      const entry = grupos.get(key) ?? { total: 0, sum: 0, count: 0 };
      entry.count += 1;

      let numVal = 0;
      if (campoMetr && f[campoMetr] != null) {
        numVal = Number(f[campoMetr]) || 0;
      }
      entry.sum += numVal;
      grupos.set(key, entry);
    }

    let sumaTotalMetrica = 0;
    const items: { key: string; valor: number; count: number }[] = [];

    grupos.forEach((v, k) => {
      let valFinal = 0;
      if (tipoAgreg === 'CONTEO') {
        valFinal = v.count;
      } else if (tipoAgreg === 'SUMA') {
        valFinal = Math.round(v.sum * 100) / 100;
      } else if (tipoAgreg === 'PROMEDIO') {
        valFinal = v.count > 0 ? Math.round((v.sum / v.count) * 100) / 100 : 0;
      }
      sumaTotalMetrica += valFinal;
      items.push({ key: k, valor: valFinal, count: v.count });
    });

    items.sort((a, b) => b.valor - a.valor);

    let colorIdx = 0;
    let acumulado = 0;
    return items.map((it) => {
      const pct = sumaTotalMetrica > 0 ? Math.round((it.valor / sumaTotalMetrica) * 1000) / 10 : 0;
      const inicio = acumulado;
      acumulado += pct;
      const color = paleta[colorIdx % paleta.length];
      colorIdx++;
      return {
        clave: it.key,
        etiqueta: it.key === SIN_ASIGNAR ? it.key : this.valorCeldaQbe(campoEje, it.key),
        valor: it.valor,
        porcentaje: pct,
        inicio,
        color,
        registros: it.count,
        detalle: `${it.valor} (${pct}%)`,
      };
    });
  });

  /** Las mayores: agrupar por un código daría una barra por registro. Los KPI usan todas. */
  readonly qbeCategoriasGrafico = computed(() => this.qbeDatosGrafico().slice(0, CATEGORIAS_EN_GRAFICO));

  readonly qbeValorMaximoGrafico = computed(() => {
    const datos = this.qbeDatosGrafico();
    if (datos.length === 0) return 1;
    return Math.max(...datos.map((d) => d.valor), 1);
  });

  readonly qbeFilasFiltradasPorGrafico = computed(() => {
    const res = this.qbeResultado();
    if (!res || !res.filas) return [];
    const filtro = this.qbeFiltroSeleccionGrafico();
    if (!filtro) return res.filas;

    let campoEje = this.qbeCampoAgrupacion();
    if (!campoEje) {
      const categ = this.qbeCamposCategoricos();
      campoEje = categ.length > 0 ? categ[0] : res.columnas[0];
    }

    return res.filas.filter((f) => claveGrupoQbe(f[campoEje]) === filtro);
  });

  readonly qbeFilasTabla = computed(() => (this.qbeResultado()?.filas ?? []).slice(0, FILAS_EN_TABLA));

  readonly qbeHayFilasOcultas = computed(() => (this.qbeResultado()?.filas?.length ?? 0) > FILAS_EN_TABLA);

  readonly qbeDesglose = computed(() => this.qbeFilasFiltradasPorGrafico().slice(0, FILAS_EN_TABLA));

  readonly qbeAnalisisParcial = computed(() => {
    const resultado = this.qbeResultado();
    return !!resultado && (resultado.filas?.length ?? 0) < resultado.totalRegistros;
  });

  readonly qbeFiltroEtiqueta = computed(() => {
    const filtro = this.qbeFiltroSeleccionGrafico();
    return this.qbeDatosGrafico().find((d) => d.clave === filtro)?.etiqueta ?? filtro;
  });

  readonly qbeAgrupacionEtiqueta = computed(() => {
    const campo = this.qbeCampoAgrupacion();
    return campo ? this.etiquetaCampoQbe(campo) : '';
  });

  readonly qbeCalculoTexto = computed(() => {
    const tipo = this.qbeTipoAgregacion();
    if (tipo === 'CONTEO') return 'conteo de registros';
    const calculo = tipo === 'SUMA' ? 'suma' : 'promedio';
    const campo = this.qbeCampoMetrica();
    return campo ? `${calculo} de ${this.etiquetaCampoQbe(campo)}` : calculo;
  });

  // KPIs Dinámicos de BI calculados en vivo a partir de la consulta QBE
  readonly qbeKpiTotalRegistros = computed(() => this.qbeResultado()?.totalRegistros ?? 0);

  readonly qbeKpiSumaMetrica = computed(() => {
    const datos = this.qbeDatosGrafico();
    return Math.round(datos.reduce((acc, it) => acc + it.valor, 0) * 100) / 100;
  });

  readonly qbeKpiPromedio = computed(() => {
    const datos = this.qbeDatosGrafico();
    if (datos.length === 0) return 0;
    return Math.round((this.qbeKpiSumaMetrica() / datos.length) * 100) / 100;
  });

  readonly qbeKpiCategoriaLider = computed(() => {
    const datos = this.qbeDatosGrafico();
    return datos.length > 0 ? datos[0].etiqueta : '-';
  });

  readonly qbeKpiPorcentajeLider = computed(() => {
    const datos = this.qbeDatosGrafico();
    return datos.length > 0 ? datos[0].porcentaje : 0;
  });

  // =========================================================================
  // ESTADO NIVEL 3: BUSINESS INTELLIGENCE (BI)
  // =========================================================================
  readonly biLoading = signal(false);
  readonly biDashboard = signal<BiDashboardResponse | null>(null);

  // =========================================================================
  // ESTADO NIVEL 4: ASISTENTE POR VOZ & IA
  // =========================================================================
  readonly asistenteLoading = signal(false);
  readonly asistentePregunta = signal('');
  readonly asistenteRespuesta = signal<AsistenteIaConsultaResponse | null>(null);
  readonly escuchandoVoz = signal(false);
  readonly speechRecognitionDisponible = signal(false);
  /** Preferencia de cada persona en este navegador; apagada por defecto. */
  private static readonly CLAVE_LECTURA = 'nexomrp.reportes.leerEnVozAlta';
  readonly lecturaEnVozAlta = signal(InformesComponent.lecturaGuardada());
  /** El asistente por voz es del plan Avanzado: sin el módulo no se muestra su pestaña. */
  readonly asistenteVozDisponible = computed(() => this.auth.hasModule('REPORTES_IA'));
  private recognitionInstance: any = null;

  ngOnInit(): void {
    this.cargarCorridas();
    this.verificarSoporteVoz();
  }

  ngOnDestroy(): void {
    this.detenerEscuchaVoz();
    this.callarLectura();
  }

  /** Activa o apaga la lectura en voz alta; al apagarla se calla lo que se esté leyendo. */
  cambiarLecturaEnVozAlta(activa: boolean): void {
    this.lecturaEnVozAlta.set(activa);
    try {
      localStorage.setItem(InformesComponent.CLAVE_LECTURA, String(activa));
    } catch {
      // Sin almacenamiento del navegador, la preferencia dura solo mientras la página esté abierta.
    }
    if (!activa) this.callarLectura();
  }

  private callarLectura(): void {
    if ('speechSynthesis' in window) window.speechSynthesis.cancel();
  }

  cambiarPestana(p: 'inventario' | 'qbe' | 'bi' | 'asistente'): void {
    this.pestanaActiva.set(p);
    if (p === 'bi' && this.qbeTipoGrafico() === 'tabla') {
      this.qbeTipoGrafico.set('barras');
    }
    if ((p === 'qbe' || p === 'bi') && this.qbeEntidades().length === 0) {
      this.cargarMetadatosQbe();
    } else if (p === 'bi' && !this.qbeResultado()) {
      this.ejecutarConsultaQbe();
    } else if (p === 'asistente' && !this.asistenteRespuesta()) {
      this.consultarAsistente('Resumen de estado de inventario');
    }
  }

  irATableroBi(tipoGrafico: 'barras' | 'donut' | 'lineas' = 'barras'): void {
    this.qbeTipoGrafico.set(tipoGrafico);
    this.pestanaActiva.set('bi');
    if (!this.qbeResultado()) {
      this.ejecutarConsultaQbe();
    }
  }

  irAConsultaQbe(): void {
    this.pestanaActiva.set('qbe');
  }

  // ---------------------------------------------------------------------------
  // Lógica Nivel 1: Inventario Proyectado
  // ---------------------------------------------------------------------------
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
            this.corridaSeleccionadaId.set(corridasCompletadas[0].id);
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

  // ---------------------------------------------------------------------------
  // Lógica: Catálogo de Reportes Fijos / Generales
  // ---------------------------------------------------------------------------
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


  // ---------------------------------------------------------------------------
  // Lógica Nivel 2: QBE (Query By Example) & Text-to-QBE con IA
  // ---------------------------------------------------------------------------
  interpretarPromptIa(promptManual?: string): void {
    const prompt = (promptManual ?? this.qbePromptIa()).trim();
    if (!prompt) {
      this.messageService.add({
        severity: 'info',
        summary: 'Prompt Requerido',
        detail: 'Escribe una consulta o selecciona una de las sugerencias.',
      });
      return;
    }

    if (promptManual) {
      this.qbePromptIa.set(promptManual);
    }

    this.qbeInterpretandoIa.set(true);
    this.reportesService.interpretarQbe(prompt).subscribe({
      next: (res) => {
        this.qbeInterpretandoIa.set(false);
        if (res.sugerencias && res.sugerencias.length > 0) {
          this.qbeSugerenciasIa.set(res.sugerencias);
        }
        // Una pregunta que no se relacionó con nada no se convierte en una consulta inventada.
        this.qbeNoEntendido.set(!res.entendido);
        if (!res.entendido) {
          this.qbeExplicacionIa.set(null);
          this.qbeMotor.set(null);
          return;
        }
        this.qbeEntidadSeleccionada.set(res.entidadDetectada);
        this.qbeFiltros.set(res.consulta.filtros || []);
        this.qbeExplicacionIa.set(res.explicacion);
        this.qbeMotor.set(res.motor);
        this.ejecutarConsultaQbe();
      },
      error: () => {
        this.qbeInterpretandoIa.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'Error al Interpretar',
          detail: 'No se pudo interpretar la consulta en lenguaje natural.',
        });
      },
    });
  }

  aplicarSugerenciaQbe(sug: string): void {
    this.interpretarPromptIa(sug);
  }

  limpiarFiltrosQbe(): void {
    this.qbeFiltros.set([]);
    this.qbeExplicacionIa.set(null);
    this.qbeMotor.set(null);
    this.qbeNoEntendido.set(false);
    this.qbePromptIa.set('');
    this.ejecutarConsultaQbe();
  }

  toggleConstructorManual(): void {
    this.qbeMostrarConstructorManual.update((v) => !v);
  }

  dictarPromptQbe(): void {
    const SpeechRecognition = (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;
    if (!SpeechRecognition) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Micrófono No Soportado',
        detail: 'Tu navegador no soporta Web Speech Recognition API.',
      });
      return;
    }

    try {
      const recognition = new SpeechRecognition();
      recognition.lang = 'es-ES';
      recognition.interimResults = false;
      recognition.maxAlternatives = 1;

      recognition.onstart = () => {
        this.qbeDictandoPrompt.set(true);
      };

      recognition.onresult = (event: any) => {
        const transcript = event.results[0][0].transcript;
        this.qbePromptIa.set(transcript);
        this.qbeDictandoPrompt.set(false);
        this.interpretarPromptIa(transcript);
      };

      recognition.onerror = () => {
        this.qbeDictandoPrompt.set(false);
      };

      recognition.onend = () => {
        this.qbeDictandoPrompt.set(false);
      };

      recognition.start();
    } catch {
      this.qbeDictandoPrompt.set(false);
    }
  }

  cargarMetadatosQbe(): void {
    this.qbeLoading.set(true);
    this.reportesService.getMetadatosQbe().subscribe({
      next: (data) => {
        this.qbeEntidades.set(data);
        this.ejecutarConsultaQbe();
        this.cargarApoyosQbe();
      },
      error: (err) => {
        this.qbeLoading.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'Error al Cargar QBE',
          detail: err?.error?.message ?? 'No se pudieron obtener los metadatos de consulta.',
        });
      },
    });
  }

  cambiarEntidadQbe(entidad: string): void {
    this.qbeEntidadSeleccionada.set(entidad);
    const ent = this.qbeEntidades().find((e) => e.entidad === entidad);
    if (ent && ent.campos.length > 0) {
      this.qbeFiltros.set([
        { campo: ent.campos[0].campo, operador: 'CONTIENE', valor: '' },
      ]);
    } else {
      this.qbeFiltros.set([]);
    }
    this.ejecutarConsultaQbe();
  }

  agregarFiltroQbe(): void {
    const ent = this.qbeEntidadActual();
    if (!ent || ent.campos.length === 0) return;
    this.qbeFiltros.update((f) => [
      ...f,
      { campo: ent.campos[0].campo, operador: 'CONTIENE', valor: '' },
    ]);
  }

  eliminarFiltroQbe(index: number): void {
    this.qbeFiltros.update((f) => f.filter((_, i) => i !== index));
  }

  ejecutarConsultaQbe(): void {
    this.qbeLoading.set(true);
    this.qbeFiltroSeleccionGrafico.set(null);
    const request: QbeConsultaRequest = {
      entidad: this.qbeEntidadSeleccionada(),
      filtros: this.qbeFiltros().filter((f) => f.valor && f.valor.trim() !== ''),
      pagina: 0,
      tamano: FILAS_QBE,
    };

    this.reportesService.consultarQbe(request).subscribe({
      next: (res) => {
        this.qbeResultado.set(res);
        this.qbeLoading.set(false);
        // Al cambiar de conjunto de datos se agrupa por un campo con pocas categorías (clase ABC,
        // tipo, estado...) en lugar del código, que daría una barra por registro.
        const categs = this.qbeCamposCategoricos();
        if (!categs.includes(this.qbeCampoAgrupacion()) && categs.length > 0) {
          const preferidos = ['clasificacionAbc', 'tipo', 'tipoOrden', 'estado', 'nombreAlmacen', 'almacen', 'cliente', 'origen'];
          this.qbeCampoAgrupacion.set(preferidos.find((c) => categs.includes(c)) ?? categs[0]);
        }
        const nums = this.qbeCamposNumericos();
        if (!nums.includes(this.qbeCampoMetrica()) && nums.length > 0) {
          this.qbeCampoMetrica.set(nums[0]);
        }
      },
      error: (err) => {
        this.qbeLoading.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'Error en Consulta QBE',
          detail: err?.error?.message ?? 'No se pudo procesar la consulta QBE.',
        });
      },
    });
  }

  seleccionarTipoGraficoQbe(tipo: TipoGraficoQbe): void {
    this.qbeTipoGrafico.set(tipo);
    this.qbeFiltroSeleccionGrafico.set(null);
  }

  filtrarPorCategoriaGrafico(categoria: string): void {
    if (this.qbeFiltroSeleccionGrafico() === categoria) {
      this.qbeFiltroSeleccionGrafico.set(null);
    } else {
      this.qbeFiltroSeleccionGrafico.set(categoria);
    }
  }

  limpiarFiltroCategoriaGrafico(): void {
    this.qbeFiltroSeleccionGrafico.set(null);
  }

  exportarQbeCsv(): void {
    this.exportarQbe('csv');
  }

  exportarQbe(formato: FormatoExportacionQbe): void {
    this.qbeExportando.set(true);
    const request: QbeConsultaRequest = {
      entidad: this.qbeEntidadSeleccionada(),
      filtros: this.qbeFiltros().filter((f) => f.valor && f.valor.trim() !== ''),
      pagina: 0,
      tamano: 5000,
    };

    this.reportesService.exportarQbe(request, formato).subscribe({
      next: (blob) => {
        const timestamp = new Date().toISOString().replace(/[-:T]/g, '').slice(0, 14);
        this.reportesService.descargarArchivo(blob, `Consulta_QBE_${request.entidad}_${timestamp}.${formato}`);
        this.qbeExportando.set(false);
      },
      error: () => {
        this.qbeExportando.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'No se pudo exportar',
          detail: 'Vuelve a intentarlo en unos segundos.',
        });
      },
    });
  }

  /** Ejemplos con los nombres reales de la empresa y las consultas guardadas. */
  private cargarApoyosQbe(): void {
    this.reportesService.getSugerenciasQbe().subscribe({
      next: (sugerencias) => {
        if (sugerencias.length > 0) this.qbeSugerenciasIa.set(sugerencias);
      },
      error: () => undefined,
    });
    this.reportesService.getConsultasQbeGuardadas().subscribe({
      next: (consultas) => this.qbeConsultasGuardadas.set(consultas),
      error: () => undefined,
    });
  }

  /** Nombre legible de un campo de la entidad consultada: leadTime → Tiempo de Entrega (Días). */
  etiquetaCampoQbe(campo: string): string {
    return this.qbeEntidadActual()?.campos.find((c) => c.campo === campo)?.etiqueta ?? campo;
  }

  /** Código interno en palabras: MATERIA_PRIMA → Materia prima. */
  legible(codigo: unknown): string {
    if (codigo === null || codigo === undefined || codigo === '') return '-';
    return this.codigoLegible.transform(String(codigo));
  }

  /** Respuesta del asistente: los códigos y los sí o no en palabras; el resto, tal cual. */
  legibleSiEsCodigo(valor: unknown): string {
    if (valor === null || valor === undefined || valor === '') return '-';
    if (typeof valor === 'boolean') return valor ? 'Sí' : 'No';
    return typeof valor === 'string' && /^[A-Z]+_[A-Z_]+$/.test(valor) ? this.legible(valor) : String(valor);
  }

  /** Valor para mostrar: PRODUCTO_TERMINADO → Producto terminado, true → Sí. */
  valorCeldaQbe(campo: string, valor: unknown): string {
    if (valor === null || valor === undefined || valor === '') return '-';
    const tipo = this.qbeEntidadActual()?.campos.find((c) => c.campo === campo)?.tipo;
    if (tipo === 'BOOLEANO') return String(valor) === 'true' ? 'Sí' : 'No';
    if (tipo === 'OPCION') return this.legible(valor);
    return String(valor);
  }

  /** "Clase ABC es A", "Tiempo de Entrega (Días) mayor que 3". */
  describirFiltroQbe(filtro: QbeFiltro): string {
    const operadores: Record<string, string> = {
      IGUAL: 'es',
      DIFERENTE: 'no es',
      CONTIENE: 'contiene',
      MAYOR_QUE: 'mayor que',
      MENOR_QUE: 'menor que',
      ENTRE: 'entre',
    };
    const valor = this.valorCeldaQbe(filtro.campo, filtro.valor);
    const hasta = filtro.operador === 'ENTRE' ? ` y ${filtro.valorHasta ?? ''}` : '';
    return `${this.etiquetaCampoQbe(filtro.campo)} ${operadores[filtro.operador] ?? filtro.operador} ${valor}${hasta}`;
  }

  abrirGuardarConsultaQbe(): void {
    this.qbeNombreGuardar.set(this.qbePromptIa().trim().slice(0, 120));
    this.qbeMostrarGuardar.set(true);
  }

  guardarConsultaQbe(): void {
    const nombre = this.qbeNombreGuardar().trim();
    if (!nombre || this.qbeGuardando()) return;
    const configuracion: ConfiguracionConsultaQbe = {
      entidad: this.qbeEntidadSeleccionada(),
      filtros: this.qbeFiltros().filter((f) => f.valor && f.valor.trim() !== ''),
      pregunta: this.qbePromptIa().trim() || undefined,
    };
    this.qbeGuardando.set(true);
    this.reportesService
      .guardarConsultaQbe({
        nombre,
        descripcion: this.qbeExplicacionIa() ?? '',
        entidad: configuracion.entidad,
        configuracionJson: JSON.stringify(configuracion),
      })
      .subscribe({
        next: (guardada) => {
          this.qbeConsultasGuardadas.update((lista) => [guardada, ...lista]);
          this.qbeGuardando.set(false);
          this.qbeMostrarGuardar.set(false);
          this.messageService.add({ severity: 'success', summary: 'Consulta guardada', detail: nombre });
        },
        error: (err) => {
          this.qbeGuardando.set(false);
          this.messageService.add({
            severity: 'error',
            summary: 'No se pudo guardar la consulta',
            detail: err?.error?.message ?? 'Vuelve a intentarlo en unos segundos.',
          });
        },
      });
  }

  aplicarConsultaGuardadaQbe(consulta: ConsultaQbeGuardadaItem): void {
    let configuracion: ConfiguracionConsultaQbe;
    try {
      configuracion = JSON.parse(consulta.configuracionJson) as ConfiguracionConsultaQbe;
    } catch {
      configuracion = { entidad: consulta.entidad, filtros: [] };
    }
    this.qbeEntidadSeleccionada.set(configuracion.entidad || consulta.entidad);
    this.qbeFiltros.set(configuracion.filtros ?? []);
    this.qbePromptIa.set(configuracion.pregunta ?? '');
    this.qbeExplicacionIa.set(`Consulta guardada: ${consulta.nombre}.`);
    this.qbeMotor.set(null);
    this.qbeNoEntendido.set(false);
    this.ejecutarConsultaQbe();
  }

  eliminarConsultaGuardadaQbe(consulta: ConsultaQbeGuardadaItem): void {
    this.reportesService.eliminarConsultaQbe(consulta.id).subscribe({
      next: () => {
        this.qbeConsultasGuardadas.update((lista) => lista.filter((c) => c.id !== consulta.id));
        this.qbeBorrandoId.set(null);
      },
      error: () => {
        this.qbeBorrandoId.set(null);
        this.messageService.add({
          severity: 'error',
          summary: 'No se pudo borrar la consulta',
          detail: 'Vuelve a intentarlo en unos segundos.',
        });
      },
    });
  }

  // ---------------------------------------------------------------------------
  // Lógica Nivel 3: Business Intelligence (BI)
  // ---------------------------------------------------------------------------
  cargarDashboardBi(): void {
    this.biLoading.set(true);
    this.reportesService.getDashboardBi().subscribe({
      next: (data) => {
        this.biDashboard.set(data);
        this.biLoading.set(false);
      },
      error: (err) => {
        this.biLoading.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'Error al Cargar BI',
          detail: err?.error?.message ?? 'No se pudieron obtener las métricas de inteligencia de negocios.',
        });
      },
    });
  }

  // ---------------------------------------------------------------------------
  // Lógica Nivel 4: Asistente de Reportes por Voz & IA
  // ---------------------------------------------------------------------------
  verificarSoporteVoz(): void {
    const SpeechRecognition = (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;
    this.speechRecognitionDisponible.set(!!SpeechRecognition);
  }

  iniciarEscuchaVoz(): void {
    const SpeechRecognition = (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;
    if (!SpeechRecognition) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Micrófono No Soportado',
        detail: 'Tu navegador no soporta Web Speech Recognition API.',
      });
      return;
    }

    try {
      this.recognitionInstance = new SpeechRecognition();
      this.recognitionInstance.lang = 'es-ES';
      this.recognitionInstance.interimResults = false;
      this.recognitionInstance.maxAlternatives = 1;

      this.recognitionInstance.onstart = () => {
        this.escuchandoVoz.set(true);
      };

      this.recognitionInstance.onresult = (event: any) => {
        const transcript = event.results[0][0].transcript;
        this.asistentePregunta.set(transcript);
        this.escuchandoVoz.set(false);
        this.consultarAsistente(transcript);
      };

      this.recognitionInstance.onerror = () => {
        this.escuchandoVoz.set(false);
      };

      this.recognitionInstance.onend = () => {
        this.escuchandoVoz.set(false);
      };

      this.recognitionInstance.start();
    } catch {
      this.escuchandoVoz.set(false);
    }
  }

  detenerEscuchaVoz(): void {
    if (this.recognitionInstance) {
      this.recognitionInstance.stop();
      this.escuchandoVoz.set(false);
    }
  }

  consultarAsistente(preguntaPrevia?: string): void {
    const pregunta = preguntaPrevia ?? this.asistentePregunta();
    if (!pregunta.trim()) return;

    this.asistenteLoading.set(true);
    this.reportesService.consultarAsistenteIa(pregunta).subscribe({
      next: (res) => {
        this.asistenteRespuesta.set(res);
        this.asistenteLoading.set(false);
        if (res.mensajeVoz && this.lecturaEnVozAlta()) {
          this.reproducirAudio(res.mensajeVoz);
        }
      },
      error: () => {
        this.asistenteLoading.set(false);
      },
    });
  }

  reproducirAudio(texto: string): void {
    if (!('speechSynthesis' in window)) return;
    try {
      window.speechSynthesis.cancel();
      const utterance = new SpeechSynthesisUtterance(texto);
      utterance.lang = 'es-ES';
      utterance.rate = 1.0;
      window.speechSynthesis.speak(utterance);
    } catch {
      // Ignorar si el navegador bloquea la síntesis automática
    }
  }

  private static lecturaGuardada(): boolean {
    try {
      return localStorage.getItem(InformesComponent.CLAVE_LECTURA) === 'true';
    } catch {
      return false;
    }
  }

  getObjetoKeys(obj: any): string[] {
    return obj ? Object.keys(obj) : [];
  }

  /** QUIEBRES_STOCK → Quiebres stock. */
  etiquetaIntencion(intencion?: string): string {
    const texto = (intencion ?? '').replace(/_/g, ' ').toLowerCase();
    return texto.charAt(0).toUpperCase() + texto.slice(1);
  }

  /** Nombre de columna legible: cantidadFaltante → Cantidad faltante. */
  etiquetaCampo(campo: string): string {
    const conocidas: Record<string, string> = {
      accion: 'Acción',
      atpDisponible: 'ATP disponible',
      claseAbc: 'Clase ABC',
      codigo: 'Código',
      descripcion: 'Descripción',
      mpsFinal: 'MPS final',
      semanaQuiebre: 'Semana de quiebre',
    };
    if (conocidas[campo]) return conocidas[campo];
    const texto = campo.replace(/([a-z])([A-Z])/g, '$1 $2').toLowerCase();
    return texto.charAt(0).toUpperCase() + texto.slice(1);
  }

  /** El asistente marca énfasis con **negrita** y *cursiva*: se muestran sin los asteriscos. */
  readonly mensajeAsistenteHtml = computed(() => {
    const escapado = (this.asistenteRespuesta()?.mensajeTexto ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;');
    return escapado
      .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
      .replace(/\*(.+?)\*/g, '<em>$1</em>')
      .replace(/^- /gm, '• ');
  });
}

import { computed, inject, Injectable, signal } from '@angular/core';
import { escuchar } from '@core/voz/dictado';
import { legible } from '@shared/pipes/legible.pipe';
import { MessageService } from 'primeng/api';
import {
  QbeConsultaRequest,
  QbeEntidadMetadato,
  QbeFiltro,
  ConsultaQbeGuardadaItem,
  ConfiguracionConsultaQbe,
  FormatoExportacionQbe,
  QbeGraficoSerieItem,
  QbeResultadoResponse,
  TipoAgregacionQbe,
  TipoGraficoQbe,
} from '../models/reportes.models';
import { ReportesService } from './reportes.service';

export type PestanaReportes = 'inventario' | 'qbe' | 'bi' | 'asistente';

const SIN_ASIGNAR = '(Sin asignar)';
/** El tablero calcula sobre todas las filas (hasta el tope del servidor); las tablas muestran las primeras. */
const FILAS_QBE = 5000;
const FILAS_EN_TABLA = 100;
const CATEGORIAS_EN_GRAFICO = 30;
/** Campos con cantidades: se suman en el tablero y no sirven para agrupar. */
const CAMPOS_NUMERICOS = [
  'cantidad', 'cantidadDisponible', 'cantidadReservada', 'cantidadSugerida', 'cantidadMpsFinal',
  'cantidadPronosticada', 'cantidadPedidosFirmes', 'disponibleParaPrometer', 'leadTime', 'precioUnitario', 'tiempoEntrega',
  'total', 'cantidadRecibida', 'pendiente', 'cantidadPlanificada', 'cantidadProducida', 'merma',
];

/**
 * El campo como se diría en una frase: "Nombre Almacén" → "almacén", "Descripción Artículo" → "artículo",
 * "Clase ABC" → "clase ABC". Es la misma regla que usa el servidor al explicar la consulta.
 */
export function nombreNatural(etiqueta: string): string {
  let texto = etiqueta.trim();
  for (const prefijo of ['nombre de ', 'nombre del ', 'nombre ', 'descripción de ', 'descripción del ', 'descripción ']) {
    if (texto.length > prefijo.length && texto.toLowerCase().startsWith(prefijo)) {
      texto = texto.slice(prefijo.length);
      break;
    }
  }
  return texto
    .split(' ')
    .map((p) => (p.length > 1 && p === p.toUpperCase() && p !== p.toLowerCase() ? p : p.toLowerCase()))
    .join(' ');
}

/** Valor con el que se agrupa una fila en el gráfico del tablero. */
function claveGrupoQbe(valor: unknown): string {
  return valor !== undefined && valor !== null && String(valor).trim() !== '' ? String(valor) : SIN_ASIGNAR;
}

/** La consulta activa, que comparten Consultas QBE y Tablero BI, y la pestaña abierta. */
@Injectable()
export class QbeEstado {
  private readonly reportesService = inject(ReportesService);
  private readonly messageService = inject(MessageService);

  readonly pestanaActiva = signal<PestanaReportes>('inventario');
  readonly visitadas = signal<ReadonlySet<PestanaReportes>>(new Set<PestanaReportes>(['inventario']));

  cambiarPestana(p: PestanaReportes): void {
    this.abrir(p);
    if (p === 'bi' && this.qbeTipoGrafico() === 'tabla') {
      this.qbeTipoGrafico.set('barras');
    }
    if ((p === 'qbe' || p === 'bi') && this.qbeEntidades().length === 0) {
      this.cargarMetadatosQbe();
    } else if (p === 'bi' && !this.qbeResultado()) {
      this.ejecutarConsultaQbe();
    }
  }

  irATableroBi(tipoGrafico: 'barras' | 'donut' | 'lineas' = 'barras'): void {
    this.qbeTipoGrafico.set(tipoGrafico);
    this.abrir('bi');
    if (!this.qbeResultado()) {
      this.ejecutarConsultaQbe();
    }
  }

  irAConsultaQbe(): void {
    this.abrir('qbe');
  }

  dictarPromptQbe(): void {
    const escucha = escuchar(
      (texto) => {
        this.qbePromptIa.set(texto);
        this.interpretarPromptIa(texto);
      },
      (activa) => this.qbeDictandoPrompt.set(activa),
    );
    if (!escucha) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Micrófono no disponible',
        detail: 'Tu navegador no permite dictar por voz. Escribe la pregunta.',
      });
    }
  }

  private abrir(p: PestanaReportes): void {
    this.pestanaActiva.set(p);
    this.visitadas.update((v) => new Set(v).add(p));
  }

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

  /** Orden y cantidad que pidió la frase ("los 5 que más tardan"); se olvidan al editar a mano. */
  private readonly qbeOrden = signal<Partial<Pick<QbeConsultaRequest, 'ordenCampo' | 'ordenDireccion' | 'tamano'>>>({});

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

  /** La pregunta pidió un resumen ("stock por almacén"): Consultas lo muestra sobre la tabla. */
  readonly qbeResumenPedido = signal(false);

  readonly qbeResumenGrupos = computed(() => this.qbeDatosGrafico().slice(0, 10));

  readonly qbeFiltroSeleccionGrafico = signal<string | null>(null);

  readonly qbeEntidadActual = computed(() => {
    const id = this.qbeEntidadSeleccionada();
    return this.qbeEntidades().find((e) => e.entidad === id) ?? null;
  });

  readonly qbeCamposCategoricos = computed(() => {
    const cols = this.qbeResultado()?.columnas ?? [];
    return cols.filter((c) => !['id', 'idArticulo', 'idAlmacen', 'idPedido', ...CAMPOS_NUMERICOS].includes(c));
  });

  readonly qbeCamposNumericos = computed(() => {
    const cols = this.qbeResultado()?.columnas ?? [];
    return cols.filter((c) => [...CAMPOS_NUMERICOS, 'anio', 'semanaPeriodo'].includes(c));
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

  /** "Resumen por almacén": el campo agrupado dicho en una frase. */
  readonly qbeAgrupacionNombre = computed(() => nombreNatural(this.qbeAgrupacionEtiqueta()));

  readonly qbeCalculoTexto = computed(() => {
    const tipo = this.qbeTipoAgregacion();
    if (tipo === 'CONTEO') return 'conteo de registros';
    const calculo = tipo === 'SUMA' ? 'suma' : 'promedio';
    const campo = this.qbeCampoMetrica();
    return campo ? `${calculo} de ${nombreNatural(this.etiquetaCampoQbe(campo))}` : calculo;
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
        this.aplicarConsulta(res.consulta, res.entidadDetectada);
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

  private aplicarConsulta(consulta: QbeConsultaRequest, entidad: string): void {
    const agrupacion = consulta.agrupacion ?? null;
    this.qbeResumenPedido.set(!!agrupacion);
    if (agrupacion) {
      this.qbeCampoAgrupacion.set(agrupacion.campo);
      this.qbeTipoAgregacion.set(agrupacion.tipo);
      if (agrupacion.metrica) this.qbeCampoMetrica.set(agrupacion.metrica);
    }
    this.qbeEntidadSeleccionada.set(entidad);
    this.qbeFiltros.set(consulta.filtros || []);
    this.qbeOrden.set({
      ordenCampo: consulta.ordenCampo,
      ordenDireccion: consulta.ordenDireccion,
      // 25 es lo que propone el intérprete sin pedido expreso: la tabla y el tablero usan todas las filas.
      tamano: consulta.tamano && consulta.tamano < 25 ? consulta.tamano : undefined,
    });
  }

  /** Lleva a Consultas lo que respondió el asistente, para verlo completo y exportarlo. */
  abrirConsulta(consulta: QbeConsultaRequest, pregunta: string): void {
    this.aplicarConsulta(consulta, consulta.entidad);
    this.qbePromptIa.set(pregunta);
    this.qbeExplicacionIa.set('Consulta del asistente, con todos sus registros.');
    this.qbeMostrarConstructorManual.set(false);
    this.qbeMotor.set(null);
    this.abrir('qbe');
    if (this.qbeEntidades().length === 0) {
      this.cargarMetadatosQbe();
    } else {
      this.ejecutarConsultaQbe();
    }
  }

  aplicarSugerenciaQbe(sug: string): void {
    this.interpretarPromptIa(sug);
  }

  limpiarFiltrosQbe(): void {
    this.qbeFiltros.set([]);
    this.qbeResumenPedido.set(false);
    this.qbeOrden.set({});
    this.qbeExplicacionIa.set(null);
    this.qbeMotor.set(null);
    this.qbeNoEntendido.set(false);
    this.qbePromptIa.set('');
    this.ejecutarConsultaQbe();
  }

  toggleConstructorManual(): void {
    this.qbeMostrarConstructorManual.update((v) => !v);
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
    this.qbeOrden.set({});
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
      ...this.ordenSinVacios(),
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

  private ordenSinVacios(): Partial<QbeConsultaRequest> {
    const { ordenCampo, ordenDireccion, tamano } = this.qbeOrden();
    return { ...(ordenCampo ? { ordenCampo, ordenDireccion } : {}), ...(tamano ? { tamano } : {}) };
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

  /** Valor para mostrar: PRODUCTO_TERMINADO → Producto terminado, true → Sí. */
  valorCeldaQbe(campo: string, valor: unknown): string {
    if (valor === null || valor === undefined || valor === '') return '-';
    const tipo = this.qbeEntidadActual()?.campos.find((c) => c.campo === campo)?.tipo;
    if (tipo === 'BOOLEANO') return String(valor) === 'true' ? 'Sí' : 'No';
    if (tipo === 'OPCION') return legible(valor);
    if (tipo === 'NUMERO') return Number(valor).toLocaleString('es-BO', { maximumFractionDigits: 2 });
    if (tipo === 'FECHA') return String(valor).slice(0, 10).split('-').reverse().join('/');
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
    const hasta = filtro.operador === 'ENTRE' ? ` y ${this.valorCeldaQbe(filtro.campo, filtro.valorHasta)}` : '';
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
}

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
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { MrpCorridaResponse, MrpMatrizFilaResponse } from '../../mrp/models/mrp.models';
import {
  AsistenteIaConsultaResponse,
  BiDashboardResponse,
  FaltanteCriticoItem,
  FilaInventarioProyectadoUi,
  InventarioProyectadoReportResponse,
  QbeConsultaRequest,
  QbeEntidadMetadato,
  QbeFiltro,
  QbeGraficoSerieItem,
  QbeResultadoResponse,
  TipoAgregacionQbe,
  TipoGraficoQbe,
} from '../models/reportes.models';
import { ReportesService } from '../services/reportes.service';

interface OpcionCorrida {
  label: string;
  value: number;
}

interface OpcionAbc {
  label: string;
  value: string;
}

@Component({
  selector: 'app-informes',
  standalone: true,
  imports: [
    CommonModule,
    DecimalPipe,
    FormsModule,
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
  // ESTADO NIVEL 1: INVENTARIO PROYECTADO Y FALTANTES (HU-38 / HU-40)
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
        label: `${c.codigo} - ${c.tipo} (${fecha})`,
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
  readonly qbeFiltros = signal<QbeFiltro[]>([
    { campo: 'clasificacionAbc', operador: 'IGUAL', valor: 'A' },
  ]);
  readonly qbeResultado = signal<QbeResultadoResponse | null>(null);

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
      const rawKey = f[campoEje];
      const key = rawKey !== undefined && rawKey !== null && String(rawKey).trim() !== ''
        ? String(rawKey)
        : '(Sin asignar)';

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
    return items.map((it) => {
      const pct = sumaTotalMetrica > 0 ? Math.round((it.valor / sumaTotalMetrica) * 1000) / 10 : 0;
      const color = paleta[colorIdx % paleta.length];
      colorIdx++;
      return {
        etiqueta: it.key,
        valor: it.valor,
        porcentaje: pct,
        color,
        registros: it.count,
        detalle: `${it.valor} (${pct}%)`,
      };
    });
  });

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

    return res.filas.filter((f) => {
      const raw = f[campoEje];
      const val = raw !== undefined && raw !== null ? String(raw) : '(Sin asignar)';
      return val === filtro;
    });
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
  private recognitionInstance: any = null;

  ngOnInit(): void {
    this.cargarCorridas();
    this.verificarSoporteVoz();
  }

  ngOnDestroy(): void {
    this.detenerEscuchaVoz();
  }

  cambiarPestana(p: 'inventario' | 'qbe' | 'bi' | 'asistente'): void {
    this.pestanaActiva.set(p);
    if ((p === 'qbe' || p === 'bi') && this.qbeEntidades().length === 0) {
      this.cargarMetadatosQbe();
    } else if (p === 'bi') {
      if (this.qbeTipoGrafico() === 'tabla') {
        this.qbeTipoGrafico.set('barras');
      }
      if (!this.qbeResultado()) {
        this.ejecutarConsultaQbe();
      }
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
    const soloQuiebres = this.soloFaltantesCriticos();

    const request$ = soloQuiebres
      ? this.reportesService.exportarFaltantesCriticos(corridaId, formato, this.filtroAbc())
      : this.reportesService.exportarInventarioProyectado(corridaId, formato, this.filtroAbc());

    const prefijo = soloQuiebres ? 'Faltantes_Criticos' : 'Inventario_Proyectado';
    const timestamp = new Date().toISOString().replace(/[-:T]/g, '').slice(0, 15);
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
        this.qbeEntidadSeleccionada.set(res.entidadDetectada);
        this.qbeFiltros.set(res.consulta.filtros || []);
        this.qbeExplicacionIa.set(res.explicacion);
        if (res.sugerencias && res.sugerencias.length > 0) {
          this.qbeSugerenciasIa.set(res.sugerencias);
        }

        this.messageService.add({
          severity: 'success',
          summary: 'Consulta Interpretada',
          detail: `Entidad: ${res.entidadDetectada} (${res.consulta.filtros?.length ?? 0} filtros aplicados).`,
        });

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
      tamano: 100,
    };

    this.reportesService.consultarQbe(request).subscribe({
      next: (res) => {
        this.qbeResultado.set(res);
        this.qbeLoading.set(false);
        const categs = this.qbeCamposCategoricos();
        if (!this.qbeCampoAgrupacion() && categs.length > 0) {
          this.qbeCampoAgrupacion.set(categs[0]);
        }
        const nums = this.qbeCamposNumericos();
        if (!this.qbeCampoMetrica() && nums.length > 0) {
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
    this.qbeExportando.set(true);
    const request: QbeConsultaRequest = {
      entidad: this.qbeEntidadSeleccionada(),
      filtros: this.qbeFiltros().filter((f) => f.valor && f.valor.trim() !== ''),
      pagina: 0,
      tamano: 5000,
    };

    this.reportesService.exportarQbeCsv(request).subscribe({
      next: (blob) => {
        const timestamp = new Date().toISOString().replace(/[-:T]/g, '').slice(0, 15);
        this.reportesService.descargarArchivo(blob, `Consulta_QBE_${request.entidad}_${timestamp}.csv`);
        this.qbeExportando.set(false);
      },
      error: () => {
        this.qbeExportando.set(false);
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
        if (res.mensajeVoz) {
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

  getObjetoKeys(obj: any): string[] {
    return obj ? Object.keys(obj) : [];
  }
}

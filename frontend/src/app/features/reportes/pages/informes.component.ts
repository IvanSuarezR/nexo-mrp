import { CommonModule, DatePipe, DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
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
  FaltanteCriticoItem,
  FilaInventarioProyectadoUi,
  InventarioProyectadoReportResponse,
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
export class InformesComponent implements OnInit {
  private readonly reportesService = inject(ReportesService);
  private readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);

  // Permisos
  readonly canExportar = computed(() => {
    return (
      this.auth.hasPermission(Permissions.REPORTES_EXPORTAR) ||
      this.auth.hasAnyRole(['ADMINISTRADOR', 'PLANIFICADOR', 'JEFE_PRODUCCION'])
    );
  });

  // Estado reactivo principal
  readonly loading = signal(false);
  readonly exportando = signal(false);
  readonly error = signal<string | null>(null);

  // Corridas y selección
  readonly corridas = signal<MrpCorridaResponse[]>([]);
  readonly corridaSeleccionadaId = signal<number | null>(null);

  // Datos sin procesar recibidos del backend
  readonly inventarioReporte = signal<InventarioProyectadoReportResponse | null>(null);
  readonly faltantesCriticos = signal<FaltanteCriticoItem[]>([]);
  readonly matrizMrp = signal<MrpMatrizFilaResponse[]>([]);

  // Filtros de usuario (HU-38)
  readonly filtroTexto = signal('');
  readonly soloFaltantesCriticos = signal(false);
  readonly filtroAbc = signal('');

  // Opciones para filtros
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

  // Matriz unificada de inventario proyectado período a período
  readonly filasProyectadas = computed<FilaInventarioProyectadoUi[]>(() => {
    const reporte = this.inventarioReporte();
    if (!reporte || !reporte.items || reporte.items.length === 0) {
      return [];
    }

    const matriz = this.matrizMrp();
    // Indexar matriz por `articuloId_periodoSemana` para búsqueda O(1)
    const mapaMatriz = new Map<string, MrpMatrizFilaResponse>();
    for (const fila of matriz) {
      mapaMatriz.set(`${fila.articuloId}_${fila.periodoSemana}`, fila);
    }

    const resultado: FilaInventarioProyectadoUi[] = [];

    for (const art of reporte.items) {
      let balancePrevio = art.stockActual;

      for (let i = 0; i < art.periodos.length; i++) {
        const p = art.periodos[i];
        const key = `${art.articuloId}_${p.semana}`;
        const filaMatriz = mapaMatriz.get(key);

        const necesidadesBrutas = filaMatriz ? filaMatriz.necesidadesBrutas : 0;
        const recepciones = filaMatriz
          ? filaMatriz.recepcionesProgramadas + filaMatriz.recepcionOrdenesPlanificadas
          : 0;

        const invInicial = i === 0 ? art.stockActual : balancePrevio;
        const invProyectado = p.inventarioProyectado;
        balancePrevio = invProyectado;

        const esQuiebre = p.alerta === 'QUIEBRE' || invProyectado < 0;
        const esBajoSeguridad = !esQuiebre && (p.alerta === 'SEGURIDAD' || invProyectado <= art.stockSeguridad);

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
          necesidadesBrutas,
          recepciones,
          inventarioProyectado: invProyectado,
          stockSeguridad: art.stockSeguridad,
          alerta: esQuiebre ? 'QUIEBRE' : esBajoSeguridad ? 'SEGURIDAD' : 'NORMAL',
          esCritico: esQuiebre || esBajoSeguridad,
          accionRecomendada: art.clasificacionAbc?.includes('FABRICADO') ? 'PRODUCCIÓN' : 'COMPRA',
        });
      }
    }

    return resultado;
  });

  // Filas finales aplicando los filtros dinámicos (HU-38)
  readonly filasFiltradas = computed<FilaInventarioProyectadoUi[]>(() => {
    let filas = this.filasProyectadas();
    const soloCriticos = this.soloFaltantesCriticos();
    const texto = this.filtroTexto().trim().toLowerCase();
    const abc = this.filtroAbc();

    if (soloCriticos) {
      filas = filas.filter((f) => f.esCritico);
    }

    if (abc) {
      filas = filas.filter((f) => f.clasificacionAbc === abc);
    }

    if (texto) {
      filas = filas.filter(
        (f) =>
          f.codigo.toLowerCase().includes(texto) ||
          f.descripcion.toLowerCase().includes(texto)
      );
    }

    return filas;
  });

  // Métricas e indicadores de planta (KPI Cards)
  readonly metricas = computed(() => {
    const filas = this.filasProyectadas();
    const idsArticulos = new Set(filas.map((f) => f.articuloId));
    const totalArticulos = idsArticulos.size;

    const articulosConQuiebre = new Set(
      filas.filter((f) => f.alerta === 'QUIEBRE').map((f) => f.articuloId)
    ).size;

    const articulosBajoSeguridad = new Set(
      filas.filter((f) => f.alerta === 'SEGURIDAD').map((f) => f.articuloId)
    ).size;

    const articulosEstables = Math.max(0, totalArticulos - articulosConQuiebre - articulosBajoSeguridad);

    return {
      totalArticulos,
      articulosConQuiebre,
      articulosBajoSeguridad,
      articulosEstables,
      totalRegistros: this.filasFiltradas().length,
    };
  });

  ngOnInit(): void {
    this.cargarCorridas();
  }

  cargarCorridas(): void {
    this.loading.set(true);
    this.error.set(null);

    this.reportesService.getCorridas().subscribe({
      next: (corridas) => {
        this.corridas.set(corridas);
        // Seleccionar la corrida más reciente completada o la primera disponible
        const completada = corridas.find((c) => c.estado === 'COMPLETADA') || corridas[0];
        if (completada) {
          this.corridaSeleccionadaId.set(completada.id);
          this.cargarReporte();
        } else {
          this.loading.set(false);
        }
      },
      error: (err) => {
        this.loading.set(false);
        this.error.set(
          err.error?.message || 'Error al cargar las ejecuciones MRP disponibles.'
        );
      },
    });
  }

  onCorridaChange(nuevoId: number): void {
    this.corridaSeleccionadaId.set(nuevoId);
    this.cargarReporte();
  }

  cargarReporte(): void {
    const corridaId = this.corridaSeleccionadaId();
    this.loading.set(true);
    this.error.set(null);

    // Cargar Inventario Proyectado, Faltantes y Matriz APICS en paralelo
    this.reportesService.getInventarioProyectado(corridaId, this.filtroAbc()).subscribe({
      next: (reporte) => {
        this.inventarioReporte.set(reporte);

        if (corridaId != null) {
          // Cargar matriz APICS para cruzar Necesidades Brutas y Recepciones
          this.reportesService.getMatrizCorrida(corridaId).subscribe({
            next: (matriz) => {
              this.matrizMrp.set(matriz);
              this.loading.set(false);
            },
            error: () => {
              // Si falla matriz, mantenemos el reporte con valores en 0 sin bloquear la vista
              this.matrizMrp.set([]);
              this.loading.set(false);
            },
          });

          // Cargar faltantes críticos analíticos
          this.reportesService.getFaltantesCriticos(corridaId, this.filtroAbc()).subscribe({
            next: (faltantes) => this.faltantesCriticos.set(faltantes),
            error: () => this.faltantesCriticos.set([]),
          });
        } else {
          this.loading.set(false);
        }
      },
      error: (err) => {
        this.loading.set(false);
        this.error.set(
          err.error?.message || 'Error al obtener los datos de inventario proyectado.'
        );
      },
    });
  }

  /**
   * Exporta a formato binario Excel o PDF (HU-40)
   */
  exportar(formato: 'xlsx' | 'pdf'): void {
    if (!this.canExportar() || this.exportando()) return;

    const corridaId = this.corridaSeleccionadaId();
    const soloCriticos = this.soloFaltantesCriticos();
    this.exportando.set(true);

    const accion$ = soloCriticos
      ? this.reportesService.exportarFaltantesCriticos(corridaId, formato, this.filtroAbc())
      : this.reportesService.exportarInventarioProyectado(corridaId, formato, this.filtroAbc());

    accion$.subscribe({
      next: (blob) => {
        this.exportando.set(false);
        const prefijo = soloCriticos ? 'Faltantes_Criticos' : 'Inventario_Proyectado';
        const timestamp = new Date().toISOString().replace(/[:.]/g, '-').slice(0, 19);
        const nombreArchivo = `${prefijo}_Corrida_${corridaId || 'Auto'}_${timestamp}.${formato}`;

        this.reportesService.descargarArchivo(blob, nombreArchivo);

        this.messageService.add({
          severity: 'success',
          summary: 'Exportación completada',
          detail: `Archivo ${nombreArchivo} generado y descargado correctamente.`,
        });
      },
      error: (err) => {
        this.exportando.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'Error en la exportación',
          detail: err.error?.message || `No fue posible exportar el reporte a ${formato.toUpperCase()}.`,
        });
      },
    });
  }

  limpiarFiltros(): void {
    this.filtroTexto.set('');
    this.filtroAbc.set('');
    this.soloFaltantesCriticos.set(false);
  }

  hayFiltrosActivos(): boolean {
    return (
      this.filtroTexto().trim().length > 0 ||
      this.filtroAbc().length > 0 ||
      this.soloFaltantesCriticos()
    );
  }
}

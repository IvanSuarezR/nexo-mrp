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
import { RouterLink } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { TableModule } from 'primeng/table';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { ToastModule } from 'primeng/toast';
import { MessageService } from 'primeng/api';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { MrpService } from '../../services/mrp.service';
import {
  MensajeExcepcionResponse,
  MrpCorridaResponse,
  MrpMatrizFilaResponse,
  OrdenPlanificadaResponse,
} from '../../models/mrp.models';
import { NuevaCorridaDialog } from '../components/nueva-corrida-dialog';
import { CompararCorridasDialog } from '../components/comparar-corridas-dialog';
import { LegiblePipe } from '@shared/pipes/legible.pipe';

interface OpcionSelect {
  label: string;
  value: string;
}

type TabConsola = 'matriz' | 'ordenes' | 'excepciones';

@Component({
  selector: 'app-ejecucion-mrp',
  standalone: true,
  imports: [LegiblePipe, CompararCorridasDialog, 
    CommonModule,
    DatePipe,
    DecimalPipe,
    FormsModule,
    RouterLink,
    TableModule,
    SelectModule,
    TooltipModule,
    ToastModule,
    NuevaCorridaDialog,
  ],
  templateUrl: './ejecucion-mrp.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EjecucionMrpPage implements OnInit {
  private readonly mrpService = inject(MrpService);
  private readonly auth = inject(AuthService);
  private readonly mensajes = inject(MessageService);

  readonly canEjecutar = computed(() => {
    return (
      this.auth.hasPermission(Permissions.MRP_EJECUTAR) ||
      this.auth.hasAnyRole(['ADMINISTRADOR', 'PLANIFICADOR'])
    );
  });

  // Estado reactivo de la lista de corridas
  readonly corridas = signal<MrpCorridaResponse[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  // Filtros de búsqueda en tabla principal
  readonly filtroTexto = signal('');
  readonly filtroTipo = signal<string>('');
  readonly filtroEstado = signal<string>('');

  // Modales
  readonly modalNuevaVisible = signal(false);

  // Consola integrada de la corrida seleccionada
  readonly corridaSeleccionada = signal<MrpCorridaResponse | null>(null);
  /** HU-24: diálogo de comparación con la oficial. */
  readonly compararVisible = signal(false);
  readonly tabConsola = signal<TabConsola>('matriz');
  readonly cargandoConsola = signal(false);

  // Datos de la corrida en la consola
  readonly matriz = signal<MrpMatrizFilaResponse[]>([]);
  readonly ordenes = signal<OrdenPlanificadaResponse[]>([]);
  readonly ordenEnCurso = signal<number | null>(null);
  readonly excepciones = signal<MensajeExcepcionResponse[]>([]);

  // Filtros internos de la consola
  readonly filtroArticuloMatriz = signal<number | null>(null);
  readonly filtroTipoOrden = signal<string>('');
  readonly filtroEstadoOrden = signal<string>('');

  // Opciones para los dropdowns
  readonly opcionesTipo: OpcionSelect[] = [
    { label: 'Todos los tipos', value: '' },
    { label: 'Oficial', value: 'OFICIAL' },
    { label: 'Simulación', value: 'SIMULACION' },
  ];

  readonly opcionesEstado: OpcionSelect[] = [
    { label: 'Todos los estados', value: '' },
    { label: 'Completada', value: 'COMPLETADA' },
    { label: 'Fallida', value: 'FALLIDA' },
    { label: 'En proceso', value: 'EN_PROCESO' },
  ];

  readonly opcionesTipoOrden: OpcionSelect[] = [
    { label: 'Todos los tipos', value: '' },
    { label: 'Compras', value: 'COMPRA' },
    { label: 'Producción', value: 'PRODUCCION' },
  ];

  readonly opcionesEstadoOrden: OpcionSelect[] = [
    { label: 'Todos los estados', value: '' },
    { label: 'Planificada', value: 'PLANIFICADA' },
    { label: 'Liberada', value: 'LIBERADA' },
    { label: 'Cancelada', value: 'CANCELADA' },
  ];

  // Señales calculadas de lista
  readonly totalCorridas = computed(() => this.corridas().length);

  readonly hayFiltrosActivos = computed(() => {
    return (
      this.filtroTexto().trim().length > 0 ||
      this.filtroTipo().length > 0 ||
      this.filtroEstado().length > 0
    );
  });

  readonly corridasFiltradas = computed(() => {
    let result = this.corridas();
    const texto = this.filtroTexto().trim().toLowerCase();
    const tipo = this.filtroTipo();
    const estado = this.filtroEstado();

    if (texto) {
      result = result.filter(
        (c) =>
          c.codigo.toLowerCase().includes(texto) ||
          (c.observaciones && c.observaciones.toLowerCase().includes(texto))
      );
    }

    if (tipo) {
      result = result.filter((c) => c.tipo === tipo);
    }

    if (estado) {
      result = result.filter((c) => c.estado === estado);
    }

    return result;
  });

  // Opciones de artículos derivadas de la matriz de la corrida actual
  readonly articulosOpcionesMatriz = computed(() => {
    const map = new Map<number, string>();
    for (const m of this.matriz()) {
      if (!map.has(m.articuloId)) {
        map.set(m.articuloId, `${m.articuloCodigo} – ${m.articuloDescripcion || ''}`);
      }
    }
    const list = [{ label: 'Todos los artículos', value: null as number | null }];
    for (const [value, label] of map.entries()) {
      list.push({ label, value });
    }
    return list;
  });

  readonly matrizFiltrada = computed(() => {
    const artId = this.filtroArticuloMatriz();
    if (artId == null) {
      return this.matriz();
    }
    return this.matriz().filter((m) => m.articuloId === artId);
  });

  readonly ordenesFiltradas = computed(() => {
    let result = this.ordenes();
    const tipo = this.filtroTipoOrden();
    const estado = this.filtroEstadoOrden();

    if (tipo) {
      result = result.filter((o) => o.tipoOrden === tipo);
    }
    if (estado) {
      result = result.filter((o) => o.estado === estado);
    }
    return result;
  });

  ngOnInit(): void {
    this.cargarCorridas();
  }

  cargarCorridas(): void {
    this.loading.set(true);
    this.error.set(null);

    this.mrpService.getCorridas().subscribe({
      next: (data) => {
        this.corridas.set(data);
        this.loading.set(false);
        // Si hay una corrida previamente seleccionada, mantenerla o seleccionar la primera
        const actual = this.corridaSeleccionada();
        if (actual) {
          const encontrada = data.find((c) => c.id === actual.id);
          if (encontrada) {
            this.corridaSeleccionada.set(encontrada);
          }
        }
      },
      error: (err) => {
        this.loading.set(false);
        const msg =
          err?.error?.message ||
          'No se pudo conectar con el servidor para consultar el historial de corridas MRP.';
        this.error.set(msg);
      },
    });
  }

  abrirModalNuevaCorrida(): void {
    this.modalNuevaVisible.set(true);
  }

  onCorridaCreada(nueva: MrpCorridaResponse): void {
    this.corridas.update((lista) => [nueva, ...lista]);
    this.seleccionarCorrida(nueva);
    this.cargarCorridas();
  }

  seleccionarCorrida(corrida: MrpCorridaResponse): void {
    this.corridaSeleccionada.set(corrida);
    this.filtroArticuloMatriz.set(null);
    this.filtroTipoOrden.set('');
    this.filtroEstadoOrden.set('');
    this.cargarDatosConsola(corrida.id);
  }

  cerrarConsola(): void {
    this.corridaSeleccionada.set(null);
  }

  private cargarDatosConsola(corridaId: number): void {
    this.cargandoConsola.set(true);

    forkJoin({
      matriz: this.mrpService.getMatriz(corridaId).pipe(catchError(() => of([]))),
      ordenes: this.mrpService.getOrdenes(corridaId).pipe(catchError(() => of([]))),
      excepciones: this.mrpService.getExcepciones(corridaId).pipe(catchError(() => of([]))),
    }).subscribe({
      next: ({ matriz, ordenes, excepciones }) => {
        this.matriz.set(matriz);
        this.ordenes.set(ordenes);
        this.excepciones.set(excepciones);
        this.cargandoConsola.set(false);
      },
      error: () => {
        this.matriz.set([]);
        this.ordenes.set([]);
        this.excepciones.set([]);
        this.cargandoConsola.set(false);
      },
    });
  }

  /** Liberar una orden es de quien ejecuta el MRP: ya se puede comprar o fabricar. */
  cambiarEstadoOrden(orden: OrdenPlanificadaResponse, estado: OrdenPlanificadaResponse['estado']): void {
    this.ordenEnCurso.set(orden.id);
    this.mrpService.cambiarEstadoOrden(orden.id, estado).subscribe({
      next: (actualizada) => {
        this.ordenEnCurso.set(null);
        this.ordenes.update((lista) => lista.map((o) => (o.id === actualizada.id ? actualizada : o)));
      },
      error: () => {
        this.ordenEnCurso.set(null);
        this.mensajes.add({ severity: 'error', summary: 'No se pudo cambiar la orden', detail: 'Inténtalo de nuevo.' });
      },
    });
  }

  limpiarFiltros(): void {
    this.filtroTexto.set('');
    this.filtroTipo.set('');
    this.filtroEstado.set('');
  }

  getTipoExcepcion(tipo: string): string {
    if (tipo === 'LEAD_TIME_VENCIDO') {
      return 'Plazo de entrega vencido';
    }
    const texto = tipo.replace(/_/g, ' ').toLowerCase();
    return texto.charAt(0).toUpperCase() + texto.slice(1);
  }

  getRecomendacionExcepcion(tipo: string): string {
    if (tipo === 'LEAD_TIME_VENCIDO') {
      return 'Fecha de necesidad requiere liberación inmediata. Negociar plazo urgente con proveedor o adelantar turno en planta.';
    }
    if (tipo === 'FANTASMA_SIN_ESTRUCTURA') {
      return 'Activar la estructura (BOM) del artículo fantasma y volver a ejecutar el MRP.';
    }
    return 'Revisar orden y reprogramar fecha sugerida.';
  }
}

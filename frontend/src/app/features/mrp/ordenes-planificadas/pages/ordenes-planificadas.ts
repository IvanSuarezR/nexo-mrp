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
import { TooltipModule } from 'primeng/tooltip';
import { MrpCorridaResponse, OrdenPlanificadaResponse } from '../../models/mrp.models';
import { MrpService } from '../../services/mrp.service';

interface OpcionSelect {
  label: string;
  value: string;
}

interface OpcionCorrida {
  label: string;
  value: number;
}

@Component({
  selector: 'app-ordenes-planificadas',
  standalone: true,
  imports: [
    CommonModule,
    DatePipe,
    DecimalPipe,
    FormsModule,
    TableModule,
    SelectModule,
    TooltipModule,
    ToastModule,
  ],
  providers: [MessageService],
  templateUrl: './ordenes-planificadas.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class OrdenesPlanificadasPage implements OnInit {
  private readonly mrpService = inject(MrpService);
  private readonly messageService = inject(MessageService);

  // Estados reactivos principales
  readonly corridas = signal<MrpCorridaResponse[]>([]);
  readonly corridaSeleccionadaId = signal<number | null>(null);
  readonly ordenes = signal<OrdenPlanificadaResponse[]>([]);

  readonly loadingCorridas = signal(false);
  readonly loadingOrdenes = signal(false);
  readonly error = signal<string | null>(null);

  // Filtros de búsqueda secundaria
  readonly filtroTexto = signal('');
  readonly filtroTipo = signal<string>('');
  readonly filtroEstado = signal<string>('');

  // Opciones de filtros
  readonly opcionesTipo: OpcionSelect[] = [
    { label: 'Todos los tipos', value: '' },
    { label: 'Producción (Fabricados)', value: 'PRODUCCION' },
    { label: 'Compra (Abastecimiento)', value: 'COMPRA' },
  ];

  readonly opcionesEstado: OpcionSelect[] = [
    { label: 'Todos los estados', value: '' },
    { label: 'Planificada', value: 'PLANIFICADA' },
    { label: 'Liberada', value: 'LIBERADA' },
    { label: 'Cancelada', value: 'CANCELADA' },
  ];

  // Señales calculadas
  readonly corridaSeleccionada = computed<MrpCorridaResponse | null>(() => {
    const id = this.corridaSeleccionadaId();
    if (!id) return null;
    return this.corridas().find((c) => c.id === id) ?? null;
  });

  readonly opcionesCorridas = computed<OpcionCorrida[]>(() => {
    return this.corridas().map((c) => {
      const fecha = c.fechaEjecucion
        ? new Date(c.fechaEjecucion).toLocaleDateString('es-ES', {
            day: '2-digit',
            month: '2-digit',
            year: 'numeric',
            hour: '2-digit',
            minute: '2-digit',
          })
        : '';
      return {
        label: `${c.codigo} · ${c.tipo} (${fecha}) - ${c.totalOrdenesGeneradas} órdenes`,
        value: c.id,
      };
    });
  });

  readonly hayFiltrosActivos = computed(() => {
    return (
      this.filtroTexto().trim().length > 0 ||
      this.filtroTipo().length > 0 ||
      this.filtroEstado().length > 0
    );
  });

  readonly ordenesFiltradas = computed(() => {
    let result = this.ordenes();
    const texto = this.filtroTexto().trim().toLowerCase();
    const tipo = this.filtroTipo();
    const estado = this.filtroEstado();

    if (texto) {
      result = result.filter(
        (o) =>
          o.articuloCodigo.toLowerCase().includes(texto) ||
          (o.articuloDescripcion && o.articuloDescripcion.toLowerCase().includes(texto)),
      );
    }

    if (tipo) {
      result = result.filter((o) => o.tipoOrden === tipo);
    }

    if (estado) {
      result = result.filter((o) => o.estado === estado);
    }

    return result;
  });

  // Métricas KPI calculadas
  readonly totalOrdenes = computed(() => this.ordenes().length);

  readonly conteoProduccion = computed(
    () => this.ordenes().filter((o) => o.tipoOrden === 'PRODUCCION').length,
  );

  readonly conteoCompra = computed(
    () => this.ordenes().filter((o) => o.tipoOrden === 'COMPRA').length,
  );

  readonly totalCantidadProyectada = computed(() =>
    this.ordenes().reduce((acc, o) => acc + (Number(o.cantidad) || 0), 0),
  );

  ngOnInit(): void {
    this.cargarCorridas();
  }

  cargarCorridas(idPreseleccionado?: number): void {
    this.loadingCorridas.set(true);
    this.error.set(null);

    this.mrpService.getCorridas().subscribe({
      next: (data) => {
        // Ordenar corridas de más reciente a más antigua
        const ordenadas = [...data].sort((a, b) => {
          const tA = a.fechaEjecucion ? new Date(a.fechaEjecucion).getTime() : 0;
          const tB = b.fechaEjecucion ? new Date(b.fechaEjecucion).getTime() : 0;
          return tB - tA;
        });

        this.corridas.set(ordenadas);
        this.loadingCorridas.set(false);

        if (ordenadas.length > 0) {
          const idACargar =
            idPreseleccionado && ordenadas.some((c) => c.id === idPreseleccionado)
              ? idPreseleccionado
              : ordenadas[0].id;

          this.corridaSeleccionadaId.set(idACargar);
          this.cargarOrdenes(idACargar);
        } else {
          this.corridaSeleccionadaId.set(null);
          this.ordenes.set([]);
        }
      },
      error: (err) => {
        this.loadingCorridas.set(false);
        const msg = err.error?.message || 'Error al cargar el historial de corridas MRP';
        this.error.set(msg);
        this.messageService.add({
          severity: 'error',
          summary: 'Error de carga',
          detail: msg,
        });
      },
    });
  }

  onCorridaChange(id: number | null): void {
    this.corridaSeleccionadaId.set(id);
    if (id) {
      this.cargarOrdenes(id);
    } else {
      this.ordenes.set([]);
    }
  }

  cargarOrdenes(corridaId: number): void {
    this.loadingOrdenes.set(true);
    this.error.set(null);

    this.mrpService.getOrdenes(corridaId).subscribe({
      next: (data) => {
        this.ordenes.set(data);
        this.loadingOrdenes.set(false);
      },
      error: (err) => {
        this.loadingOrdenes.set(false);
        const msg =
          err.error?.message || 'Error al obtener las órdenes planificadas de la corrida';
        this.error.set(msg);
        this.messageService.add({
          severity: 'error',
          summary: 'Error',
          detail: msg,
        });
      },
    });
  }

  limpiarFiltros(): void {
    this.filtroTexto.set('');
    this.filtroTipo.set('');
    this.filtroEstado.set('');
  }
}

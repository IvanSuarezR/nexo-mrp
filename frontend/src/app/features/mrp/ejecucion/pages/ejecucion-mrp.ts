import { CommonModule, DatePipe } from '@angular/common';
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
import { TableModule } from 'primeng/table';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { ToastModule } from 'primeng/toast';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { MrpService } from '../../services/mrp.service';
import { MrpCorridaResponse } from '../../models/mrp.models';
import { NuevaCorridaDialog } from '../components/nueva-corrida-dialog';
import { CorridaDetalleDialog } from '../components/corrida-detalle-dialog';

interface OpcionSelect {
  label: string;
  value: string;
}

@Component({
  selector: 'app-ejecucion-mrp',
  standalone: true,
  imports: [
    CommonModule,
    DatePipe,
    FormsModule,
    RouterLink,
    TableModule,
    SelectModule,
    TooltipModule,
    ToastModule,
    NuevaCorridaDialog,
    CorridaDetalleDialog,
  ],
  templateUrl: './ejecucion-mrp.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EjecucionMrpPage implements OnInit {
  private readonly mrpService = inject(MrpService);
  private readonly auth = inject(AuthService);

  readonly canEjecutar = computed(() => {
    return (
      this.auth.hasPermission(Permissions.MRP_EJECUTAR) ||
      this.auth.hasAnyRole(['ADMINISTRADOR', 'PLANIFICADOR'])
    );
  });

  // Estado reactivo principal
  readonly corridas = signal<MrpCorridaResponse[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  // Filtros de búsqueda
  readonly filtroTexto = signal('');
  readonly filtroTipo = signal<string>('');
  readonly filtroEstado = signal<string>('');

  // Modales
  readonly modalNuevaVisible = signal(false);
  readonly modalDetalleVisible = signal(false);
  readonly corridaSeleccionada = signal<MrpCorridaResponse | null>(null);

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

  // Señales calculadas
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
    // Inserta la nueva corrida al inicio de la lista
    this.corridas.update((lista) => [nueva, ...lista]);
    // Recarga en segundo plano para asegurar sincronización completa de conteos
    this.cargarCorridas();
  }

  verDetalleCorrida(corrida: MrpCorridaResponse): void {
    this.corridaSeleccionada.set(corrida);
    this.modalDetalleVisible.set(true);
  }

  limpiarFiltros(): void {
    this.filtroTexto.set('');
    this.filtroTipo.set('');
    this.filtroEstado.set('');
  }
}

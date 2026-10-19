import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ConfirmationService, MessageService } from 'primeng/api';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { ArticuloResponse } from '@shared/models/articulo.models';
import { MpsConsolidarDialog } from '../components/mps-consolidar-dialog';
import { MpsFormDialog } from '../components/mps-form-dialog';
import { MpsTabla } from '../components/mps-tabla';
import { ConsolidarRequest, MpsResponse } from '../models/mps.models';
import { MpsService } from '../services/mps.service';
import { MpsStore } from '../services/mps.store';

const ANIO_MINIMO = 2026;

@Component({
  selector: 'app-mps-page',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    SelectModule,
    TooltipModule,
    MpsTabla,
    MpsFormDialog,
    MpsConsolidarDialog,
  ],
  templateUrl: './mps.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MpsPage implements OnInit {
  readonly store = inject(MpsStore);
  private readonly mpsService = inject(MpsService);
  private readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);

  readonly canCrear = computed(() => this.auth.hasPermission(Permissions.MPS_CREAR));
  readonly canEditar = computed(() => this.auth.hasPermission(Permissions.MPS_EDITAR));
  readonly canEliminar = computed(() => this.auth.hasPermission(Permissions.MPS_ELIMINAR));

  readonly articulos = signal<ArticuloResponse[]>([]);

  readonly showFormModal = signal<boolean>(false);
  readonly filaSeleccionada = signal<MpsResponse | null>(null);

  readonly showConsolidar = signal<boolean>(false);
  readonly consolidando = signal<boolean>(false);

  private readonly anioActual = new Date().getFullYear();

  readonly anioOpciones: { value: number | null; label: string }[] = [
    { value: null, label: 'Todos los años' },
    ...Array.from({ length: Math.max(1, this.anioActual + 4 - ANIO_MINIMO + 1) }, (_, i) => {
      const anio = ANIO_MINIMO + i;
      return { value: anio, label: String(anio) };
    }),
  ];

  readonly semanaOpciones: { value: number | null; label: string }[] = [
    { value: null, label: 'Todas' },
    ...Array.from({ length: 53 }, (_, i) => ({ value: i + 1, label: `S${i + 1}` })),
  ];

  readonly articuloOpciones = computed(() => [
    { value: null, label: 'Todos los productos' },
    ...this.articulos().map((a) => ({ value: a.id, label: `${a.codigo} – ${a.descripcion}` })),
  ]);

  ngOnInit(): void {
    this.cargarArticulos();
    this.store.cargar();
  }

  private cargarArticulos(): void {
    this.mpsService.getArticulos({ tipo: 'PRODUCTO_TERMINADO' }).subscribe({
      next: (data) => this.articulos.set(data ?? []),
      error: () => this.articulos.set([]),
    });
  }

  recargar(): void {
    this.store.cargar();
  }

  onArticuloChange(value: number | null): void {
    this.store.setArticulo(value);
  }

  onAnioChange(value: number | null): void {
    this.store.setAnio(value);
  }

  onSemanaDesdeChange(value: number | null): void {
    this.store.setSemanaDesde(value);
  }

  onSemanaHastaChange(value: number | null): void {
    this.store.setSemanaHasta(value);
  }

  limpiarFiltros(): void {
    this.store.limpiarFiltros();
  }

  abrirNuevo(): void {
    this.filaSeleccionada.set(null);
    this.showFormModal.set(true);
  }

  abrirEditar(fila: MpsResponse): void {
    this.filaSeleccionada.set(fila);
    this.showFormModal.set(true);
  }

  onGuardado(fila: MpsResponse): void {
    if (this.filaSeleccionada()) {
      this.store.actualizarLocal(fila);
    } else {
      this.store.agregarLocal(fila);
    }
  }

  abrirConsolidar(): void {
    this.showConsolidar.set(true);
  }

  onConsolidar(request: ConsolidarRequest): void {
    this.consolidando.set(true);

    this.mpsService.consolidar(request).subscribe({
      next: (res) => {
        this.consolidando.set(false);
        this.showConsolidar.set(false);
        this.store.reemplazar(res.mps ?? []);
        this.messageService.add({
          severity: 'success',
          summary: 'Consolidación completada',
          detail: `${res.filas} período(s) actualizados desde los pedidos firmes`,
        });
      },
      error: (err) => {
        this.consolidando.set(false);
        const msg =
          err.error?.message ?? err.error?.detail ?? 'No se pudieron consolidar los pedidos firmes.';
        this.messageService.add({ severity: 'error', summary: 'Error', detail: msg });
      },
    });
  }

  eliminar(fila: MpsResponse): void {
    this.confirmationService.confirm({
      header: 'Eliminar período',
      message: `¿Eliminar el período S${fila.semanaPeriodo}/${fila.anio} de ${fila.codigoArticulo}?`,
      icon: 'pi pi-exclamation-triangle',
      acceptButtonProps: { label: 'Eliminar', severity: 'danger' },
      rejectButtonProps: { label: 'Cancelar', severity: 'secondary', outlined: true },
      accept: () => {
        this.mpsService.eliminarMps(fila.id).subscribe({
          next: () => {
            this.store.eliminarLocal(fila.id);
            this.messageService.add({
              severity: 'success',
              summary: 'Período eliminado',
              detail: `S${fila.semanaPeriodo}/${fila.anio} · ${fila.codigoArticulo}`,
            });
          },
          error: (err) => {
            const msg =
              err.error?.message ?? err.error?.detail ?? 'No se pudo eliminar el período.';
            this.messageService.add({ severity: 'error', summary: 'Error', detail: msg });
          },
        });
      },
    });
  }
}

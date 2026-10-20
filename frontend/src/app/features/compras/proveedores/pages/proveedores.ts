import { CommonModule } from '@angular/common';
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
import { ConfirmationService, MessageService } from 'primeng/api';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { SEARCH_DEBOUNCE_MS } from '@shared/constants/ui.constants';
import { ProveedorArticulosDialog } from '../components/proveedor-articulos-dialog';
import { ProveedorDetalleDialog } from '../components/proveedor-detalle-dialog';
import { ProveedorFormDialog } from '../components/proveedor-form-dialog';
import { ProveedoresTabla } from '../components/proveedores-tabla';
import {
  CampoOrdenacionProveedor,
  EstadoProveedorFiltro,
  ProveedorResponse,
} from '../models/proveedor.models';
import { ProveedoresService } from '../services/proveedores.service';
import { ProveedoresStore } from '../services/proveedores.store';

@Component({
  selector: 'app-proveedores-page',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    SelectModule,
    TooltipModule,
    ProveedoresTabla,
    ProveedorFormDialog,
    ProveedorArticulosDialog,
    ProveedorDetalleDialog,
  ],
  templateUrl: './proveedores.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProveedoresPage implements OnInit, OnDestroy {
  readonly store = inject(ProveedoresStore);
  private readonly proveedoresService = inject(ProveedoresService);
  private readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);

  private searchDebounceTimer: ReturnType<typeof setTimeout> | null = null;

  readonly canCrear = computed(() => this.auth.hasPermission(Permissions.PROVEEDORES_CREAR));
  readonly canEditar = computed(() => this.auth.hasPermission(Permissions.PROVEEDORES_EDITAR));
  readonly canDesactivar = computed(() =>
    this.auth.hasPermission(Permissions.PROVEEDORES_DESACTIVAR),
  );

  readonly searchTerm = signal<string>('');

  readonly showFormModal = signal<boolean>(false);
  readonly formProveedorSeleccionado = signal<ProveedorResponse | null>(null);

  readonly showArticulosModal = signal<boolean>(false);
  readonly articulosProveedor = signal<ProveedorResponse | null>(null);

  readonly showDetalleModal = signal<boolean>(false);
  readonly detalleProveedor = signal<ProveedorResponse | null>(null);

  readonly estadoOpciones = [
    { value: 'TODOS', label: 'Todos los estados' },
    { value: 'ACTIVOS', label: 'Activo' },
    { value: 'INACTIVOS', label: 'Inactivo' },
  ];

  ngOnInit(): void {
    this.store.cargar();
  }

  ngOnDestroy(): void {
    if (this.searchDebounceTimer) {
      clearTimeout(this.searchDebounceTimer);
    }
  }

  recargar(): void {
    this.store.cargar();
  }

  onSearchInput(value: string): void {
    this.searchTerm.set(value);
    if (this.searchDebounceTimer) {
      clearTimeout(this.searchDebounceTimer);
    }
    this.searchDebounceTimer = setTimeout(() => {
      this.store.setSearch(value);
    }, SEARCH_DEBOUNCE_MS);
  }

  onEstadoChange(e: EstadoProveedorFiltro): void {
    this.store.setEstado(e);
  }

  limpiarFiltros(): void {
    this.searchTerm.set('');
    this.store.limpiarFiltros();
  }

  onSortChange(field: CampoOrdenacionProveedor): void {
    this.store.toggleSort(field);
  }

  onPageChange(event: { page: number; pageSize: number }): void {
    if (this.store.pageSize() !== event.pageSize) {
      this.store.setPageSize(event.pageSize);
    }
    this.store.setPage(event.page);
  }

  abrirNuevo(): void {
    this.formProveedorSeleccionado.set(null);
    this.showFormModal.set(true);
  }

  abrirEditar(proveedor: ProveedorResponse): void {
    this.formProveedorSeleccionado.set(proveedor);
    this.showFormModal.set(true);
  }

  onGuardado(proveedor: ProveedorResponse): void {
    if (this.formProveedorSeleccionado()) {
      this.store.actualizarProveedorLocal(proveedor);
    } else {
      this.store.agregarProveedorLocal(proveedor);
    }
    if (this.detalleProveedor()?.id === proveedor.id) {
      this.detalleProveedor.set(proveedor);
    }
  }

  abrirArticulos(proveedor: ProveedorResponse): void {
    this.articulosProveedor.set(proveedor);
    this.showArticulosModal.set(true);
  }

  abrirDetalle(proveedor: ProveedorResponse): void {
    this.detalleProveedor.set(proveedor);
    this.showDetalleModal.set(true);
  }

  desactivar(proveedor: ProveedorResponse): void {
    this.confirmationService.confirm({
      header: 'Desactivar proveedor',
      message: `¿Desactivar al proveedor ${proveedor.razonSocial}? Dejará de estar disponible para nuevas compras.`,
      icon: 'pi pi-exclamation-triangle',
      acceptButtonProps: { label: 'Desactivar', severity: 'danger' },
      rejectButtonProps: { label: 'Cancelar', severity: 'secondary', outlined: true },
      accept: () => {
        this.proveedoresService.desactivarProveedor(proveedor.id).subscribe({
          next: () => {
            this.messageService.add({
              severity: 'success',
              summary: 'Proveedor desactivado',
              detail: proveedor.razonSocial,
            });
            this.store.cambiarEstadoLocal(proveedor.id, false);
            this.sincronizarDetalle(proveedor.id, false);
          },
          error: (err) => {
            const msg =
              err.error?.message ?? err.error?.detail ?? 'No se pudo desactivar el proveedor.';
            this.messageService.add({ severity: 'error', summary: 'Error', detail: msg });
          },
        });
      },
    });
  }

  reactivar(proveedor: ProveedorResponse): void {
    this.confirmationService.confirm({
      header: 'Reactivar proveedor',
      message: `¿Reactivar al proveedor ${proveedor.razonSocial}?`,
      icon: 'pi pi-check-circle',
      acceptButtonProps: { label: 'Reactivar', severity: 'primary' },
      rejectButtonProps: { label: 'Cancelar', severity: 'secondary', outlined: true },
      accept: () => {
        this.proveedoresService.activarProveedor(proveedor.id).subscribe({
          next: () => {
            this.messageService.add({
              severity: 'success',
              summary: 'Proveedor reactivado',
              detail: proveedor.razonSocial,
            });
            this.store.cambiarEstadoLocal(proveedor.id, true);
            this.sincronizarDetalle(proveedor.id, true);
          },
          error: (err) => {
            const msg =
              err.error?.message ?? err.error?.detail ?? 'No se pudo reactivar el proveedor.';
            this.messageService.add({ severity: 'error', summary: 'Error', detail: msg });
          },
        });
      },
    });
  }

  private sincronizarDetalle(id: number, activo: boolean): void {
    if (this.detalleProveedor()?.id === id) {
      this.detalleProveedor.update((curr) => (curr ? { ...curr, activo } : null));
    }
  }
}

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
import { Router } from '@angular/router';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { SEARCH_DEBOUNCE_MS } from '@shared/constants/ui.constants';
import { PedidoDetalleDialog } from '../components/pedido-detalle-dialog';
import { PedidoFormDialog } from '../components/pedido-form-dialog';
import { PedidosTabla } from '../components/pedidos-tabla';
import { EstadoPedido, ESTADO_PEDIDO_LABELS, PedidoResponse } from '../models/pedido.models';
import { PedidosService } from '../services/pedidos.service';
import { CampoOrdenacionPedido, PedidosStore } from '../services/pedidos.store';

@Component({
  selector: 'app-pedidos-clientes-page',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    SelectModule,
    TooltipModule,
    PedidosTabla,
    PedidoFormDialog,
    PedidoDetalleDialog,
  ],
  templateUrl: './pedidos-clientes.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PedidosClientesPage implements OnInit, OnDestroy {
  readonly store = inject(PedidosStore);
  private readonly pedidosService = inject(PedidosService);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);

  private searchDebounceTimer: ReturnType<typeof setTimeout> | null = null;

  readonly canCrear = computed(() => this.auth.hasPermission(Permissions.PEDIDOS_CREAR));
  readonly canEditar = computed(() => this.auth.hasPermission(Permissions.PEDIDOS_EDITAR));
  readonly canCancelar = computed(() => this.auth.hasPermission(Permissions.PEDIDOS_CANCELAR));

  readonly searchTerm = signal<string>('');

  readonly showFormModal = signal<boolean>(false);
  readonly formPedidoSeleccionado = signal<PedidoResponse | null>(null);

  readonly showDetalleModal = signal<boolean>(false);
  readonly detallePedido = signal<PedidoResponse | null>(null);

  readonly estadoOpciones: { value: EstadoPedido | null; label: string }[] = [
    { value: null, label: 'Todos los estados' },
    ...(Object.keys(ESTADO_PEDIDO_LABELS) as EstadoPedido[]).map((value) => ({
      value,
      label: ESTADO_PEDIDO_LABELS[value].label,
    })),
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
      this.store.setCliente(value);
    }, SEARCH_DEBOUNCE_MS);
  }

  onEstadoChange(value: EstadoPedido | null): void {
    this.store.setEstado(value);
  }

  onDesdeChange(value: string): void {
    this.store.setDesde(value);
  }

  onHastaChange(value: string): void {
    this.store.setHasta(value);
  }

  limpiarFiltros(): void {
    this.searchTerm.set('');
    this.store.limpiarFiltros();
  }

  onSortChange(field: CampoOrdenacionPedido): void {
    this.store.toggleSort(field);
  }

  onPageChange(event: { page: number; pageSize: number }): void {
    if (this.store.pageSize() !== event.pageSize) {
      this.store.setPageSize(event.pageSize);
    }
    this.store.setPage(event.page);
  }

  abrirNuevo(): void {
    this.router.navigate(['/produccion/pedidos-clientes/nuevo']);
  }

  abrirEditar(pedido: PedidoResponse): void {
    this.formPedidoSeleccionado.set(pedido);
    this.showFormModal.set(true);
  }

  onGuardado(pedido: PedidoResponse): void {
    if (this.formPedidoSeleccionado()) {
      this.store.actualizarPedidoLocal(pedido);
    } else {
      this.store.agregarPedidoLocal(pedido);
    }
    if (this.detallePedido()?.id === pedido.id) {
      this.detallePedido.set(pedido);
    }
  }

  abrirDetalle(pedido: PedidoResponse): void {
    this.detallePedido.set(pedido);
    this.showDetalleModal.set(true);
  }

  cancelar(pedido: PedidoResponse): void {
    this.confirmationService.confirm({
      header: 'Cancelar pedido',
      message: `¿Cancelar el pedido ${pedido.codigoPedido} de ${pedido.cliente}? El pedido quedará marcado como cancelado.`,
      icon: 'pi pi-exclamation-triangle',
      acceptButtonProps: { label: 'Cancelar pedido', severity: 'danger' },
      rejectButtonProps: { label: 'Volver', severity: 'secondary', outlined: true },
      accept: () => {
        this.pedidosService.cancelarPedido(pedido.id).subscribe({
          next: () => {
            this.messageService.add({
              severity: 'success',
              summary: 'Pedido cancelado',
              detail: pedido.codigoPedido,
            });
            this.store.cancelarLocal(pedido.id);
            this.sincronizarDetalle(pedido.id);
          },
          error: (err) => {
            const msg =
              err.error?.message ?? err.error?.detail ?? 'No se pudo cancelar el pedido.';
            this.messageService.add({ severity: 'error', summary: 'Error', detail: msg });
          },
        });
      },
    });
  }

  private sincronizarDetalle(id: number): void {
    if (this.detallePedido()?.id === id) {
      this.detallePedido.update((curr) =>
        curr ? { ...curr, estado: 'CANCELADO' as EstadoPedido } : null,
      );
    }
  }
}

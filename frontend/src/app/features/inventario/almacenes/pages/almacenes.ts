import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { Title } from '@angular/platform-browser';
import { RouterModule } from '@angular/router';
import { MessageService } from 'primeng/api';
import { SelectModule } from 'primeng/select';
import { ToastModule } from 'primeng/toast';
import { TooltipModule } from 'primeng/tooltip';
import { Subject } from 'rxjs';
import { debounceTime, distinctUntilChanged } from 'rxjs/operators';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { SEARCH_DEBOUNCE_MS } from '@shared/constants/ui.constants';
import { Almacen } from '@shared/models/almacen.model';
import {
  AlmacenFormDialog,
  AlmacenesTabla,
  DesactivarAlmacenDialog,
  ModoConfirmacionAlmacen,
  UbicacionesDialog,
} from '../components';
import {
  AlmacenesStore,
  CampoOrdenacionAlmacenes,
  EstadoFiltroAlmacenes,
} from '../services/almacenes.store';

@Component({
  selector: 'app-almacenes-page',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterModule,
    SelectModule,
    ToastModule,
    TooltipModule,
    AlmacenesTabla,
    AlmacenFormDialog,
    UbicacionesDialog,
    DesactivarAlmacenDialog,
  ],
  providers: [AlmacenesStore, MessageService],
  templateUrl: './almacenes.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AlmacenesPage implements OnInit {
  readonly store = inject(AlmacenesStore);
  private readonly auth = inject(AuthService);
  private readonly titleService = inject(Title);
  private readonly messageService = inject(MessageService);
  private readonly destroyRef = inject(DestroyRef);

  // Permisos granulares
  readonly canConsultar = signal<boolean>(false);
  readonly canCrear = signal<boolean>(false);
  readonly canEditar = signal<boolean>(false);
  readonly canDesactivar = signal<boolean>(false);
  readonly canConsultarInventario = signal<boolean>(false);

  // Opciones del selector de estado
  readonly opcionesEstado: { label: string; value: EstadoFiltroAlmacenes }[] = [
    { label: 'Todos los estados', value: 'TODOS' },
    { label: 'Activo', value: 'ACTIVO' },
    { label: 'Inactivo', value: 'INACTIVO' },
  ];

  // Buscador con debounce de 300 ms
  readonly searchInput = signal<string>('');
  private readonly searchSubject$ = new Subject<string>();

  // Modales
  readonly showFormModal = signal<boolean>(false);
  readonly showUbicacionesModal = signal<boolean>(false);
  readonly showDesactivarModal = signal<boolean>(false);

  readonly almacenSeleccionado = signal<Almacen | null>(null);
  readonly modoDesactivar = signal<ModoConfirmacionAlmacen>('DESACTIVAR');

  ngOnInit(): void {
    this.titleService.setTitle('Almacenes | NexoMRP');
    this.evaluarPermisos();
    this.configurarDebounceBusqueda();
    this.store.cargar();
  }

  private evaluarPermisos(): void {
    this.canConsultar.set(this.auth.hasPermission(Permissions.ALMACENES_CONSULTAR));
    this.canCrear.set(this.auth.hasPermission(Permissions.ALMACENES_CREAR));
    this.canEditar.set(this.auth.hasPermission(Permissions.ALMACENES_EDITAR));
    this.canDesactivar.set(this.auth.hasPermission(Permissions.ALMACENES_DESACTIVAR));
    this.canConsultarInventario.set(this.auth.hasPermission(Permissions.INVENTARIO_CONSULTAR));
  }

  private configurarDebounceBusqueda(): void {
    this.searchSubject$
      .pipe(
        debounceTime(SEARCH_DEBOUNCE_MS),
        distinctUntilChanged(),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe((term) => {
        this.store.setSearch(term);
      });
  }

  onSearchInput(value: string): void {
    this.searchInput.set(value);
    this.searchSubject$.next(value);
  }

  onEstadoChange(value: EstadoFiltroAlmacenes): void {
    this.store.setEstado(value);
  }

  limpiarFiltros(): void {
    this.searchInput.set('');
    this.store.limpiarFiltros();
  }

  recargar(): void {
    this.store.cargar();
  }

  onSortChange(field: CampoOrdenacionAlmacenes): void {
    this.store.setSort(field);
  }

  onPageChange(event: { page: number; pageSize: number }): void {
    this.store.setPage(event.page);
    this.store.setPageSize(event.pageSize);
  }

  // --- MODAL FORMULARIO (Crear / Editar) ---
  abrirNuevoAlmacen(): void {
    if (!this.canCrear()) return;
    this.almacenSeleccionado.set(null);
    this.showFormModal.set(true);
  }

  abrirEditarAlmacen(almacen: Almacen): void {
    if (!this.canEditar()) return;
    this.almacenSeleccionado.set(almacen);
    this.showFormModal.set(true);
  }

  onAlmacenGuardado(event: { almacen: Almacen; esNuevo: boolean }): void {
    if (event.esNuevo) {
      this.store.agregarLocal(event.almacen);
      this.messageService.add({
        severity: 'success',
        summary: 'Almacén creado',
        detail: `Almacén "${event.almacen.nombre}" creado exitosamente`,
        life: 4000,
      });

      // Abrir inmediatamente el modal de ubicaciones para invitar a agregar posiciones
      this.abrirUbicaciones(event.almacen);
    } else {
      this.store.actualizarLocal(event.almacen);
      this.messageService.add({
        severity: 'success',
        summary: 'Almacén actualizado',
        detail: `Almacén "${event.almacen.nombre}" actualizado`,
        life: 3000,
      });
    }
  }

  // --- MODAL UBICACIONES ---
  abrirUbicaciones(almacen: Almacen): void {
    if (!this.canConsultar()) return;
    this.almacenSeleccionado.set(almacen);
    this.showUbicacionesModal.set(true);
  }

  onToastMessage(msg: { severity: string; summary: string; detail: string }): void {
    this.messageService.add({
      severity: msg.severity,
      summary: msg.summary,
      detail: msg.detail,
      life: 3000,
    });
  }

  // --- MODAL DESACTIVAR / REACTIVAR ---
  abrirDesactivar(almacen: Almacen): void {
    if (!this.canDesactivar()) return;
    this.almacenSeleccionado.set(almacen);
    this.modoDesactivar.set('DESACTIVAR');
    this.showDesactivarModal.set(true);
  }

  abrirReactivar(almacen: Almacen): void {
    if (!this.canDesactivar()) return;
    this.almacenSeleccionado.set(almacen);
    this.modoDesactivar.set('REACTIVAR');
    this.showDesactivarModal.set(true);
  }

  onAccionDesactivarReactivarCompletada(event: { id: number; modo: ModoConfirmacionAlmacen }): void {
    if (event.modo === 'DESACTIVAR') {
      this.store.desactivarLocal(event.id);
      this.messageService.add({
        severity: 'success',
        summary: 'Almacén desactivado',
        detail: 'El almacén ha sido desactivado correctamente',
        life: 3000,
      });
    } else {
      this.store.reactivarLocal(event.id);
      this.messageService.add({
        severity: 'success',
        summary: 'Almacén reactivado',
        detail: 'El almacén ha sido reactivado correctamente',
        life: 3000,
      });
    }
  }
}

// Alias retrocompatible
export { AlmacenesPage as Almacenes };

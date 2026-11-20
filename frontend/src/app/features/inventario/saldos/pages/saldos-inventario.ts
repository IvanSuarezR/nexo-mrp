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
import { ActivatedRoute, RouterModule } from '@angular/router';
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
import { ArticuloResponse } from '@shared/models/articulo.models';
import { KardexDialog } from '../components/kardex-dialog';
import { LotesPanel } from '../components/lotes-panel';
import { MovimientoFormDialog } from '../components/movimiento-form-dialog';
import { SaldosInventarioTabla } from '../components/saldos-inventario-tabla';
import { CampoOrdenacionSaldos, SaldoInventario } from '@shared/models/saldos-inventario.model';
import { SaldosInventarioService } from '../services/saldos-inventario.service';
import { SaldosInventarioStore } from '../services/saldos-inventario.store';

@Component({
  selector: 'app-saldos-inventario-page',
  standalone: true,
  imports: [
    LotesPanel,
    CommonModule,
    FormsModule,
    RouterModule,
    SelectModule,
    ToastModule,
    TooltipModule,
    SaldosInventarioTabla,
    MovimientoFormDialog,
    KardexDialog,
  ],
  providers: [SaldosInventarioStore, MessageService],
  templateUrl: './saldos-inventario.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SaldosInventarioPage implements OnInit {
  readonly store = inject(SaldosInventarioStore);
  private readonly saldosService = inject(SaldosInventarioService);
  private readonly auth = inject(AuthService);
  private readonly titleService = inject(Title);
  private readonly messageService = inject(MessageService);
  private readonly destroyRef = inject(DestroyRef);

  // Permisos granulares
  readonly canConsultar = signal<boolean>(false);
  readonly canCrear = signal<boolean>(false);
  readonly canConsultarAlmacenes = signal<boolean>(false);
  readonly canConsultarArticulos = signal<boolean>(false);

  // Catálogos para selectores
  readonly almacenes = signal<Almacen[]>([]);
  readonly articulos = signal<ArticuloResponse[]>([]);

  // Modales
  readonly showMovimientoModal = signal<boolean>(false);
  readonly showKardexModal = signal<boolean>(false);
  readonly saldoSeleccionado = signal<SaldoInventario | null>(null);

  // Buscador con debounce de 300 ms
  readonly searchInput = signal<string>('');
  private readonly searchSubject$ = new Subject<string>();

  // Nota de diseño: La entidad Stock del backend no tiene campo idUbicacion.
  // Por especificación del requerimiento, esta columna permanece oculta hasta confirmación.
  readonly mostrarColumnaUbicacion = signal<boolean>(false);

  /** HU-14: saldos por almacén o existencias por lote y vencimiento (el aviso de vencimiento abre los lotes). */
  readonly pestana = signal<'saldos' | 'lotes'>(
    inject(ActivatedRoute).snapshot.queryParamMap.get('pestana') === 'lotes' ? 'lotes' : 'saldos',
  );

  ngOnInit(): void {
    this.titleService.setTitle('Saldos de inventario | NexoMRP');
    this.evaluarPermisos();
    this.configurarDebounceBusqueda();
    this.cargarCatalogos();
    this.store.cargar();
  }

  private evaluarPermisos(): void {
    this.canConsultar.set(this.auth.hasPermission(Permissions.INVENTARIO_CONSULTAR));
    this.canCrear.set(this.auth.hasPermission(Permissions.INVENTARIO_CREAR));
    this.canConsultarAlmacenes.set(this.auth.hasPermission(Permissions.ALMACENES_CONSULTAR));
    this.canConsultarArticulos.set(this.auth.hasPermission(Permissions.ARTICULOS_CONSULTAR));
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

  private cargarCatalogos(): void {
    if (this.canConsultarAlmacenes()) {
      this.saldosService.getAlmacenes().subscribe({
        next: (alms) => this.almacenes.set(alms.filter((a) => a.activo)),
        error: (err) => console.warn('Error cargando almacenes:', err),
      });
    }

    if (this.canConsultarArticulos()) {
      this.saldosService.getArticulos().subscribe({
        next: (arts) => this.articulos.set(arts.filter((a) => a.activo)),
        error: (err) => console.warn('Error cargando artículos:', err),
      });
    }
  }

  onSearchChange(value: string): void {
    this.searchInput.set(value);
    this.searchSubject$.next(value);
  }

  onAlmacenFiltroChange(almacenId: number | null): void {
    this.store.setAlmacenId(almacenId);
  }

  limpiarFiltros(): void {
    this.searchInput.set('');
    this.store.limpiarFiltros();
  }

  recargar(): void {
    this.store.cargar();
    this.cargarCatalogos();
  }

  onSortChange(field: CampoOrdenacionSaldos): void {
    this.store.setSort(field);
  }

  onPageChange(event: { page: number; pageSize: number }): void {
    this.store.setPage(event.page);
    this.store.setPageSize(event.pageSize);
  }

  // --- MODALES ---
  abrirNuevoMovimiento(): void {
    if (!this.canCrear()) return;
    this.saldoSeleccionado.set(null);
    this.showMovimientoModal.set(true);
  }

  abrirMovimientoParaFila(saldo: SaldoInventario): void {
    if (!this.canCrear()) return;
    this.saldoSeleccionado.set(saldo);
    this.showMovimientoModal.set(true);
  }

  abrirKardex(saldo: SaldoInventario): void {
    if (!this.canConsultar()) return;
    this.saldoSeleccionado.set(saldo);
    this.showKardexModal.set(true);
  }

  onMovimientoGuardado(event: { movimientoId: number; articuloId: number; almacenId: number }): void {
    this.messageService.add({
      severity: 'success',
      summary: 'Éxito',
      detail: 'Movimiento registrado correctamente',
      life: 3000,
    });

    // Recargar saldos y resaltar fila afectada
    this.store.cargar();
    this.store.highlight(event.articuloId, 2000);
  }
}

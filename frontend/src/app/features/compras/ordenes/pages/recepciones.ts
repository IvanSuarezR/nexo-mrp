import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { Almacen } from '@shared/models/almacen.model';
import {
  ArticuloProveedorResponse,
  ProveedorResponse,
} from '../../proveedores/models/proveedor.models';
import { ProveedoresService } from '../../proveedores/services/proveedores.service';
import {
  CrearRecepcionRequest,
  OrdenCompra,
  OrdenCompraResumen,
  PageResponse,
  RecepcionCompra,
} from '../models/orden-compra.models';
import { OrdenesCompraService } from '../services/ordenes-compra.service';

interface LineaBorrador {
  idArticulo: number | null;
  cantidad: number;
}

@Component({
  selector: 'app-recepciones-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './recepciones.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RecepcionesPage implements OnInit {
  private readonly ordenesService = inject(OrdenesCompraService);
  private readonly proveedoresService = inject(ProveedoresService);
  private readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);

  readonly canCrearOrden = computed(() => this.auth.hasPermission(Permissions.PROVEEDORES_CREAR));
  readonly canRecibir = computed(() => this.auth.hasPermission(Permissions.INVENTARIO_CREAR));
  readonly ordenes = signal<OrdenCompraResumen[]>([]);
  readonly proveedores = signal<ProveedorResponse[]>([]);
  readonly articulosProveedor = signal<ArticuloProveedorResponse[]>([]);
  readonly almacenes = signal<Almacen[]>([]);
  readonly recepciones = signal<RecepcionCompra[]>([]);
  readonly ordenSeleccionada = signal<OrdenCompra | null>(null);
  readonly loading = signal(false);
  readonly detalleLoading = signal(false);
  readonly saving = signal(false);
  readonly loadingArticulos = signal(false);
  readonly error = signal<string | null>(null);
  readonly detalleError = signal<string | null>(null);
  readonly almacenError = signal<string | null>(null);
  readonly pagina = signal(0);
  readonly totalPaginas = signal(0);
  readonly pendientes = signal(true);
  readonly mostrarFormulario = signal(false);
  readonly codigoOrden = signal('');
  readonly proveedorId = signal<number | null>(null);
  readonly lineasBorrador = signal<LineaBorrador[]>([{ idArticulo: null, cantidad: 1 }]);
  readonly almacenId = signal<number | null>(null);
  readonly cantidadesRecibir = signal<Record<number, number>>({});
  readonly intentoRecepcion = signal<CrearRecepcionRequest | null>(null);

  ngOnInit(): void {
    this.cargarOrdenes();
    this.proveedoresService.getProveedores({ activo: true }).subscribe({
      next: (proveedores) => this.proveedores.set(proveedores),
      error: (error) => this.messageService.add({
        severity: 'error',
        summary: 'No se pudieron cargar los proveedores',
        detail: this.mensajeError(error),
      }),
    });
  }

  toggleFormulario(): void {
    this.mostrarFormulario.update((visible) => !visible);
  }

  cargarOrdenes(): void {
    this.loading.set(true);
    this.error.set(null);
    this.ordenesService.listar(this.pendientes(), this.pagina()).subscribe({
      next: (page: PageResponse<OrdenCompraResumen>) => {
        this.ordenes.set(page.content);
        this.totalPaginas.set(page.totalPages);
        this.loading.set(false);
      },
      error: (error) => {
        this.error.set(this.mensajeError(error));
        this.loading.set(false);
      },
    });
  }

  cambiarVista(pendientes: boolean): void {
    this.pendientes.set(pendientes);
    this.pagina.set(0);
    this.ordenSeleccionada.set(null);
    this.recepciones.set([]);
    this.cargarOrdenes();
  }

  cambiarPagina(delta: number): void {
    const siguiente = this.pagina() + delta;
    if (siguiente >= 0 && siguiente < this.totalPaginas()) {
      this.pagina.set(siguiente);
      this.cargarOrdenes();
    }
  }

  seleccionarOrden(orden: OrdenCompraResumen): void {
    this.detalleLoading.set(true);
    this.detalleError.set(null);
    this.ordenSeleccionada.set(null);
    this.intentoRecepcion.set(null);
    this.ordenesService.obtener(orden.id).subscribe({
      next: (detalle) => {
        this.ordenSeleccionada.set(detalle);
        this.cantidadesRecibir.set(
          Object.fromEntries(detalle.detalles.map((linea) => [linea.id, linea.cantidadPendiente])),
        );
        this.detalleLoading.set(false);
        this.cargarHistorial(detalle.id);
        if (this.canRecibir()) {
          this.cargarAlmacenes();
        }
      },
      error: (error) => {
        this.detalleError.set(this.mensajeError(error));
        this.detalleLoading.set(false);
      },
    });
  }

  private cargarHistorial(id: number): void {
    this.ordenesService.listarRecepciones(id).subscribe({
      next: (recepciones) => this.recepciones.set(recepciones),
      error: (error) => this.messageService.add({
        severity: 'error',
        summary: 'No se pudo cargar el historial de recepciones',
        detail: this.mensajeError(error),
      }),
    });
  }

  private cargarAlmacenes(): void {
    this.almacenError.set(null);
    this.ordenesService.getAlmacenes().subscribe({
      next: (almacenes) => {
        this.almacenes.set(almacenes);
        this.almacenId.set(almacenes.length === 1 ? almacenes[0].id : null);
      },
      error: (error) => this.almacenError.set(this.mensajeError(error)),
    });
  }

  alCambiarProveedor(id: number | null): void {
    this.proveedorId.set(id);
    this.articulosProveedor.set([]);
    this.lineasBorrador.set([{ idArticulo: null, cantidad: 1 }]);
    if (id == null) {
      return;
    }
    this.loadingArticulos.set(true);
    this.proveedoresService.getArticulosDeProveedor(id).subscribe({
      next: (articulos) => {
        this.articulosProveedor.set(articulos);
        this.loadingArticulos.set(false);
      },
      error: (error) => {
        this.loadingArticulos.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'No se pudieron cargar los artículos del proveedor',
          detail: this.mensajeError(error),
        });
      },
    });
  }

  agregarLineaBorrador(): void {
    this.lineasBorrador.update((lineas) => [...lineas, { idArticulo: null, cantidad: 1 }]);
  }

  eliminarLineaBorrador(indice: number): void {
    this.lineasBorrador.update((lineas) => lineas.filter((_, actual) => actual !== indice));
  }

  actualizarLineaBorrador(
    indice: number,
    campo: keyof LineaBorrador,
    valor: number | null,
  ): void {
    this.lineasBorrador.update((lineas) =>
      lineas.map((linea, actual) => actual === indice
        ? { ...linea, [campo]: valor }
        : linea),
    );
  }

  crearOrden(): void {
    const proveedorId = this.proveedorId();
    const lineas = this.lineasBorrador();
    if (!this.codigoOrden().trim() || proveedorId == null
      || lineas.length === 0
      || lineas.some((linea) => linea.idArticulo == null || !Number.isFinite(linea.cantidad) || linea.cantidad <= 0)
      || new Set(lineas.map((linea) => linea.idArticulo)).size !== lineas.length) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Datos incompletos',
        detail: 'Indica código, proveedor, artículos distintos y cantidades mayores a cero.',
      });
      return;
    }

    this.saving.set(true);
    this.ordenesService.crear({
      codigo: this.codigoOrden().trim(),
      idProveedor: proveedorId,
      detalles: lineas.flatMap((linea) => linea.idArticulo == null
        ? []
        : [{ idArticulo: linea.idArticulo, cantidad: linea.cantidad }]),
    }).subscribe({
      next: (orden) => {
        this.saving.set(false);
        this.codigoOrden.set('');
        this.proveedorId.set(null);
        this.articulosProveedor.set([]);
        this.lineasBorrador.set([{ idArticulo: null, cantidad: 1 }]);
        this.mostrarFormulario.set(false);
        this.cambiarVista(true);
        this.messageService.add({
          severity: 'success',
          summary: 'Orden registrada',
          detail: orden.codigo,
        });
      },
      error: (error) => {
        this.saving.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'No se pudo registrar la orden',
          detail: this.mensajeError(error),
        });
      },
    });
  }

  actualizarCantidadRecibir(idDetalle: number, cantidad: number): void {
    this.cantidadesRecibir.update((actuales) => ({ ...actuales, [idDetalle]: cantidad }));
    this.intentoRecepcion.set(null);
  }

  confirmarRecepcion(): void {
    const orden = this.ordenSeleccionada();
    const almacenId = this.almacenId();
    if (orden == null || almacenId == null) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Selecciona un almacén',
        detail: 'Elige uno de los almacenes autorizados para recibir la mercancía.',
      });
      return;
    }

    let request = this.intentoRecepcion();
    if (request == null) {
      const detalles = orden.detalles
        .map((linea) => ({
          idDetalle: linea.id,
          cantidad: Number(this.cantidadesRecibir()[linea.id]),
        }))
        .filter((linea) => Number.isFinite(linea.cantidad) && linea.cantidad > 0);
      if (detalles.length === 0
        || detalles.some((linea) => linea.cantidad > (orden.detalles.find((d) => d.id === linea.idDetalle)?.cantidadPendiente ?? 0))) {
        this.messageService.add({
          severity: 'warn',
          summary: 'Cantidades inválidas',
          detail: 'Indica al menos una cantidad válida, sin superar lo pendiente.',
        });
        return;
      }
      request = {
        idAlmacen: almacenId,
        claveIdempotencia: this.nuevaClaveIdempotencia(),
        detalles,
      };
      this.intentoRecepcion.set(request);
    }

    this.saving.set(true);
    this.ordenesService.recibir(orden.id, request).subscribe({
      next: () => {
        this.saving.set(false);
        this.intentoRecepcion.set(null);
        this.messageService.add({
          severity: 'success',
          summary: 'Recepción registrada',
          detail: `Orden ${orden.codigo}`,
        });
        this.cargarOrdenes();
        this.seleccionarOrden(orden);
      },
      error: (error) => {
        this.saving.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'No se pudo registrar la recepción',
          detail: `${this.mensajeError(error)}. Reintenta sin cambiar los datos para conservar la clave de idempotencia.`,
        });
      },
    });
  }

  private mensajeError(error: { error?: { message?: string; detail?: string }; message?: string }): string {
    return error.error?.message
      ?? error.error?.detail
      ?? error.message
      ?? 'Ocurrió un error inesperado.';
  }

  private nuevaClaveIdempotencia(): string {
    if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
      return crypto.randomUUID();
    }
    return `${Date.now()}-${Math.random().toString(36).slice(2)}-${Math.random().toString(36).slice(2)}`;
  }
}

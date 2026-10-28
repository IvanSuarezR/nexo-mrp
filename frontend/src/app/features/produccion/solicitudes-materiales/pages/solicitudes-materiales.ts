import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { Almacen } from '@shared/models/almacen.model';
import { ArticuloResponse } from '@shared/models/articulo.models';
import { SaldosInventarioService } from '../../../inventario/saldos/services/saldos-inventario.service';
import { MpsService } from '../../mps/services/mps.service';
import {
  EntregaMaterial,
  RegistrarEntregaMaterialRequest,
  SolicitudMaterial,
  SolicitudMaterialResumen,
} from '../models/solicitud-material.models';
import { SolicitudesMaterialesService } from '../services/solicitudes-materiales.service';

@Component({
  selector: 'app-solicitudes-materiales-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './solicitudes-materiales.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SolicitudesMaterialesPage implements OnInit {
  private readonly solicitudesService = inject(SolicitudesMaterialesService);
  private readonly mpsService = inject(MpsService);
  private readonly inventarioService = inject(SaldosInventarioService);
  private readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);

  readonly canCrear = computed(() => this.auth.hasPermission(Permissions.MRP_EJECUTAR));
  readonly canEntregar = computed(() => this.auth.hasPermission(Permissions.INVENTARIO_CREAR));
  readonly solicitudes = signal<SolicitudMaterialResumen[]>([]);
  readonly articulosFabricar = signal<ArticuloResponse[]>([]);
  readonly almacenes = signal<Almacen[]>([]);
  readonly solicitudSeleccionada = signal<SolicitudMaterial | null>(null);
  readonly entregas = signal<EntregaMaterial[]>([]);
  readonly loading = signal(false);
  readonly detalleLoading = signal(false);
  readonly loadingArticulos = signal(false);
  readonly loadingAlmacenes = signal(false);
  readonly saving = signal(false);
  readonly error = signal<string | null>(null);
  readonly detalleError = signal<string | null>(null);
  readonly almacenError = signal<string | null>(null);
  readonly pagina = signal(0);
  readonly totalPaginas = signal(0);
  readonly mostrarHistorial = signal(false);
  readonly mostrarFormulario = signal(false);
  readonly articuloFabricarId = signal<number | null>(null);
  readonly cantidadPlanificada = signal<number>(1);
  readonly almacenId = signal<number | null>(null);
  readonly cantidadesEntrega = signal<Record<number, number>>({});
  readonly intentoEntrega = signal<RegistrarEntregaMaterialRequest | null>(null);

  ngOnInit(): void {
    if (this.canCrear()) {
      this.cargarArticulos();
    }
    this.cargarSolicitudes();
  }

  toggleFormulario(): void {
    this.mostrarFormulario.update((visible) => !visible);
  }

  cargarSolicitudes(): void {
    this.loading.set(true);
    this.error.set(null);
    const consulta = this.canCrear()
      ? this.solicitudesService.listar(this.pagina())
      : this.solicitudesService.pendientes(this.pagina());
    consulta.subscribe({
      next: (page) => {
        this.solicitudes.set(page.content);
        this.totalPaginas.set(page.totalPages);
        this.loading.set(false);
      },
      error: (error) => {
        this.error.set(this.mensajeError(error));
        this.loading.set(false);
      },
    });
  }

  cambiarVista(historial: boolean): void {
    this.mostrarHistorial.set(historial);
    this.pagina.set(0);
    this.solicitudSeleccionada.set(null);
    this.entregas.set([]);
    this.cargarSolicitudes();
  }

  cambiarPagina(delta: number): void {
    const siguiente = this.pagina() + delta;
    if (siguiente >= 0 && siguiente < this.totalPaginas()) {
      this.pagina.set(siguiente);
      this.cargarSolicitudes();
    }
  }

  private cargarArticulos(): void {
    this.loadingArticulos.set(true);
    this.mpsService.getArticulos({ tipo: 'PRODUCTO_TERMINADO' }).subscribe({
      next: (articulos) => {
        this.articulosFabricar.set(articulos.filter((articulo) => articulo.activo));
        this.loadingArticulos.set(false);
      },
      error: (error) => {
        this.loadingArticulos.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'No se pudieron cargar los productos',
          detail: this.mensajeError(error),
        });
      },
    });
  }

  crearSolicitud(): void {
    const articuloId = this.articuloFabricarId();
    const cantidad = Number(this.cantidadPlanificada());
    if (articuloId == null || !Number.isFinite(cantidad) || cantidad <= 0) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Datos incompletos',
        detail: 'Selecciona un producto y especifica una cantidad planificada mayor a cero.',
      });
      return;
    }

    this.saving.set(true);
    this.solicitudesService.crear({
      idArticuloFabricar: articuloId,
      cantidadPlanificada: cantidad,
    }).subscribe({
      next: (solicitud) => {
        this.saving.set(false);
        this.articuloFabricarId.set(null);
        this.cantidadPlanificada.set(1);
        this.mostrarFormulario.set(false);
        this.cambiarVista(false);
        this.seleccionarSolicitud(solicitud);
        this.messageService.add({
          severity: 'success',
          summary: 'Solicitud creada desde la BOM',
          detail: `Solicitud #${solicitud.id} con ${solicitud.detalles.length} componentes.`,
        });
      },
      error: (error) => {
        this.saving.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'No se pudo crear la solicitud',
          detail: this.mensajeError(error),
        });
      },
    });
  }

  seleccionarSolicitud(resumen: SolicitudMaterialResumen | SolicitudMaterial): void {
    this.detalleLoading.set(true);
    this.detalleError.set(null);
    this.solicitudSeleccionada.set(null);
    this.intentoEntrega.set(null);
    this.solicitudesService.obtener(resumen.id).subscribe({
      next: (solicitud) => {
        this.solicitudSeleccionada.set(solicitud);
        this.cantidadesEntrega.set(
          Object.fromEntries(
            solicitud.detalles.map((detalle) => [detalle.id, detalle.cantidadPendiente]),
          ),
        );
        this.detalleLoading.set(false);
        this.cargarEntregas(solicitud.id);
        if (this.canEntregar() && solicitud.estado !== 'COMPLETA') {
          this.cargarAlmacenes();
        }
      },
      error: (error) => {
        this.detalleError.set(this.mensajeError(error));
        this.detalleLoading.set(false);
      },
    });
  }

  private cargarEntregas(id: number): void {
    this.solicitudesService.entregas(id).subscribe({
      next: (entregas) => this.entregas.set(entregas),
      error: (error) => this.messageService.add({
        severity: 'error',
        summary: 'No se pudo cargar el historial de entregas',
        detail: this.mensajeError(error),
      }),
    });
  }

  private cargarAlmacenes(): void {
    this.loadingAlmacenes.set(true);
    this.almacenError.set(null);
    this.inventarioService.getAlmacenes().subscribe({
      next: (almacenes) => {
        this.almacenes.set(almacenes);
        this.almacenId.set(almacenes.length === 1 ? almacenes[0].id : null);
        this.loadingAlmacenes.set(false);
      },
      error: (error) => {
        this.almacenError.set(this.mensajeError(error));
        this.loadingAlmacenes.set(false);
      },
    });
  }

  actualizarCantidad(idDetalle: number, cantidad: number): void {
    this.cantidadesEntrega.update((actuales) => ({ ...actuales, [idDetalle]: cantidad }));
    this.actualizarIntentoPendiente();
  }

  actualizarAlmacen(idAlmacen: number | null): void {
    this.almacenId.set(idAlmacen);
    this.actualizarIntentoPendiente();
  }

  private actualizarIntentoPendiente(): void {
    const intento = this.intentoEntrega();
    if (intento == null) {
      return;
    }

    this.intentoEntrega.set({
      ...intento,
      idAlmacen: this.almacenId() ?? intento.idAlmacen,
      detalles: Object.entries(this.cantidadesEntrega())
        .map(([idDetalle, cantidad]) => ({ idDetalle: Number(idDetalle), cantidad: Number(cantidad) }))
        .filter((detalle) => Number.isFinite(detalle.cantidad) && detalle.cantidad > 0),
    });
  }

  confirmarEntrega(): void {
    const solicitud = this.solicitudSeleccionada();
    const almacenId = this.almacenId();
    if (solicitud == null || almacenId == null) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Selecciona un almacén',
        detail: 'Elige uno de los almacenes autorizados que aparecen en la lista.',
      });
      return;
    }

    let request = this.intentoEntrega();
    if (request == null) {
      const detalles = solicitud.detalles
        .map((detalle) => ({
          idDetalle: detalle.id,
          cantidad: Number(this.cantidadesEntrega()[detalle.id]),
        }))
        .filter((detalle) => Number.isFinite(detalle.cantidad) && detalle.cantidad > 0);
      if (detalles.length === 0 || detalles.some((detalle) => detalle.cantidad
        > (solicitud.detalles.find((linea) => linea.id === detalle.idDetalle)?.cantidadPendiente ?? 0))) {
        this.messageService.add({
          severity: 'warn',
          summary: 'Cantidades inválidas',
          detail: 'Indica al menos una cantidad válida y no superes lo pendiente.',
        });
        return;
      }
      request = {
        idAlmacen: almacenId,
        claveIdempotencia: this.nuevaClaveIdempotencia(),
        detalles,
      };
      this.intentoEntrega.set(request);
    }

    this.saving.set(true);
    this.solicitudesService.entregar(solicitud.id, request).subscribe({
      next: () => {
        this.saving.set(false);
        this.intentoEntrega.set(null);
        this.messageService.add({
          severity: 'success',
          summary: 'Entrega registrada',
          detail: `Solicitud #${solicitud.id}`,
        });
        this.cargarSolicitudes();
        this.seleccionarSolicitud(solicitud);
      },
      error: (error) => {
        this.saving.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'No se pudo registrar la entrega',
          detail: `${this.mensajeError(error)}. Puedes corregir los datos y reintentar; se conservará la clave idempotente.`,
        });
      },
    });
  }

  private nuevaClaveIdempotencia(): string {
    if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
      return crypto.randomUUID();
    }
    return `${Date.now()}-${Math.random().toString(36).slice(2)}-${Math.random().toString(36).slice(2)}`;
  }

  private mensajeError(error: { error?: { message?: string; detail?: string }; message?: string }): string {
    return error.error?.message
      ?? error.error?.detail
      ?? error.message
      ?? 'Ocurrió un error inesperado.';
  }
}

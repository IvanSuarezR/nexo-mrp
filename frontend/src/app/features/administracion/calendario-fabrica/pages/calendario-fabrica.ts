import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { switchMap, throwError } from 'rxjs';
import { RouterModule } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { SelectButtonModule } from 'primeng/selectbutton';
import { TooltipModule } from 'primeng/tooltip';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import {
  CalendarioResponse,
  CreateCalendarioRequest,
  DiaCalendarioCell,
  UpdateCalendarioRequest,
  VistaCalendario,
} from '../models/calendario-fabrica.model';
import { CalendarioFabricaService } from '../services/calendario-fabrica.service';
import { CalendarioStore } from '../services/calendario.store';
import { formatearFechaVisual } from '../utils/date-utils';
import { CalendarioGrid } from '../components/calendario-grid/calendario-grid';
import { CalendarioLista } from '../components/calendario-lista/calendario-lista';
import { DiaEspecialDialog } from '../components/dia-especial-dialog/dia-especial-dialog';
import { LeyendaCard } from '../components/leyenda-card/leyenda-card';
import { ProximosDiasCard } from '../components/proximos-dias-card/proximos-dias-card';
import { ResumenMesCard } from '../components/resumen-mes-card/resumen-mes-card';

@Component({
  selector: 'app-calendario-fabrica',
  standalone: true,
  imports: [
    FormsModule,
    RouterModule,
    SelectButtonModule,
    TooltipModule,
    CalendarioGrid,
    CalendarioLista,
    ResumenMesCard,
    ProximosDiasCard,
    LeyendaCard,
    DiaEspecialDialog,
  ],
  templateUrl: './calendario-fabrica.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CalendarioFabrica implements OnInit {
  readonly store = inject(CalendarioStore);
  private readonly calendarioService = inject(CalendarioFabricaService);
  private readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);

  // Permisos granulares
  readonly canConsultar = computed(() =>
    this.auth.hasPermission(Permissions.PARAMETROS_SISTEMA_CONSULTAR)
  );
  readonly canCrear = computed(() =>
    this.auth.hasPermission(Permissions.PARAMETROS_SISTEMA_CREAR)
  );
  readonly canEditar = computed(() =>
    this.auth.hasPermission(Permissions.PARAMETROS_SISTEMA_EDITAR)
  );
  readonly canEliminar = computed(() =>
    this.auth.hasPermission(Permissions.PARAMETROS_SISTEMA_EDITAR)
  );

  // Opciones de vista para SelectButton
  readonly opcionesVista = [
    { label: 'Mes', value: 'mes' },
    { label: 'Semana', value: 'semana' },
    { label: 'Lista', value: 'lista' },
  ];

  // Estado del modal de registro/edición
  readonly showDialog = signal<boolean>(false);
  readonly itemSeleccionado = signal<CalendarioResponse | null>(null);
  readonly fechaInicialModal = signal<string | null>(null);
  readonly saving = signal<boolean>(false);

  ngOnInit(): void {
    this.store.cargarDatos();
  }

  onVistaChange(vista: VistaCalendario): void {
    if (vista) {
      this.store.setVista(vista);
    }
  }

  // Manejo de clicks en el Grid
  onDiaClick(dia: DiaCalendarioCell): void {
    if (dia.tieneExcepcion && dia.registro) {
      if (this.canEditar()) {
        this.abrirEditar(dia.registro);
      }
    } else {
      if (this.canCrear()) {
        this.abrirCrear(dia.fechaIso);
      }
    }
  }

  abrirCrear(fechaIso?: string): void {
    if (!this.canCrear()) return;
    this.itemSeleccionado.set(null);
    this.fechaInicialModal.set(fechaIso ?? null);
    this.showDialog.set(true);
  }

  abrirEditar(item: CalendarioResponse): void {
    if (!this.canEditar()) return;
    this.itemSeleccionado.set(item);
    this.fechaInicialModal.set(item.fecha);
    this.showDialog.set(true);
  }

  cerrarDialog(): void {
    this.showDialog.set(false);
    this.itemSeleccionado.set(null);
    this.fechaInicialModal.set(null);
  }

  guardarDiaEspecial(event: {
    id?: number;
    payload: CreateCalendarioRequest | UpdateCalendarioRequest;
  }): void {
    if (this.saving()) return;
    this.saving.set(true);

    if (event.id) {
      // Edición: PUT /api/configuracion/calendario/{id}
      this.calendarioService
        .updateDia(event.id, event.payload as UpdateCalendarioRequest)
        .subscribe({
          next: (updated) => {
            this.saving.set(false);
            this.store.actualizarExcepcionLocal(updated);
            this.cerrarDialog();
            this.messageService.add({
              severity: 'success',
              summary: 'Día especial actualizado',
              detail: `Se actualizó la jornada del ${formatearFechaVisual(updated.fecha)}.`,
            });
          },
          error: (err: HttpErrorResponse) => {
            this.saving.set(false);
            this.manejarErrorGuardado(err, 'No se pudo actualizar el día especial.');
          },
        });
    } else {
      // El día puede estar guardado como parte de la semana normal: entonces se actualiza esa fila.
      const nuevo = event.payload as CreateCalendarioRequest;
      this.calendarioService
        .getCalendario(nuevo.fecha, nuevo.fecha)
        .pipe(
          switchMap((filas) => {
            const existente = filas?.find((fila) => fila.fecha === nuevo.fecha);
            if (existente && this.store.esDiaEspecial(existente)) {
              return throwError(() => new HttpErrorResponse({
                status: 409,
                error: { message: `El ${formatearFechaVisual(nuevo.fecha)} ya es un día especial: edítalo desde el calendario.` },
              }));
            }
            return existente
              ? this.calendarioService.updateDia(existente.id, {
                  esLaborable: nuevo.esLaborable,
                  motivoNoLaborable: nuevo.motivoNoLaborable,
                })
              : this.calendarioService.createDia(nuevo);
          }),
        )
        .subscribe({
          next: (created) => {
            this.saving.set(false);
            this.store.agregarExcepcionLocal(created);
            this.cerrarDialog();
            this.messageService.add({
              severity: 'success',
              summary: 'Día especial registrado',
              detail: `Se registró la jornada del ${formatearFechaVisual(created.fecha)}.`,
            });
          },
          error: (err: HttpErrorResponse) => {
            this.saving.set(false);
            this.manejarErrorGuardado(err, 'No se pudo registrar el día especial.');
          },
        });
    }
  }

  confirmarEliminar(item: CalendarioResponse): void {
    if (!this.canEliminar()) return;

    const fechaFormateada = formatearFechaVisual(item.fecha);
    const motivoTexto = item.motivoNoLaborable || (item.esLaborable ? 'Laborable especial' : 'No laborable');

    this.confirmationService.confirm({
      header: 'Eliminar día especial',
      message: `¿Eliminar el día especial del ${fechaFormateada} – ${motivoTexto}? Esta acción no se puede deshacer.`,
      icon: 'pi pi-exclamation-triangle',
      acceptButtonProps: {
        label: 'Eliminar',
        severity: 'danger',
      },
      rejectButtonProps: {
        label: 'Cancelar',
        severity: 'secondary',
        outlined: true,
      },
      accept: () => {
        this.calendarioService.deleteDia(item.id).subscribe({
          next: () => {
            this.store.eliminarExcepcionLocal(item.id);
            this.messageService.add({
              severity: 'success',
              summary: 'Día especial eliminado',
              detail: `Se eliminó la excepción del ${fechaFormateada}.`,
            });
          },
          error: (err) => {
            this.messageService.add({
              severity: 'error',
              summary: 'Error al eliminar',
              detail: this.extraerMensajeBackend(err, 'No se pudo eliminar el día especial.'),
            });
          },
        });
      },
    });
  }

  private manejarErrorGuardado(err: HttpErrorResponse, fallback: string): void {
    if (err.status === 409) {
      this.messageService.add({
        severity: 'error',
        summary: 'Fecha ya registrada',
        detail: this.extraerMensajeBackend(err, 'Ya existe un registro para esta fecha.'),
        life: 5000,
      });
      return;
    }
    if (err.status === 403) {
      this.messageService.add({
        severity: 'error',
        summary: 'Acceso denegado',
        detail: 'No tienes permiso para esta acción.',
      });
      return;
    }
    this.messageService.add({
      severity: 'error',
      summary: 'Error',
      detail: this.extraerMensajeBackend(err, fallback),
      life: 5000,
    });
  }

  private extraerMensajeBackend(err: unknown, fallback: string): string {
    const http = err as HttpErrorResponse;
    if (http?.status === 0) return 'No se pudo conectar con el servidor.';
    const body = http?.error as { message?: string } | null;
    return body?.message || fallback;
  }
}

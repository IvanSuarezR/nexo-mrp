import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { RouterModule } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import {
  CalendarioResponse,
  CreateCalendarioRequest,
  DiaCalendarioGrid,
  TipoFiltroCalendario,
  UpdateCalendarioRequest,
} from '../models/calendario-fabrica.model';
import { CalendarioFabricaService } from '../services/calendario-fabrica.service';
import {
  formatearFechaIso,
  parsearFechaIso,
} from '../utils/date-utils';
import { CalendarioGrid } from '../components/calendario-grid/calendario-grid';
import { ConfirmDeleteModal } from '../components/confirm-delete-modal/confirm-delete-modal';
import { DiaForm } from '../components/dia-form/dia-form';
import { DiasEspecialesTabla } from '../components/dias-especiales-tabla/dias-especiales-tabla';

@Component({
  selector: 'app-calendario-fabrica',
  standalone: true,
  imports: [
    CommonModule,
    RouterModule,
    CalendarioGrid,
    DiasEspecialesTabla,
    DiaForm,
    ConfirmDeleteModal,
  ],
  templateUrl: './calendario-fabrica.html',
  styleUrl: './calendario-fabrica.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CalendarioFabrica implements OnInit {
  private readonly calendarioService = inject(CalendarioFabricaService);
  private readonly auth = inject(AuthService);

  readonly anioActual = signal<number>(new Date().getFullYear());
  readonly mesActual = signal<number>(new Date().getMonth() + 1);

  readonly registros = signal<CalendarioResponse[]>([]);
  readonly isLoading = signal<boolean>(true);
  readonly isSaving = signal<boolean>(false);
  readonly isDeleting = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);
  readonly toastMessage = signal<{ type: 'success' | 'error'; text: string } | null>(null);

  readonly filtroActual = signal<TipoFiltroCalendario>('TODOS');
  readonly diaSeleccionadoIso = signal<string | null>(null);

  // Formulario en la columna derecha
  readonly isEditing = signal<boolean>(false);
  readonly editingId = signal<number | null>(null);
  readonly formFecha = signal<string>(formatearFechaIso(new Date()));
  readonly formEsLaborable = signal<boolean>(false);
  readonly formMotivo = signal<string>('');
  readonly errorFecha = signal<string | null>(null);

  // Modal de confirmación para eliminar
  readonly itemParaEliminar = signal<CalendarioResponse | null>(null);

  // Permisos de administrador alineados con Spring Security
  readonly canEdit = computed(() => this.auth.hasAnyRole(['ADMINISTRADOR']));

  // Rango visible calculado (incluyendo días de relleno Lunes a Domingo)
  readonly rangoVisible = computed(() => {
    const anio = this.anioActual();
    const mes = this.mesActual();

    const primerDiaMes = new Date(anio, mes - 1, 1, 12, 0, 0);
    const ultimoDiaMes = new Date(anio, mes, 0, 12, 0, 0);

    // Ajustar a Lunes de la primera semana
    const diaSemanaPrimerDia = (primerDiaMes.getDay() + 6) % 7; // 0=Lun, 6=Dom
    const fechaInicio = new Date(primerDiaMes);
    fechaInicio.setDate(primerDiaMes.getDate() - diaSemanaPrimerDia);

    // Ajustar a Domingo de la última semana
    const diaSemanaUltimoDia = (ultimoDiaMes.getDay() + 6) % 7;
    const fechaFin = new Date(ultimoDiaMes);
    fechaFin.setDate(ultimoDiaMes.getDate() + (6 - diaSemanaUltimoDia));

    return {
      desdeIso: formatearFechaIso(fechaInicio),
      hastaIso: formatearFechaIso(fechaFin),
      fechaInicio,
      fechaFin,
    };
  });

  // Matriz de días del calendario para el grid
  readonly diasGrid = computed<DiaCalendarioGrid[]>(() => {
    const { fechaInicio, fechaFin } = this.rangoVisible();
    const anio = this.anioActual();
    const mes = this.mesActual();
    const hoyIso = formatearFechaIso(new Date());

    const mapaRegistros = new Map<string, CalendarioResponse>();
    for (const r of this.registros()) {
      mapaRegistros.set(r.fecha, r);
    }

    const lista: DiaCalendarioGrid[] = [];
    const actual = new Date(fechaInicio);

    while (actual <= fechaFin) {
      const iso = formatearFechaIso(actual);
      const registro = mapaRegistros.get(iso);
      const esDelMes = actual.getFullYear() === anio && actual.getMonth() + 1 === mes;

      lista.push({
        fechaIso: iso,
        numeroDia: actual.getDate(),
        esDelMes,
        esHoy: iso === hoyIso,
        // Si hay registro en backend, usa su esLaborable; si no, por defecto es laborable
        esLaborable: registro ? registro.esLaborable : true,
        motivo: registro ? registro.motivoNoLaborable : null,
        registroId: registro ? registro.id : null,
        tieneRegistro: Boolean(registro),
      });

      actual.setDate(actual.getDate() + 1);
    }

    return lista;
  });

  ngOnInit(): void {
    this.cargarCalendario();
  }

  cargarCalendario(): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    const { desdeIso, hastaIso } = this.rangoVisible();

    this.calendarioService.getCalendario(desdeIso, hastaIso).subscribe({
      next: (datos) => {
        this.registros.set(datos ?? []);
        this.isLoading.set(false);
      },
      error: (err) => {
        this.isLoading.set(false);
        const msg =
          err?.error?.message ||
          (err?.status === 403
            ? 'No tiene permisos para consultar el calendario de fábrica.'
            : 'Error al cargar los datos del calendario.');
        this.errorMessage.set(msg);
      },
    });
  }

  cambiarMes(delta: -1 | 1): void {
    let nuevoMes = this.mesActual() + delta;
    let nuevoAnio = this.anioActual();

    if (nuevoMes > 12) {
      nuevoMes = 1;
      nuevoAnio += 1;
    } else if (nuevoMes < 1) {
      nuevoMes = 12;
      nuevoAnio -= 1;
    }

    this.anioActual.set(nuevoAnio);
    this.mesActual.set(nuevoMes);
    this.cargarCalendario();
  }

  cambiarFiltro(f: TipoFiltroCalendario): void {
    this.filtroActual.set(f);
  }

  seleccionarDiaDesdeGrid(dia: DiaCalendarioGrid): void {
    this.diaSeleccionadoIso.set(dia.fechaIso);
    this.errorFecha.set(null);

    if (dia.tieneRegistro && dia.registroId) {
      // Cargar modo edición
      this.isEditing.set(true);
      this.editingId.set(dia.registroId);
      this.formFecha.set(dia.fechaIso);
      this.formEsLaborable.set(dia.esLaborable);
      this.formMotivo.set(dia.motivo ?? '');
    } else {
      // Cargar modo creación con esa fecha
      this.isEditing.set(false);
      this.editingId.set(null);
      this.formFecha.set(dia.fechaIso);
      this.formEsLaborable.set(false); // Al registrar un día especial, suele ser no laborable
      this.formMotivo.set('');
    }
  }

  abrirCrearNuevo(): void {
    this.isEditing.set(false);
    this.editingId.set(null);
    this.formFecha.set(formatearFechaIso(new Date()));
    this.formEsLaborable.set(false);
    this.formMotivo.set('');
    this.errorFecha.set(null);
    this.diaSeleccionadoIso.set(null);

    // Scroll o foco en pantallas móviles
    const inputFecha = document.getElementById('input-fecha-cal');
    if (inputFecha) {
      inputFecha.focus();
    }
  }

  cargarRegistroParaEditar(item: CalendarioResponse): void {
    this.isEditing.set(true);
    this.editingId.set(item.id);
    this.formFecha.set(item.fecha);
    this.formEsLaborable.set(item.esLaborable);
    this.formMotivo.set(item.motivoNoLaborable ?? '');
    this.errorFecha.set(null);
    this.diaSeleccionadoIso.set(item.fecha);
  }

  cancelarEdicion(): void {
    this.abrirCrearNuevo();
  }

  onFechaFormChange(f: string): void {
    this.formFecha.set(f);
    this.errorFecha.set(null);
  }

  onEsLaborableFormChange(esLab: boolean): void {
    this.formEsLaborable.set(esLab);
  }

  onMotivoFormChange(m: string): void {
    this.formMotivo.set(m);
  }

  guardarDia(): void {
    if (!this.canEdit()) {
      this.mostrarToast('error', 'No tiene permisos para modificar el calendario.');
      return;
    }

    this.errorFecha.set(null);
    const fecha = this.formFecha();
    const esLaborable = this.formEsLaborable();
    const motivo = esLaborable ? null : this.formMotivo().trim() || null;

    if (!fecha) {
      this.errorFecha.set('La fecha es requerida.');
      return;
    }

    if (!esLaborable && !motivo) {
      this.mostrarToast('error', 'Un día no laborable requiere un motivo.');
      return;
    }

    this.isSaving.set(true);

    if (this.isEditing() && this.editingId()) {
      const payload: UpdateCalendarioRequest = {
        esLaborable,
        motivoNoLaborable: motivo,
      };

      this.calendarioService.updateDia(this.editingId()!, payload).subscribe({
        next: (actualizado) => {
          this.isSaving.set(false);
          this.mostrarToast('success', `Día ${actualizado.fecha} actualizado correctamente.`);
          this.abrirCrearNuevo();
          this.cargarCalendario();
        },
        error: (err) => {
          this.isSaving.set(false);
          const msg = err?.error?.message || 'Error al actualizar el día de calendario.';
          this.mostrarToast('error', msg);
        },
      });
      return;
    }

    // Creación
    const createPayload: CreateCalendarioRequest = {
      fecha,
      esLaborable,
      motivoNoLaborable: motivo,
    };

    this.calendarioService.createDia(createPayload).subscribe({
      next: (creado) => {
        this.isSaving.set(false);
        this.mostrarToast('success', `Día ${creado.fecha} registrado en el calendario.`);
        this.abrirCrearNuevo();
        this.cargarCalendario();
      },
      error: (err) => {
        this.isSaving.set(false);
        if (err?.status === 409) {
          const mensajeConflict =
            err?.error?.message || `Ya existe una entrada en el calendario para la fecha: ${fecha}`;
          this.errorFecha.set(mensajeConflict);
          this.mostrarToast('error', mensajeConflict);
        } else {
          const msg = err?.error?.message || 'Error al registrar el día en el calendario.';
          this.mostrarToast('error', msg);
        }
      },
    });
  }

  solicitarEliminar(item: CalendarioResponse): void {
    if (!this.canEdit()) return;
    this.itemParaEliminar.set(item);
  }

  cancelarEliminar(): void {
    this.itemParaEliminar.set(null);
  }

  confirmarEliminar(): void {
    const item = this.itemParaEliminar();
    if (!item) return;

    this.isDeleting.set(true);
    this.calendarioService.deleteDia(item.id).subscribe({
      next: () => {
        this.isDeleting.set(false);
        this.itemParaEliminar.set(null);
        this.mostrarToast('success', `Registro del día ${item.fecha} eliminado.`);
        if (this.editingId() === item.id) {
          this.abrirCrearNuevo();
        }
        this.cargarCalendario();
      },
      error: (err) => {
        this.isDeleting.set(false);
        const msg = err?.error?.message || 'No se pudo eliminar el registro del calendario.';
        this.mostrarToast('error', msg);
      },
    });
  }

  mostrarToast(type: 'success' | 'error', text: string): void {
    this.toastMessage.set({ type, text });
    setTimeout(() => {
      this.toastMessage.set(null);
    }, 4500);
  }
}

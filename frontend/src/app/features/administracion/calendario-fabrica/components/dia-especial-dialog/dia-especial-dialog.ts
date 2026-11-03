import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  OnInit,
  output,
  signal,
} from '@angular/core';
import {
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { DatePickerModule } from 'primeng/datepicker';
import { DialogModule } from 'primeng/dialog';
import { SelectButtonModule } from 'primeng/selectbutton';
import { PrimeNG } from 'primeng/config';
import {
  CalendarioResponse,
  CreateCalendarioRequest,
  UpdateCalendarioRequest,
} from '../../models/calendario-fabrica.model';
import {
  formatearFechaIso,
  parsearFechaIso,
} from '../../utils/date-utils';

@Component({
  selector: 'app-dia-especial-dialog',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    DialogModule,
    DatePickerModule,
    SelectButtonModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog
      [visible]="visible()"
      (visibleChange)="onVisibleChange($event)"
      [modal]="true"
      [dismissableMask]="true"
      [closeOnEscape]="true"
      [draggable]="false"
      [resizable]="false"
      [style]="{ width: '32rem', maxWidth: '95vw' }"
      [header]="isEditing() ? 'Editar día especial' : 'Registrar día especial'">

      <form [formGroup]="form" (ngSubmit)="guardar()" class="space-y-4 pt-1 text-xs">
        
        <!-- Campo Fecha: DatePicker -->
        <div>
          <label for="dia-especial-dialog-fecha" class="block font-semibold text-ink mb-1">
            Fecha *
          </label>
          <p-datepicker inputId="dia-especial-dialog-fecha"
            formControlName="fecha"
            dateFormat="dd/mm/yy"
            [showIcon]="true"
            [disabled]="isEditing()"
            styleClass="w-full !h-9 text-xs"
            inputStyleClass="!h-9 text-xs"
            appendTo="body"
          />
          @if (fechaCtrl.touched && fechaCtrl.errors?.['required']) {
            <p class="mt-1 text-meta text-danger">
              La fecha es obligatoria.
            </p>
          }
          @if (errorBackendFecha()) {
            <p class="mt-1 text-meta text-danger">
              {{ errorBackendFecha() }}
            </p>
          }
        </div>

        <!-- Campo Tipo de día: SelectButton -->
        <div>
          <label for="dia-especial-dialog-motivoNoLaborable" class="block font-semibold text-ink mb-1">
            Tipo de día *
          </label>
          <p-selectbutton
            formControlName="esLaborable"
            [options]="tipoOpciones"
            optionLabel="label"
            optionValue="value"
            styleClass="w-full"
            ariaLabel="Tipo de día"
          />
        </div>

        <!-- Campo Motivo (textarea) -->
        <div>
          <div class="flex items-center justify-between mb-1">
            <label for="dia-especial-dialog-motivoNoLaborable" class="font-semibold text-ink">
              Motivo {{ esLaborableCtrl.value ? '(opcional)' : '*' }}
            </label>
            <span class="text-meta text-muted font-mono">
              {{ (motivoCtrl.value || '').length }} / 150
            </span>
          </div>

          <textarea id="dia-especial-dialog-motivoNoLaborable"
            formControlName="motivoNoLaborable"
            rows="3"
            maxlength="150"
            [placeholder]="esLaborableCtrl.value ? 'Ej. Jornada de recuperación o inventario (opcional)' : 'Ej. Feriado de Navidad, mantenimiento programado...'"
            class="w-full p-2.5 bg-white border border-line rounded-lg text-xs text-ink placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-brand/20 focus:border-brand transition resize-none">
          </textarea>

          @if (motivoCtrl.touched && motivoCtrl.errors?.['required']) {
            <p class="mt-1 text-meta text-danger">
              El motivo es obligatorio para días no laborables.
            </p>
          }
          @if (errorBackendMotivo()) {
            <p class="mt-1 text-meta text-danger">
              {{ errorBackendMotivo() }}
            </p>
          }
        </div>

      </form>

      <!-- Pie del Diálogo -->
      <ng-template #footer>
        <div class="flex items-center justify-end gap-2 pt-2 border-t border-line">
          <button
            type="button"
            (click)="cancelar()"
            [disabled]="saving()"
            class="h-8 px-3 rounded-lg border border-line text-xs font-semibold text-muted hover:text-ink hover:bg-slate-50 transition cursor-pointer disabled:opacity-50">
            Cancelar
          </button>

          <button
            type="button"
            (click)="guardar()"
            [disabled]="form.invalid || saving()"
            class="h-8 px-4 bg-brand hover:bg-brand-strong text-brand-contrast rounded-lg text-xs font-semibold transition cursor-pointer shadow-xs inline-flex items-center gap-1.5 disabled:opacity-50 disabled:cursor-not-allowed">
            @if (saving()) {
              <i class="pi pi-spinner animate-spin text-xs"></i>
              <span>Guardando...</span>
            } @else {
              <span>Guardar</span>
            }
          </button>
        </div>
      </ng-template>

    </p-dialog>
  `,
})
export class DiaEspecialDialog implements OnInit {
  private readonly primeng = inject(PrimeNG);

  readonly visible = input.required<boolean>();
  readonly item = input<CalendarioResponse | null>(null);
  readonly fechaInicialIso = input<string | null>(null);
  readonly saving = input<boolean>(false);
  readonly errorBackend = input<string | null>(null);

  readonly onGuardar = output<{
    id?: number;
    payload: CreateCalendarioRequest | UpdateCalendarioRequest;
  }>();
  readonly onCerrar = output<void>();

  readonly isEditing = signal<boolean>(false);
  readonly errorBackendFecha = signal<string | null>(null);
  readonly errorBackendMotivo = signal<string | null>(null);

  readonly tipoOpciones = [
    { label: 'No laborable', value: false },
    { label: 'Laborable especial', value: true },
  ];

  readonly form = new FormGroup({
    fecha: new FormControl<Date | null>(null, [Validators.required]),
    esLaborable: new FormControl<boolean>(false, [Validators.required]),
    motivoNoLaborable: new FormControl<string>(''),
  });

  get fechaCtrl() {
    return this.form.get('fecha') as FormControl<Date | null>;
  }

  get esLaborableCtrl() {
    return this.form.get('esLaborable') as FormControl<boolean>;
  }

  get motivoCtrl() {
    return this.form.get('motivoNoLaborable') as FormControl<string>;
  }

  constructor() {
    effect(() => {
      const it = this.item();
      const fInit = this.fechaInicialIso();
      const isVisible = this.visible();

      if (!isVisible) return;

      this.errorBackendFecha.set(null);
      this.errorBackendMotivo.set(null);

      if (it) {
        this.isEditing.set(true);
        this.form.patchValue({
          fecha: parsearFechaIso(it.fecha),
          esLaborable: it.esLaborable,
          motivoNoLaborable: it.motivoNoLaborable ?? '',
        });
        this.fechaCtrl.disable();
      } else {
        this.isEditing.set(false);
        this.fechaCtrl.enable();
        const initialDate = fInit ? parsearFechaIso(fInit) : new Date();
        this.form.patchValue({
          fecha: initialDate,
          esLaborable: false,
          motivoNoLaborable: '',
        });
      }
      this.actualizarValidadoresMotivo(this.esLaborableCtrl.value);
    });

    // Reacción dinámica al cambiar el switch/SelectButton de tipo de día
    this.esLaborableCtrl.valueChanges.subscribe((esLaborable) => {
      this.actualizarValidadoresMotivo(!!esLaborable);
    });
  }

  ngOnInit(): void {
    // Configuración regional de PrimeNG para español con semana iniciando en Lunes
    this.primeng.setTranslation({
      firstDayOfWeek: 1, // Lunes
      dayNames: [
        'domingo',
        'lunes',
        'martes',
        'miércoles',
        'jueves',
        'viernes',
        'sábado',
      ],
      dayNamesShort: ['dom', 'lun', 'mar', 'mié', 'jue', 'vie', 'sáb'],
      dayNamesMin: ['D', 'L', 'M', 'X', 'J', 'V', 'S'],
      monthNames: [
        'Enero',
        'Febrero',
        'Marzo',
        'Abril',
        'Mayo',
        'Junio',
        'Julio',
        'Agosto',
        'Septiembre',
        'Octubre',
        'Noviembre',
        'Diciembre',
      ],
      monthNamesShort: [
        'Ene',
        'Feb',
        'Mar',
        'Abr',
        'May',
        'Jun',
        'Jul',
        'Ago',
        'Sep',
        'Oct',
        'Nov',
        'Dic',
      ],
      today: 'Hoy',
      clear: 'Limpiar',
    });
  }

  private actualizarValidadoresMotivo(esLaborable: boolean): void {
    if (esLaborable) {
      // Laborable especial: opcional o sin motivo (backend prohíbe motivo en laborable)
      this.motivoCtrl.clearValidators();
    } else {
      // No laborable: obligatorio
      this.motivoCtrl.setValidators([Validators.required, Validators.maxLength(150)]);
    }
    this.motivoCtrl.updateValueAndValidity();
  }

  onVisibleChange(v: boolean): void {
    if (!v) {
      this.onCerrar.emit();
    }
  }

  cancelar(): void {
    this.onCerrar.emit();
  }

  guardar(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }

    const val = this.form.getRawValue();
    const esLaborable = !!val.esLaborable;
    // REGLA BACKEND: Si esLaborable=true, el backend rechaza con 400 si tiene motivo!
    // Por tanto, si esLaborable=true, motivoNoLaborable DEBE ser null o undefined.
    const motivoClean = esLaborable ? null : (val.motivoNoLaborable?.trim() || null);

    if (this.isEditing() && this.item()) {
      const payload: UpdateCalendarioRequest = {
        esLaborable,
        motivoNoLaborable: motivoClean,
      };
      this.onGuardar.emit({ id: this.item()!.id, payload });
    } else {
      const fechaDate = val.fecha ?? new Date();
      const payload: CreateCalendarioRequest = {
        fecha: formatearFechaIso(fechaDate),
        esLaborable,
        motivoNoLaborable: motivoClean,
      };
      this.onGuardar.emit({ payload });
    }
  }
}

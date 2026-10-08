import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  input,
  output,
} from '@angular/core';
import { FormsModule } from '@angular/forms';

@Component({
  selector: 'app-dia-form',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './dia-form.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DiaForm {
  readonly isEditing = input<boolean>(false);
  readonly fecha = input.required<string>();
  readonly esLaborable = input.required<boolean>();
  readonly motivo = input.required<string>();
  readonly errorFecha = input<string | null>(null);
  readonly isSaving = input<boolean>(false);
  readonly canEdit = input<boolean>(true);

  readonly fechaChange = output<string>();
  readonly esLaborableChange = output<boolean>();
  readonly motivoChange = output<string>();
  readonly cancel = output<void>();
  readonly save = output<void>();

  readonly errorMotivo = computed<string | null>(() => {
    if (!this.esLaborable() && (!this.motivo() || !this.motivo().trim())) {
      return 'Un día no laborable requiere un motivo descriptivo.';
    }
    return null;
  });

  readonly isFormValid = computed(() => {
    if (!this.fecha()) return false;
    if (!this.esLaborable() && (!this.motivo() || !this.motivo().trim())) return false;
    return true;
  });

  onFechaInput(val: string): void {
    this.fechaChange.emit(val);
  }

  setTipoDia(esLab: boolean): void {
    if (this.isSaving()) return;
    this.esLaborableChange.emit(esLab);
    if (esLab) {
      this.motivoChange.emit('');
    }
  }

  onMotivoInput(val: string): void {
    this.motivoChange.emit(val);
  }

  onSubmit(): void {
    if (!this.isFormValid() || this.isSaving() || !this.canEdit()) return;
    this.save.emit();
  }
}

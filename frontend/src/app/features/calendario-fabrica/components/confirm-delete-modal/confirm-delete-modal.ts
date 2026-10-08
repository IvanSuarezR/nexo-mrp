import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { CalendarioResponse } from '../../models/calendario-fabrica.model';
import { formatearFechaVisual } from '../../utils/date-utils';

@Component({
  selector: 'app-confirm-delete-modal',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './confirm-delete-modal.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ConfirmDeleteModal {
  readonly item = input.required<CalendarioResponse>();
  readonly isDeleting = input<boolean>(false);

  readonly cancel = output<void>();
  readonly confirm = output<void>();

  getFechaFormateada(): string {
    return formatearFechaVisual(this.item().fecha);
  }
}

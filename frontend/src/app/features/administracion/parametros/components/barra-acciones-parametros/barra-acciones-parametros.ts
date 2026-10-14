import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

@Component({
  selector: 'app-barra-acciones-parametros',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './barra-acciones-parametros.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BarraAccionesParametros {
  readonly isSaving = input<boolean>(false);
  readonly isDirty = input<boolean>(false);
  readonly isValid = input<boolean>(true);
  readonly canEdit = input<boolean>(true);

  readonly resetDefaults = output<void>();
  readonly cancel = output<void>();
  readonly save = output<void>();
}

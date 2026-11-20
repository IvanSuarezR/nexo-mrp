import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TooltipModule } from 'primeng/tooltip';
import { vozDisponible } from '@core/voz/dictado';
import { QbeEstado } from '../../services/qbe-estado';

/** Pestaña 2: consultas por ejemplo, armadas a mano o traducidas de una pregunta. */
@Component({
  selector: 'app-consultas-qbe',
  standalone: true,
  imports: [DecimalPipe, FormsModule, TooltipModule],
  templateUrl: './consultas-qbe.html',
  host: { class: 'block' },
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ConsultasQbe {
  protected readonly q = inject(QbeEstado);
  protected readonly vozDisponible = vozDisponible();
}

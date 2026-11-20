import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { QbeEstado } from '../../services/qbe-estado';
import { KpisPanel } from '../kpis-panel/kpis-panel';

/** Pestaña 3: gráficos e indicadores de la consulta activa. */
@Component({
  selector: 'app-tablero-bi',
  standalone: true,
  imports: [CommonModule, FormsModule, KpisPanel],
  templateUrl: './tablero-bi.html',
  host: { class: 'block' },
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TableroBi {
  protected readonly q = inject(QbeEstado);
}

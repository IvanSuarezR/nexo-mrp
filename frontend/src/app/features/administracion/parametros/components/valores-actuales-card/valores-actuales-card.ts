import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { ConfiguracionResponse } from '../../models/configuracion.model';

@Component({
  selector: 'app-valores-actuales-card',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './valores-actuales-card.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ValoresActualesCard {
  readonly configuracion = input<ConfiguracionResponse | null>(null);
}

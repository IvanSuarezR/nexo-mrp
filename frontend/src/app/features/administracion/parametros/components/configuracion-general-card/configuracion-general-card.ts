import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CATALOGO_MONEDAS, CATALOGO_UNIDADES_TIEMPO } from '../../models/configuracion.model';

@Component({
  selector: 'app-configuracion-general-card',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './configuracion-general-card.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ConfiguracionGeneralCard {
  readonly horizonte = input.required<number>();
  readonly unidadTiempo = input.required<string>();
  readonly moneda = input.required<string>();
  readonly disabled = input<boolean>(false);
  readonly errorHorizonte = input<string | null>(null);

  readonly horizonteChange = output<number>();
  readonly unidadTiempoChange = output<string>();
  readonly monedaChange = output<string>();

  readonly unidadesCatalogo = CATALOGO_UNIDADES_TIEMPO;
  readonly monedasCatalogo = CATALOGO_MONEDAS;

  onHorizonteInput(value: string | number): void {
    const parsed = Number(value);
    this.horizonteChange.emit(isNaN(parsed) ? 0 : parsed);
  }

  ajustarHorizonte(delta: number): void {
    if (this.disabled()) return;
    const actual = this.horizonte();
    const nuevo = Math.max(1, actual + delta);
    this.horizonteChange.emit(nuevo);
  }

  onUnidadChange(value: string): void {
    this.unidadTiempoChange.emit(value);
  }

  onMonedaChange(value: string): void {
    this.monedaChange.emit(value);
  }
}

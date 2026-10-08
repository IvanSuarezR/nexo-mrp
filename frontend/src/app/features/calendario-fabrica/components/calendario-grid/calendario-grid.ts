import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import {
  DiaCalendarioGrid,
  TipoFiltroCalendario,
} from '../../models/calendario-fabrica.model';
import { DIAS_SEMANA_CORTO, formatearRangoMes } from '../../utils/date-utils';

@Component({
  selector: 'app-calendario-grid',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './calendario-grid.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CalendarioGrid {
  readonly dias = input.required<DiaCalendarioGrid[]>();
  readonly anioActual = input.required<number>();
  readonly mesActual = input.required<number>();
  readonly filtroActual = input<TipoFiltroCalendario>('TODOS');
  readonly diaSeleccionadoIso = input<string | null>(null);
  readonly isLoading = input<boolean>(false);

  readonly cambiarMes = output<-1 | 1>();
  readonly cambiarFiltro = output<TipoFiltroCalendario>();
  readonly seleccionarDia = output<DiaCalendarioGrid>();

  readonly diasSemanaEncabezado = DIAS_SEMANA_CORTO;

  readonly rangoTexto = computed(() => {
    return formatearRangoMes(this.anioActual(), this.mesActual());
  });

  onDiaClick(dia: DiaCalendarioGrid): void {
    this.seleccionarDia.emit(dia);
  }

  onFiltroClick(f: TipoFiltroCalendario): void {
    this.cambiarFiltro.emit(f);
  }

  esDiaFiltrado(dia: DiaCalendarioGrid): boolean {
    const f = this.filtroActual();
    if (f === 'TODOS') return false;
    if (f === 'LABORABLES') return !dia.esLaborable;
    if (f === 'NO_LABORABLES') return dia.esLaborable;
    return false;
  }
}

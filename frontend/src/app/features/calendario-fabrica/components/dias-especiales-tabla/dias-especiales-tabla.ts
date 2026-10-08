import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CalendarioResponse } from '../../models/calendario-fabrica.model';
import {
  formatearFechaVisual,
  obtenerNombreDiaSemana,
} from '../../utils/date-utils';

@Component({
  selector: 'app-dias-especiales-tabla',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './dias-especiales-tabla.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DiasEspecialesTabla {
  readonly registros = input.required<CalendarioResponse[]>();
  readonly canEdit = input<boolean>(true);
  readonly isLoading = input<boolean>(false);

  readonly editar = output<CalendarioResponse>();
  readonly solicitarEliminar = output<CalendarioResponse>();

  readonly busqueda = signal<string>('');
  readonly paginaActual = signal<number>(1);
  readonly elementosPorPagina = 5;

  readonly filtrados = computed(() => {
    const q = this.busqueda().trim().toLowerCase();
    const lista = this.registros() ?? [];
    if (!q) {
      return lista;
    }
    return lista.filter((item) => {
      const matchFecha = item.fecha.toLowerCase().includes(q) || formatearFechaVisual(item.fecha).includes(q);
      const matchMotivo = (item.motivoNoLaborable ?? '').toLowerCase().includes(q);
      const matchDia = obtenerNombreDiaSemana(item.fecha).toLowerCase().includes(q);
      return matchFecha || matchMotivo || matchDia;
    });
  });

  readonly totalPaginas = computed(() => {
    const total = this.filtrados().length;
    return Math.max(1, Math.ceil(total / this.elementosPorPagina));
  });

  readonly paginados = computed(() => {
    const inicio = (this.paginaActual() - 1) * this.elementosPorPagina;
    return this.filtrados().slice(inicio, inicio + this.elementosPorPagina);
  });

  readonly textoPaginacion = computed(() => {
    const total = this.filtrados().length;
    if (total === 0) return 'Mostrando 0 de 0 registros';
    const inicio = (this.paginaActual() - 1) * this.elementosPorPagina + 1;
    const fin = Math.min(this.paginaActual() * this.elementosPorPagina, total);
    return `Mostrando ${inicio}–${fin} de ${total} registros`;
  });

  onBuscar(valor: string): void {
    this.busqueda.set(valor);
    this.paginaActual.set(1);
  }

  cambiarPagina(delta: number): void {
    const nueva = this.paginaActual() + delta;
    if (nueva >= 1 && nueva <= this.totalPaginas()) {
      this.paginaActual.set(nueva);
    }
  }

  getNombreDia(fechaIso: string): string {
    return obtenerNombreDiaSemana(fechaIso);
  }

  getFechaVisual(fechaIso: string): string {
    return formatearFechaVisual(fechaIso);
  }
}

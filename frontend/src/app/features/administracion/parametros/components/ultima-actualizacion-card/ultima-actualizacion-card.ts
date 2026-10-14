import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

@Component({
  selector: 'app-ultima-actualizacion-card',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './ultima-actualizacion-card.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class UltimaActualizacionCard {
  readonly actualizadoEn = input<string | null | undefined>();
  readonly usuario = input<string | null | undefined>(null);

  readonly fechaFormateada = computed(() => {
    const raw = this.actualizadoEn();
    if (!raw) return 'No registrada';
    try {
      const d = new Date(raw);
      if (isNaN(d.getTime())) return raw;
      
      const dia = d.getDate();
      const meses = [
        'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
        'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'
      ];
      const mes = meses[d.getMonth()];
      const anio = d.getFullYear();
      const horas = String(d.getHours()).padStart(2, '0');
      const minutos = String(d.getMinutes()).padStart(2, '0');

      return `${dia} de ${mes} de ${anio} - ${horas}:${minutos}`;
    } catch {
      return raw;
    }
  });
}

import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Movimiento, MovimientoFiltros } from '../../movimientos/models/movimiento.model';
import { MovimientosService } from '../../movimientos/services/movimientos.service';

@Injectable({
  providedIn: 'root',
})
export class KardexService {
  private readonly movimientosService = inject(MovimientosService);

  getKardex(filtros: MovimientoFiltros): Observable<Movimiento[]> {
    return this.movimientosService.getMovimientos(filtros);
  }
}

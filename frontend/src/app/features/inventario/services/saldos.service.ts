import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Almacen } from '../../../shared/models/almacen.model';
import { StockResponse } from '../../../shared/models/stock.model';
import { SaldosInventarioService } from './saldos-inventario.service';

/**
 * @deprecated Use SaldosInventarioService instead.
 * Servicio mantenido para compatibilidad con módulos existentes.
 */
@Injectable({ providedIn: 'root' })
export class SaldosService {
  private readonly saldosInventarioService = inject(SaldosInventarioService);

  getSaldos(articuloId?: number | null, almacenId?: number | null): Observable<StockResponse[]> {
    return this.saldosInventarioService.getSaldos(articuloId, almacenId) as Observable<StockResponse[]>;
  }

  getAlmacenes(): Observable<Almacen[]> {
    return this.saldosInventarioService.getAlmacenes();
  }
}

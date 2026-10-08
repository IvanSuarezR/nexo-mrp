import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { AlmacenesService } from '../../../core/services/almacenes.service';
import { Almacen } from '../../../shared/models/almacen.model';
import { StockResponse } from '../models/stock.model';

@Injectable({ providedIn: 'root' })
export class SaldosService {
  private readonly http = inject(HttpClient);
  private readonly almacenesService = inject(AlmacenesService);
  private readonly apiUrl = environment.apiUrl;

  /**
   * Consulta saldos de inventario con filtros opcionales.
   * GET /api/saldos?articuloId={}&almacenId={}
   * Permiso: PERMISO_INVENTARIO_CONSULTAR
   */
  getSaldos(articuloId?: number | null, almacenId?: number | null): Observable<StockResponse[]> {
    let params = new HttpParams();
    if (articuloId != null) {
      params = params.set('articuloId', articuloId.toString());
    }
    if (almacenId != null) {
      params = params.set('almacenId', almacenId.toString());
    }
    return this.http.get<StockResponse[]>(`${this.apiUrl}/api/saldos`, { params });
  }

  /**
   * Lista todos los almacenes para poblar el selector de filtro.
   * GET /api/almacenes
   * Permiso: PERMISO_ALMACENES_CONSULTAR
   */
  getAlmacenes(): Observable<Almacen[]> {
    return this.almacenesService.getAlmacenes();
  }
}

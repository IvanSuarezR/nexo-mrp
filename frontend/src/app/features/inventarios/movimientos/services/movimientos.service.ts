import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../../environments/environment';
import {
  CreateMovimientoDto,
  Movimiento,
  MovimientoFiltros,
  StockResponse,
} from '../models/movimiento.model';

@Injectable({ providedIn: 'root' })
export class MovimientosService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/movimientos`;

  /**
   * Obtiene la lista histórica de movimientos de inventario (Kardex).
   * GET /api/movimientos?articuloId={}&almacenId={}&desde={}&hasta={}
   */
  getMovimientos(filtros?: MovimientoFiltros): Observable<Movimiento[]> {
    let params = new HttpParams();

    if (filtros?.articuloId != null) {
      params = params.set('articuloId', filtros.articuloId.toString());
    }
    if (filtros?.almacenId != null) {
      params = params.set('almacenId', filtros.almacenId.toString());
    }
    if (filtros?.desde) {
      // Si la fecha viene como YYYY-MM-DD, convertir a ISO Instant inicio de día
      const isoDesde = filtros.desde.includes('T')
        ? filtros.desde
        : `${filtros.desde}T00:00:00Z`;
      params = params.set('desde', isoDesde);
    }
    if (filtros?.hasta) {
      // Si la fecha viene como YYYY-MM-DD, convertir a ISO Instant fin de día
      const isoHasta = filtros.hasta.includes('T')
        ? filtros.hasta
        : `${filtros.hasta}T23:59:59Z`;
      params = params.set('hasta', isoHasta);
    }

    return this.http.get<Movimiento[]>(this.baseUrl, { params });
  }

  /**
   * Consulta saldos y existencias de stock disponibles.
   * GET /api/saldos?articuloId={}&almacenId={}
   */
  getSaldos(articuloId?: number, almacenId?: number): Observable<StockResponse[]> {
    let params = new HttpParams();
    if (articuloId != null) {
      params = params.set('articuloId', articuloId.toString());
    }
    if (almacenId != null) {
      params = params.set('almacenId', almacenId.toString());
    }
    return this.http.get<StockResponse[]>(`${environment.apiUrl}/api/saldos`, { params });
  }

  /**
   * Registra un nuevo movimiento de inventario de forma transaccional.
   * POST /api/movimientos
   */
  registrarMovimiento(dto: CreateMovimientoDto): Observable<Movimiento> {
    const payload = {
      idArticulo: Number(dto.idArticulo),
      idAlmacen: Number(dto.idAlmacen),
      idUbicacion: dto.idUbicacion != null ? Number(dto.idUbicacion) : null,
      tipo: dto.tipo,
      cantidad: Math.abs(Number(dto.cantidad)),
      motivo: dto.motivo ? dto.motivo.trim() : '',
    };

    return this.http.post<Movimiento>(this.baseUrl, payload);
  }
}

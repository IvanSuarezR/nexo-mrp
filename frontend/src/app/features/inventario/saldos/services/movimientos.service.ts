import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import {
  CreateMovimientoDto,
  Movimiento,
  MovimientoFiltros,
} from '@shared/models/movimiento.model';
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
      idLote: dto.idLote != null ? Number(dto.idLote) : null,
      subtipo: dto.subtipo || 'ORDINARIO',
    };

    return this.http.post<Movimiento>(this.baseUrl, payload);
  }
}

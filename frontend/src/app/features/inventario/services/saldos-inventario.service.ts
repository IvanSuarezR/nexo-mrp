import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { Almacen } from '../../../shared/models/almacen.model';
import { ArticuloResponse } from '../../../shared/models/articulo.models';
import { UbicacionResponse } from '../../ubicaciones/models/ubicacion.model';
import { SaldoInventario } from '../models/saldos-inventario.model';

@Injectable({ providedIn: 'root' })
export class SaldosInventarioService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = environment.apiUrl;

  /**
   * Consulta saldos de inventario con filtros opcionales.
   * GET /api/saldos?articuloId={}&almacenId={}
   * Permiso: INVENTARIO_CONSULTAR
   */
  getSaldos(articuloId?: number | null, almacenId?: number | null): Observable<SaldoInventario[]> {
    let params = new HttpParams();
    if (articuloId != null) {
      params = params.set('articuloId', articuloId.toString());
    }
    if (almacenId != null) {
      params = params.set('almacenId', almacenId.toString());
    }
    return this.http.get<SaldoInventario[]>(`${this.apiUrl}/api/saldos`, { params });
  }

  /**
   * Obtiene la lista de almacenes activos.
   * GET /api/almacenes
   * Permiso: ALMACENES_CONSULTAR
   */
  getAlmacenes(): Observable<Almacen[]> {
    return this.http.get<Almacen[]>(`${this.apiUrl}/api/almacenes`);
  }

  /**
   * Obtiene las ubicaciones asociadas a un almacén específico.
   * GET /api/almacenes/{almacenId}/ubicaciones
   * Permiso: ALMACENES_CONSULTAR
   */
  getUbicaciones(almacenId: number): Observable<UbicacionResponse[]> {
    return this.http.get<UbicacionResponse[]>(`${this.apiUrl}/api/almacenes/${almacenId}/ubicaciones`);
  }

  /**
   * Obtiene la lista de artículos activos para el selector de movimientos.
   * GET /api/articulos
   * Permiso: ARTICULOS_CONSULTAR
   */
  getArticulos(): Observable<ArticuloResponse[]> {
    return this.http.get<ArticuloResponse[]>(`${this.apiUrl}/api/articulos`);
  }
}

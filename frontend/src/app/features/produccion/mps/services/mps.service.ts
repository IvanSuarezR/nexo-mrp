import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { ArticuloResponse } from '@shared/models/articulo.models';
import {
  AtpResponse,
  ConsolidacionResponse,
  ConsolidarRequest,
  MpsFiltros,
  MpsRequest,
  MpsResponse,
} from '../models/mps.models';

/**
 * Acceso HTTP al Plan Maestro de Producción (HU-17) y al ATP (HU-18).
 *
 * Nota de arquitectura: el selector de artículos usa `getArticulos` de este mismo servicio
 * (patrón ya empleado por `MrpService`). No se importa `ArticulosService` de la feature
 * `catalogo` porque la regla de fronteras lo prohíbe.
 */
@Injectable({ providedIn: 'root' })
export class MpsService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/mps`;
  private readonly articulosUrl = `${environment.apiUrl}/api/articulos`;

  /**
   * Lista las filas del MPS con filtros opcionales.
   * GET /api/mps?idArticulo=&anio=&semanaDesde=&semanaHasta=
   */
  getMps(filtros?: MpsFiltros): Observable<MpsResponse[]> {
    let params = new HttpParams();

    if (filtros?.idArticulo != null) {
      params = params.set('idArticulo', String(filtros.idArticulo));
    }
    if (filtros?.anio != null) {
      params = params.set('anio', String(filtros.anio));
    }
    if (filtros?.semanaDesde != null) {
      params = params.set('semanaDesde', String(filtros.semanaDesde));
    }
    if (filtros?.semanaHasta != null) {
      params = params.set('semanaHasta', String(filtros.semanaHasta));
    }

    return this.http.get<MpsResponse[]>(this.baseUrl, { params });
  }

  /**
   * Obtiene una fila del MPS por su identificador.
   * GET /api/mps/{id}
   */
  getMpsById(id: number): Observable<MpsResponse> {
    return this.http.get<MpsResponse>(`${this.baseUrl}/${id}`);
  }

  /**
   * Registra una fila del MPS.
   * POST /api/mps
   */
  crearMps(request: MpsRequest): Observable<MpsResponse> {
    return this.http.post<MpsResponse>(this.baseUrl, request);
  }

  /**
   * Actualiza una fila del MPS.
   * PUT /api/mps/{id}
   */
  actualizarMps(id: number, request: MpsRequest): Observable<MpsResponse> {
    return this.http.put<MpsResponse>(`${this.baseUrl}/${id}`, request);
  }

  /**
   * Elimina una fila del MPS.
   * DELETE /api/mps/{id}
   */
  eliminarMps(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }

  /**
   * Consolida los pedidos firmes de clientes como demanda del MPS.
   * POST /api/mps/consolidar
   */
  consolidar(request: ConsolidarRequest): Observable<ConsolidacionResponse> {
    return this.http.post<ConsolidacionResponse>(`${this.baseUrl}/consolidar`, request);
  }

  /**
   * Disponible para prometer (ATP) de un producto terminado.
   * GET /api/mps/atp?idArticulo=&anio=&semanaDesde=&semanaHasta=
   */
  getAtp(
    idArticulo: number,
    filtros?: { anio?: number; semanaDesde?: number; semanaHasta?: number },
  ): Observable<AtpResponse> {
    let params = new HttpParams().set('idArticulo', String(idArticulo));
    if (filtros?.anio != null) {
      params = params.set('anio', String(filtros.anio));
    }
    if (filtros?.semanaDesde != null) {
      params = params.set('semanaDesde', String(filtros.semanaDesde));
    }
    if (filtros?.semanaHasta != null) {
      params = params.set('semanaHasta', String(filtros.semanaHasta));
    }
    return this.http.get<AtpResponse>(`${this.baseUrl}/atp`, { params });
  }

  /**
   * Catálogo de productos terminados activos para los selectores del MPS/ATP.
   * GET /api/articulos?tipo=PRODUCTO_TERMINADO&q={q}
   */
  getArticulos(filtros?: { tipo?: string; q?: string }): Observable<ArticuloResponse[]> {
    let params = new HttpParams().set('tipo', filtros?.tipo ?? 'PRODUCTO_TERMINADO');
    if (filtros?.q && filtros.q.trim()) {
      params = params.set('q', filtros.q.trim());
    }
    return this.http.get<ArticuloResponse[]>(this.articulosUrl, { params });
  }
}

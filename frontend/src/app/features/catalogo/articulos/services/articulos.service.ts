import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import {
  ArticuloFiltros,
  ArticuloResponse,
  ClasificacionAbc,
  CreateArticuloRequest,
  UpdateArticuloRequest,
} from '@shared/models/articulo.models';
import {
  ParametroPlanificacionResponse,
  UpdateParametroPlanificacionRequest,
} from '@shared/models/planificacion.model';

@Injectable({ providedIn: 'root' })
export class ArticulosService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/articulos`;

  /**
   * Obtiene la lista completa o filtrada de artículos desde el backend.
   * GET /api/articulos?q={q}&tipo={tipo}&clase={clase}
   */
  getArticulos(filtros?: ArticuloFiltros): Observable<ArticuloResponse[]> {
    let params = new HttpParams();

    if (filtros?.q && filtros.q.trim()) {
      params = params.set('q', filtros.q.trim());
    }
    if (filtros?.tipo) {
      params = params.set('tipo', filtros.tipo);
    }
    if (filtros?.clase) {
      params = params.set('clase', filtros.clase);
    }

    return this.http.get<ArticuloResponse[]>(this.baseUrl, { params });
  }

  /**
   * Obtiene un artículo por su identificador primario.
   * GET /api/articulos/{id}
   */
  getArticuloById(id: number): Observable<ArticuloResponse> {
    return this.http.get<ArticuloResponse>(`${this.baseUrl}/${id}`);
  }

  /**
   * Registra un nuevo artículo en el catálogo maestro.
   * POST /api/articulos
   */
  createArticulo(request: CreateArticuloRequest): Observable<ArticuloResponse> {
    return this.http.post<ArticuloResponse>(this.baseUrl, request);
  }

  /**
   * Actualiza los datos de un artículo existente.
   * PUT /api/articulos/{id}
   */
  updateArticulo(id: number, request: UpdateArticuloRequest): Observable<ArticuloResponse> {
    return this.http.put<ArticuloResponse>(`${this.baseUrl}/${id}`, request);
  }

  /**
   * Desactiva un artículo (borrado lógico).
   * DELETE /api/articulos/{id}
   */
  disableArticulo(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }

  /**
   * Recalcula la clasificación ABC de todos los artículos activos (regla 80/15/5).
   * POST /api/articulos/calcular-abc
   */
  calcularAbc(): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/calcular-abc`, {});
  }

  /**
   * Ajusta manualmente la clase ABC de un artículo (fija abcManual = true).
   * PUT /api/articulos/{id}/clase-abc
   */
  updateClaseAbc(id: number, clase: ClasificacionAbc): Observable<ArticuloResponse> {
    return this.http.put<ArticuloResponse>(`${this.baseUrl}/${id}/clase-abc`, { clase });
  }

  /**
   * Obtiene los parámetros de planificación de un artículo.
   * GET /api/articulos/{id}/parametros-planificacion
   */
  getParametrosPlanificacion(id: number): Observable<ParametroPlanificacionResponse> {
    return this.http.get<ParametroPlanificacionResponse>(
      `${this.baseUrl}/${id}/parametros-planificacion`,
    );
  }

  /**
   * Actualiza (o crea) los parámetros de planificación de un artículo.
   * PUT /api/articulos/{id}/parametros-planificacion
   */
  updateParametrosPlanificacion(
    id: number,
    request: UpdateParametroPlanificacionRequest,
  ): Observable<ParametroPlanificacionResponse> {
    return this.http.put<ParametroPlanificacionResponse>(
      `${this.baseUrl}/${id}/parametros-planificacion`,
      request,
    );
  }

  /**
   * Reactiva un artículo previamente desactivado.
   * PUT /api/articulos/{id}/activar
   */
  activateArticulo(id: number): Observable<ArticuloResponse> {
    return this.http.put<ArticuloResponse>(`${this.baseUrl}/${id}/activar`, {});
  }

  /**
   * Activa el seguimiento por lotes para un artículo histórico con stock existente (HU-14).
   * POST /api/inventario/articulos/{id}/activar-lotes
   */
  activarSeguimientoLotes(id: number): Observable<ArticuloResponse> {
    return this.http.post<ArticuloResponse>(
      `${environment.apiUrl}/api/inventario/articulos/${id}/activar-lotes`,
      {},
    );
  }

  /**
   * Obtiene la estructura multinivel (explosión) de un artículo.
   * GET /api/articulos/{id}/explosion
   */
  getExplosion(id: number): Observable<any> {
    return this.http.get<any>(`${this.baseUrl}/${id}/explosion`);
  }

  /**
   * Obtiene la implosión (dónde se usa) de un componente.
   * GET /api/articulos/{id}/implosion
   */
  getImplosion(id: number): Observable<any[]> {
    return this.http.get<any[]>(`${this.baseUrl}/${id}/implosion`);
  }
}


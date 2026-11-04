import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { ArticuloResponse } from '@shared/models/articulo.models';
import {
  ParametroPlanificacionResponse,
  UpdateParametroPlanificacionRequest,
} from '@shared/models/planificacion.model';
import {
  EjecutarMrpRequest,
  MensajeExcepcionResponse,
  MrpCorridaResponse,
  MrpMatrizFilaResponse,
  OrdenPlanificadaResponse,
  PeggingFilaResponse,
} from '../models/mrp.models';

@Injectable({ providedIn: 'root' })
export class MrpService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/mrp`;
  private readonly articulosUrl = `${environment.apiUrl}/api/articulos`;

  /**
   * Obtiene el historial de corridas MRP registradas.
   * GET /api/mrp/corridas
   */
  getCorridas(): Observable<MrpCorridaResponse[]> {
    return this.http.get<MrpCorridaResponse[]>(`${this.baseUrl}/corridas`);
  }

  /**
   * Obtiene el detalle de una corrida específica por su identificador.
   * GET /api/mrp/corridas/{id}
   */
  getCorridaById(id: number): Observable<MrpCorridaResponse> {
    return this.http.get<MrpCorridaResponse>(`${this.baseUrl}/corridas/${id}`);
  }

  /**
   * Ejecuta un nuevo cálculo determinista del MRP.
   * POST /api/mrp/ejecutar
   */
  ejecutarMrp(request: EjecutarMrpRequest): Observable<MrpCorridaResponse> {
    return this.http.post<MrpCorridaResponse>(`${this.baseUrl}/ejecutar`, request);
  }

  /**
   * Consulta la matriz APICS período a período de una corrida.
   * GET /api/mrp/corridas/{id}/matriz?articuloId=...
   */
  getMatriz(corridaId: number, articuloId?: number): Observable<MrpMatrizFilaResponse[]> {
    let params = new HttpParams();
    if (articuloId != null) {
      params = params.set('articuloId', articuloId.toString());
    }
    return this.http.get<MrpMatrizFilaResponse[]>(`${this.baseUrl}/corridas/${corridaId}/matriz`, {
      params,
    });
  }

  /**
   * Consulta las órdenes planificadas generadas en una corrida.
   * GET /api/mrp/corridas/{id}/ordenes?tipo=...&estado=...
   */
  getOrdenes(
    corridaId: number,
    tipo?: string,
    estado?: string
  ): Observable<OrdenPlanificadaResponse[]> {
    let params = new HttpParams();
    if (tipo) {
      params = params.set('tipo', tipo);
    }
    if (estado) {
      params = params.set('estado', estado);
    }
    return this.http.get<OrdenPlanificadaResponse[]>(`${this.baseUrl}/corridas/${corridaId}/ordenes`, {
      params,
    });
  }

  /** Libera una orden planificada, la cancela o la devuelve a planificada. */
  cambiarEstadoOrden(ordenId: number, estado: OrdenPlanificadaResponse['estado']): Observable<OrdenPlanificadaResponse> {
    return this.http.patch<OrdenPlanificadaResponse>(`${this.baseUrl}/ordenes/${ordenId}/estado`, { estado });
  }

  /**
   * Consulta las excepciones y alertas generadas en una corrida (ej. Lead Time Vencido).
   * GET /api/mrp/corridas/{id}/excepciones
   */
  getExcepciones(corridaId: number): Observable<MensajeExcepcionResponse[]> {
    return this.http.get<MensajeExcepcionResponse[]>(`${this.baseUrl}/corridas/${corridaId}/excepciones`);
  }

  /**
   * Rastreo de origen (pegging) de una corrida, opcionalmente filtrado por artículo.
   * GET /api/mrp/corridas/{id}/pegging?articuloId=...
   */
  getPegging(corridaId: number, articuloId?: number | null): Observable<PeggingFilaResponse[]> {
    let params = new HttpParams();
    if (articuloId != null) {
      params = params.set('articuloId', articuloId.toString());
    }
    return this.http.get<PeggingFilaResponse[]>(`${this.baseUrl}/corridas/${corridaId}/pegging`, {
      params,
    });
  }

  /**
   * Consulta los artículos maestros para gestión de políticas de lote.
   * GET /api/articulos
   */
  getArticulos(filtros?: { q?: string; tipo?: string }): Observable<ArticuloResponse[]> {
    let params = new HttpParams();
    if (filtros?.q?.trim()) {
      params = params.set('q', filtros.q.trim());
    }
    if (filtros?.tipo) {
      params = params.set('tipo', filtros.tipo);
    }
    return this.http.get<ArticuloResponse[]>(this.articulosUrl, { params });
  }

  /**
   * Consulta los parámetros de planificación y política de dimensionamiento de lote de un artículo.
   * GET /api/articulos/{id}/parametros-planificacion
   */
  getParametrosPlanificacion(articuloId: number): Observable<ParametroPlanificacionResponse> {
    return this.http.get<ParametroPlanificacionResponse>(
      `${this.articulosUrl}/${articuloId}/parametros-planificacion`
    );
  }

  /**
   * Actualiza la política de dimensionamiento de lote y parámetros de inventario.
   * PUT /api/articulos/{id}/parametros-planificacion
   */
  updateParametrosPlanificacion(
    articuloId: number,
    request: UpdateParametroPlanificacionRequest
  ): Observable<ParametroPlanificacionResponse> {
    return this.http.put<ParametroPlanificacionResponse>(
      `${this.articulosUrl}/${articuloId}/parametros-planificacion`,
      request
    );
  }
}

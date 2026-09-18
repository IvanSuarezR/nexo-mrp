import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import {
  CalendarioResponse,
  ConfiguracionResponse,
  CreateCalendarioRequest,
  UpdateCalendarioRequest,
  UpdateConfiguracionRequest,
} from '../models/configuracion.model';

@Injectable({ providedIn: 'root' })
export class ConfiguracionService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/configuracion`;

  /** GET /api/configuracion */
  getConfiguracion(): Observable<ConfiguracionResponse> {
    return this.http.get<ConfiguracionResponse>(this.baseUrl);
  }

  /** PUT /api/configuracion */
  updateConfiguracion(request: UpdateConfiguracionRequest): Observable<ConfiguracionResponse> {
    return this.http.put<ConfiguracionResponse>(this.baseUrl, request);
  }

  /** GET /api/configuracion/calendario?desde=&hasta= */
  getCalendario(desde?: string, hasta?: string): Observable<CalendarioResponse[]> {
    let params = new HttpParams();
    if (desde) {
      params = params.set('desde', desde);
    }
    if (hasta) {
      params = params.set('hasta', hasta);
    }
    return this.http.get<CalendarioResponse[]>(`${this.baseUrl}/calendario`, { params });
  }

  /** POST /api/configuracion/calendario */
  createCalendario(request: CreateCalendarioRequest): Observable<CalendarioResponse> {
    return this.http.post<CalendarioResponse>(`${this.baseUrl}/calendario`, request);
  }

  /** PUT /api/configuracion/calendario/{id} */
  updateCalendario(id: number, request: UpdateCalendarioRequest): Observable<CalendarioResponse> {
    return this.http.put<CalendarioResponse>(`${this.baseUrl}/calendario/${id}`, request);
  }

  /** DELETE /api/configuracion/calendario/{id} */
  deleteCalendario(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/calendario/${id}`);
  }
}

import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import {
  CalendarioResponse,
  CreateCalendarioRequest,
  UpdateCalendarioRequest,
} from '../models/calendario-fabrica.model';

@Injectable({ providedIn: 'root' })
export class CalendarioFabricaService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/configuracion/calendario`;

  /**
   * Obtiene los días del calendario en un rango determinado.
   * Endpoint: GET /api/configuracion/calendario?desde=&hasta=
   * Permiso: PARAMETROS_SISTEMA_CONSULTAR
   */
  getCalendario(desde?: string, hasta?: string): Observable<CalendarioResponse[]> {
    let params = new HttpParams();
    if (desde) {
      params = params.set('desde', desde);
    }
    if (hasta) {
      params = params.set('hasta', hasta);
    }
    return this.http.get<CalendarioResponse[]>(this.baseUrl, { params });
  }

  /**
   * Días que trabaja la empresa por semana, los que eligió al registrarse; null si no los indicó.
   * Endpoint: GET /api/configuracion/calendario/semana-laboral
   */
  getSemanaLaboral(): Observable<{ diasLaborables: number | null }> {
    return this.http.get<{ diasLaborables: number | null }>(`${this.baseUrl}/semana-laboral`);
  }

  /**
   * Registra un nuevo día en el calendario de fábrica.
   * Endpoint: POST /api/configuracion/calendario
   * Permiso: PARAMETROS_SISTEMA_CREAR
   */
  createDia(request: CreateCalendarioRequest): Observable<CalendarioResponse> {
    return this.http.post<CalendarioResponse>(this.baseUrl, request);
  }

  /**
   * Actualiza el estado laborable y motivo de un día existente.
   * Endpoint: PUT /api/configuracion/calendario/{id}
   * Permiso: PARAMETROS_SISTEMA_EDITAR
   */
  updateDia(id: number, request: UpdateCalendarioRequest): Observable<CalendarioResponse> {
    return this.http.put<CalendarioResponse>(`${this.baseUrl}/${id}`, request);
  }

  /**
   * Elimina un registro del calendario de fábrica.
   * Endpoint: DELETE /api/configuracion/calendario/{id}
   * Permiso: PARAMETROS_SISTEMA_EDITAR
   */
  deleteDia(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}

import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import {
  ConfiguracionResponse,
  UpdateConfiguracionRequest,
} from '../models/configuracion.model';

@Injectable({ providedIn: 'root' })
export class ConfiguracionService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/configuracion`;

  /**
   * Obtiene la configuración general del sistema.
   * Endpoint: GET /api/configuracion
   * Requiere permiso: PARAMETROS_SISTEMA_CONSULTAR
   */
  getConfiguracion(): Observable<ConfiguracionResponse> {
    return this.http.get<ConfiguracionResponse>(this.baseUrl);
  }

  /**
   * Actualiza los parámetros generales del sistema.
   * Endpoint: PUT /api/configuracion
   * Requiere permiso: PARAMETROS_SISTEMA_EDITAR
   */
  updateConfiguracion(request: UpdateConfiguracionRequest): Observable<ConfiguracionResponse> {
    return this.http.put<ConfiguracionResponse>(this.baseUrl, request);
  }
}

import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { UnidadMedidaResponse } from '../models/unidad-medida.model';

@Injectable({ providedIn: 'root' })
export class UnidadesMedidaService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/unidades-medida`;

  /**
   * Lista las unidades de medida del sistema.
   * GET /api/unidades-medida
   */
  getUnidadesMedida(): Observable<UnidadMedidaResponse[]> {
    return this.http.get<UnidadMedidaResponse[]>(this.baseUrl);
  }

  /**
   * Crea una nueva unidad de medida.
   * POST /api/unidades-medida
   */
  createUnidadMedida(request: { nombre: string; simbolo: string }): Observable<UnidadMedidaResponse> {
    return this.http.post<UnidadMedidaResponse>(this.baseUrl, request);
  }
}

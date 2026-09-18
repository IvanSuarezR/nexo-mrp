import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { UnidadMedidaResponse } from '../../../shared/models/unidad-medida.model';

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
}

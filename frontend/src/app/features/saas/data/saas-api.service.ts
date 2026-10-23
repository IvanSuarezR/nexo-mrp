import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { LoginResponse } from '@core/auth/auth.models';
import {
  MiSuscripcionResponse,
  PlanSuscripcionResponse,
  RegistroEmpresaRequest,
} from './saas.models';

@Injectable({ providedIn: 'root' })
export class SaasApiService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/api/saas`;

  /** GET /api/saas/planes (público, sin token) */
  getPlanes(): Observable<PlanSuscripcionResponse[]> {
    return this.http.get<PlanSuscripcionResponse[]>(`${this.base}/planes`);
  }

  /** POST /api/saas/registro (público) → devuelve el mismo tipo que /login */
  registrarEmpresa(request: RegistroEmpresaRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${this.base}/registro`, request);
  }

  /** GET /api/saas/mi-suscripcion (autenticado, rol ADMINISTRADOR) */
  getMiSuscripcion(): Observable<MiSuscripcionResponse> {
    return this.http.get<MiSuscripcionResponse>(`${this.base}/mi-suscripcion`);
  }
}

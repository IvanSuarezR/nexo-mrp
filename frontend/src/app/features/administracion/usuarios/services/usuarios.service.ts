import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import {
  CreateUsuarioRequest,
  UpdateUsuarioRequest,
  UsuarioResponse,
} from '@shared/models/usuario.model';
import { SuscripcionResumenResponse } from '@shared/models/suscripcion-resumen.model';

@Injectable({ providedIn: 'root' })
export class UsuariosService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/users`;

  /** GET /api/saas/mi-suscripcion — cuotas del tenant */
  getSuscripcion(): Observable<SuscripcionResumenResponse> {
    return this.http.get<SuscripcionResumenResponse>(`${environment.apiUrl}/api/saas/mi-suscripcion`);
  }

  /** GET /api/users */
  getUsuarios(): Observable<UsuarioResponse[]> {
    return this.http.get<UsuarioResponse[]>(this.baseUrl);
  }

  /** GET /api/users/{id} */
  getUsuarioById(id: number): Observable<UsuarioResponse> {
    return this.http.get<UsuarioResponse>(`${this.baseUrl}/${id}`);
  }

  /** POST /api/users */
  createUsuario(request: CreateUsuarioRequest): Observable<UsuarioResponse> {
    return this.http.post<UsuarioResponse>(this.baseUrl, request);
  }

  /** PUT /api/users/{id} */
  updateUsuario(id: number, request: UpdateUsuarioRequest): Observable<UsuarioResponse> {
    return this.http.put<UsuarioResponse>(`${this.baseUrl}/${id}`, request);
  }

  /** POST /api/users/{id}/enlace-recuperacion — enlace de un solo uso para una contraseña nueva. */
  enlaceRecuperacion(id: number): Observable<{ enlace: string; venceEn: string }> {
    return this.http.post<{ enlace: string; venceEn: string }>(`${this.baseUrl}/${id}/enlace-recuperacion`, null);
  }

  updateRoles(id: number, rolIds: number[]): Observable<UsuarioResponse> {
    return this.http.put<UsuarioResponse>(`${this.baseUrl}/${id}/roles`, { rolIds });
  }

  /** DELETE /api/users/{id} — desactivación lógica */
  disableUsuario(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}

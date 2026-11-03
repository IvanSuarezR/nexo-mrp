import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { PermisoResponse, RolResponse, UpsertRolRequest } from '../models/rol.model';

@Injectable({ providedIn: 'root' })
export class RolesService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/roles`;

  getRoles(): Observable<RolResponse[]> {
    return this.http.get<RolResponse[]>(this.baseUrl);
  }

  getPermissions(): Observable<PermisoResponse[]> {
    return this.http.get<PermisoResponse[]>(`${this.baseUrl}/permisos`);
  }

  createRole(request: UpsertRolRequest): Observable<RolResponse> {
    return this.http.post<RolResponse>(this.baseUrl, request);
  }

  updateRole(id: number, request: UpsertRolRequest): Observable<RolResponse> {
    return this.http.put<RolResponse>(`${this.baseUrl}/${id}`, request);
  }

  deleteRole(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}

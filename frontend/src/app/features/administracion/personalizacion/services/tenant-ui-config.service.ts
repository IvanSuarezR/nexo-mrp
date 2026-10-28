import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { TenantUiConfig } from '@core/theme/tenant-ui-config.model';

export type TenantUiConfigUpdate = Omit<
  TenantUiConfig,
  'logoDisponible' | 'logoUrl' | 'actualizadoEn' | 'actualizadoPor'
>;

@Injectable({ providedIn: 'root' })
export class TenantUiConfigService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/tenant/ui-config`;

  get(): Observable<TenantUiConfig> {
    return this.http.get<TenantUiConfig>(this.baseUrl);
  }

  update(request: TenantUiConfigUpdate): Observable<TenantUiConfig> {
    return this.http.put<TenantUiConfig>(this.baseUrl, request);
  }

  uploadLogo(file: File): Observable<TenantUiConfig> {
    const body = new FormData();
    body.append('file', file);
    return this.http.post<TenantUiConfig>(`${this.baseUrl}/logo`, body);
  }

  resetLogo(): Observable<TenantUiConfig> {
    return this.http.delete<TenantUiConfig>(`${this.baseUrl}/logo`);
  }

  reset(): Observable<TenantUiConfig> {
    return this.http.post<TenantUiConfig>(`${this.baseUrl}/reset`, {});
  }
}
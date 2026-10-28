import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { LoginResponse } from '@core/auth/auth.models';
import {
  CrearPaymentIntentRequest,
  CambiarEstadoTenantRequest,
  CuestionarioOnboardingResponse,
  FiltroReportePlataforma,
  InfoPagoQrResponse,
  MiSuscripcionResponse,
  PaymentIntentResponse,
  PlanSuscripcionResponse,
  RegistroEmpresaRequest,
  ReportePlataformaResponse,
  StripeConfigResponse,
  TenantResumenDto,
  UpgradePlanRequest,
} from './saas.models';

export type { RegistroEmpresaRequest } from './saas.models';

@Injectable({ providedIn: 'root' })
export class SaasApiService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/api/saas`;

  /** GET /api/saas/planes (público, sin token) */
  getPlanes(): Observable<PlanSuscripcionResponse[]> {
    return this.http.get<PlanSuscripcionResponse[]>(`${this.base}/planes`);
  }

  /** POST /api/saas/registro (público) → devuelve el mismo tipo que /login */
  registrarEmpresa(req: RegistroEmpresaRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${this.base}/registro`, req);
  }

  /** GET /api/saas/mi-suscripcion (autenticado, rol ADMINISTRADOR) */
  getMiSuscripcion(): Observable<MiSuscripcionResponse> {
    return this.http.get<MiSuscripcionResponse>(`${this.base}/mi-suscripcion`);
  }

  /** GET /api/saas/mi-onboarding (autenticado, rol ADMINISTRADOR) */
  getMiOnboarding(): Observable<CuestionarioOnboardingResponse | null> {
    return this.http.get<CuestionarioOnboardingResponse | null>(`${this.base}/mi-onboarding`);
  }

  crearPaymentIntent(request: CrearPaymentIntentRequest): Observable<PaymentIntentResponse> {
    return this.http.post<PaymentIntentResponse>(`${this.base}/pagos/crear-intent`, request);
  }

  /** GET /api/saas/pagos/config (público): configuración pública de Stripe. */
  getStripeConfig(): Observable<StripeConfigResponse> {
    return this.http.get<StripeConfigResponse>(`${this.base}/pagos/config`);
  }

  /** GET /api/saas/pagos/info-qr (público): datos bancarios, glosa y payload del QR. */
  getInfoQr(planId: number, periodo: string, nit?: string): Observable<InfoPagoQrResponse> {
    let params = new HttpParams().set('planId', planId).set('periodo', periodo);
    if (nit) params = params.set('nit', nit);
    return this.http.get<InfoPagoQrResponse>(`${this.base}/pagos/info-qr`, { params });
  }

  actualizarPlan(request: UpgradePlanRequest): Observable<MiSuscripcionResponse> {
    return this.http.post<MiSuscripcionResponse>(`${this.base}/upgrade`, request);
  }

  getTenantsSuperAdmin(): Observable<TenantResumenDto[]> {
    return this.http.get<TenantResumenDto[]>(`${this.base}/superadmin/tenants`);
  }

  cambiarEstadoTenant(
    idEmpresa: number,
    estado: CambiarEstadoTenantRequest['nuevoEstado'],
    motivo: string,
  ): Observable<void> {
    return this.http.patch<void>(`${this.base}/superadmin/tenants/${idEmpresa}/estado`, {
      nuevoEstado: estado,
      motivo,
    } satisfies CambiarEstadoTenantRequest);
  }

  aprobarPago(idEmpresa: number): Observable<void> {
    return this.http.patch<void>(`${this.base}/superadmin/tenants/${idEmpresa}/aprobar-pago`, null);
  }

  rechazarPago(idEmpresa: number, motivo: string): Observable<void> {
    return this.http.patch<void>(`${this.base}/superadmin/tenants/${idEmpresa}/rechazar-pago`, {
      motivo,
    });
  }

  getReportePlataforma(filtros: FiltroReportePlataforma): Observable<ReportePlataformaResponse> {
    return this.http.get<ReportePlataformaResponse>(`${this.base}/superadmin/reporte`, {
      params: this.paramsReporte(filtros),
    });
  }

  exportarReportePlataforma(formato: 'xlsx' | 'pdf', filtros: FiltroReportePlataforma): Observable<Blob> {
    return this.http.get(`${this.base}/superadmin/reporte/export`, {
      params: this.paramsReporte(filtros).set('formato', formato),
      responseType: 'blob',
    });
  }

  private paramsReporte(filtros: FiltroReportePlataforma): HttpParams {
    let params = new HttpParams();
    for (const [clave, valor] of Object.entries(filtros)) {
      if (valor) params = params.set(clave, valor);
    }
    return params;
  }
}

import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { LoginResponse } from '@core/auth/auth.models';
import {
  CajaNegraBitacora,
  FiltroBitacora,
  PaginaBitacora,
  PaseBitacora,
  VerificacionBitacora,
} from '@shared/models/bitacora.models';
import {
  AjustesPlataforma,
  AjustesResponse,
  CrearEmpresaRequest,
  EditarEmpresaRequest,
  GuardarMiembroRequest,
  GuardarPlanRequest,
  ModuloPlan,
  MovimientoPago,
  PlanAdmin,
  PlataformaPublica,
  RolEmpresa,
  CrearPaymentIntentRequest,
  CambiarEstadoTenantRequest,
  CuestionarioOnboardingResponse,
  EnlaceRecuperacionDto,
  FiltroReportePlataforma,
  InfoPagoQrResponse,
  MiembroEmpresaDto,
  MiSuscripcionResponse,
  ModificarSuscripcionRequest,
  PaymentIntentResponse,
  PlanSuscripcionResponse,
  RegistroEmpresaRequest,
  ReportePlataformaResponse,
  StripeConfigResponse,
  TenantDetalleDto,
  TenantResumenDto,
  UpgradePlanRequest,
} from './saas.models';

export type { RegistroEmpresaRequest } from './saas.models';

@Injectable({ providedIn: 'root' })
export class SaasApiService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/api/saas`;

  /** Aviso de la plataforma, registro abierto y correo de soporte (público). */
  getPlataforma(): Observable<PlataformaPublica> {
    return this.http.get<PlataformaPublica>(`${this.base}/plataforma`);
  }

  getPlanesAdmin(): Observable<PlanAdmin[]> {
    return this.http.get<PlanAdmin[]>(`${this.base}/superadmin/planes`);
  }

  getModulosPlan(): Observable<ModuloPlan[]> {
    return this.http.get<ModuloPlan[]>(`${this.base}/superadmin/planes/modulos`);
  }

  crearPlan(plan: GuardarPlanRequest): Observable<PlanAdmin> {
    return this.http.post<PlanAdmin>(`${this.base}/superadmin/planes`, plan);
  }

  actualizarPlanAdmin(id: number, plan: GuardarPlanRequest): Observable<PlanAdmin> {
    return this.http.put<PlanAdmin>(`${this.base}/superadmin/planes/${id}`, plan);
  }

  getAjustesPlataforma(): Observable<AjustesResponse> {
    return this.http.get<AjustesResponse>(`${this.base}/superadmin/ajustes`);
  }

  guardarAjustesPlataforma(ajustes: AjustesPlataforma): Observable<AjustesResponse> {
    return this.http.put<AjustesResponse>(`${this.base}/superadmin/ajustes`, ajustes);
  }

  getPagosPlataforma(): Observable<MovimientoPago[]> {
    return this.http.get<MovimientoPago[]>(`${this.base}/superadmin/pagos`);
  }

  crearEmpresa(datos: CrearEmpresaRequest): Observable<TenantDetalleDto> {
    return this.http.post<TenantDetalleDto>(`${this.base}/superadmin/empresas`, datos);
  }

  editarEmpresa(idEmpresa: number, datos: EditarEmpresaRequest): Observable<TenantDetalleDto> {
    return this.http.put<TenantDetalleDto>(`${this.base}/superadmin/empresas/${idEmpresa}`, datos);
  }

  getRolesEmpresa(idEmpresa: number): Observable<RolEmpresa[]> {
    return this.http.get<RolEmpresa[]>(`${this.base}/superadmin/tenants/${idEmpresa}/roles`);
  }

  crearMiembro(idEmpresa: number, datos: GuardarMiembroRequest): Observable<MiembroEmpresaDto> {
    return this.http.post<MiembroEmpresaDto>(`${this.base}/superadmin/tenants/${idEmpresa}/miembros`, datos);
  }

  actualizarMiembro(idEmpresa: number, idUsuario: number, datos: GuardarMiembroRequest): Observable<MiembroEmpresaDto> {
    return this.http.put<MiembroEmpresaDto>(`${this.base}/superadmin/tenants/${idEmpresa}/miembros/${idUsuario}`, datos);
  }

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

  getTenantDetalle(idEmpresa: number): Observable<TenantDetalleDto> {
    return this.http.get<TenantDetalleDto>(`${this.base}/superadmin/tenants/${idEmpresa}`);
  }

  modificarSuscripcion(idEmpresa: number, request: ModificarSuscripcionRequest): Observable<TenantDetalleDto> {
    return this.http.put<TenantDetalleDto>(`${this.base}/superadmin/tenants/${idEmpresa}/suscripcion`, request);
  }

  getMiembros(idEmpresa: number): Observable<MiembroEmpresaDto[]> {
    return this.http.get<MiembroEmpresaDto[]>(`${this.base}/superadmin/tenants/${idEmpresa}/miembros`);
  }

  cambiarEstadoMiembro(
    idEmpresa: number,
    idUsuario: number,
    activo: boolean,
    motivo: string,
  ): Observable<MiembroEmpresaDto> {
    return this.http.patch<MiembroEmpresaDto>(
      `${this.base}/superadmin/tenants/${idEmpresa}/miembros/${idUsuario}/estado`,
      { activo, motivo },
    );
  }

  enlaceRecuperacionMiembro(idEmpresa: number, idUsuario: number): Observable<EnlaceRecuperacionDto> {
    return this.http.post<EnlaceRecuperacionDto>(
      `${this.base}/superadmin/tenants/${idEmpresa}/miembros/${idUsuario}/enlace-recuperacion`,
      null,
    );
  }

  // ── Bitácoras de la plataforma y de las empresas ──────────────────────────────────────

  desbloquearBitacoras(clave: string): Observable<PaseBitacora> {
    return this.http.post<PaseBitacora>(`${environment.apiUrl}/api/auditoria/desbloquear`, { clave });
  }

  /** Cadena de una empresa (exige el pase) o de la plataforma (idEmpresa null). */
  consultarBitacora(
    idEmpresa: number | null,
    pase: string | null,
    filtro: FiltroBitacora,
    pagina: number,
    tamano: number,
  ): Observable<PaginaBitacora> {
    let params = new HttpParams().set('pagina', pagina).set('tamano', tamano);
    for (const [clave, valor] of Object.entries(filtro)) {
      if (valor) params = params.set(clave, String(valor).trim());
    }
    return this.http.get<PaginaBitacora>(this.rutaBitacora(idEmpresa), {
      params,
      headers: this.cabeceraPase(pase),
    });
  }

  verificarBitacora(idEmpresa: number | null, pase: string | null): Observable<VerificacionBitacora> {
    return this.http.get<VerificacionBitacora>(`${this.rutaBitacora(idEmpresa)}/verificar`, {
      headers: this.cabeceraPase(pase),
    });
  }

  cajaNegra(idEmpresa: number | null, pase: string | null): Observable<CajaNegraBitacora> {
    return this.http.get<CajaNegraBitacora>(`${this.rutaBitacora(idEmpresa)}/caja-negra`, {
      headers: this.cabeceraPase(pase),
    });
  }

  private rutaBitacora(idEmpresa: number | null): string {
    const base = `${environment.apiUrl}/api/auditoria`;
    return idEmpresa == null ? base : `${base}/empresas/${idEmpresa}`;
  }

  private cabeceraPase(pase: string | null): Record<string, string> {
    return pase ? { 'X-Bitacora-Pase': pase } : {};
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

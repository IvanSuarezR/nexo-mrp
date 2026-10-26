import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { MessageService } from 'primeng/api';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '@core/auth/auth.service';
import { TenantAuditContextService } from '@core/tenant/tenant-audit-context.service';
import { environment } from '@env/environment';

/**
 * Interceptor de autenticación y gestión de errores HTTP.
 *
 * - Adjunta el token JWT en todas las peticiones autenticadas.
 * - 401 (fuera de /login): cierra sesión y redirige a /login.
 * - 402: redirige a /administracion/suscripcion con toast de plan vencido
 *        (sin bucle si ya estás en esa ruta).
 * - 403 con codigo=LIMITE_PLAN_EXCEDIDO: toast de límite de plan superado.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const tenantAuditContext = inject(TenantAuditContextService);
  const router = inject(Router);
  const messages = inject(MessageService);

  const token = auth.token();
  const headers: Record<string, string> = {};
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  const selectedTenantId = tenantAuditContext.selectedTenantId();
  const isSaasAdminRequest = request.url.includes('/api/saas/superadmin/');
  if (auth.hasRole('SUPER_ADMIN') && selectedTenantId !== null && !isSaasAdminRequest) {
    headers['X-Tenant-Id'] = String(selectedTenantId);
  }
  const authenticatedRequest =
    Object.keys(headers).length > 0 ? request.clone({ setHeaders: headers }) : request;

  return next(authenticatedRequest).pipe(
    catchError((error: HttpErrorResponse) => {
      // 401 — sesión expirada o inválida
      if (error.status === 401 && request.url !== `${environment.apiUrl}/api/auth/login`) {
        auth.logout();
        void router.navigateByUrl('/login');
        return throwError(() => error);
      }

      // 402 — suscripción vencida o inactiva
      if (error.status === 402) {
        const destino = '/administracion/suscripcion';
        if (!router.url.startsWith(destino)) {
          messages.add({
            severity: 'warn',
            summary: 'Suscripción inactiva',
            detail: 'Tu plan ha vencido o no está activo. Renueva tu suscripción.',
            life: 6000,
          });
          void router.navigateByUrl(destino);
        }
        return throwError(() => error);
      }

      // 403 con codigo = LIMITE_PLAN_EXCEDIDO
      if (error.status === 403) {
        const body = error.error as { codigo?: string; detail?: string } | null;
        if (body?.codigo === 'LIMITE_PLAN_EXCEDIDO') {
          messages.add({
            severity: 'error',
            summary: 'Límite del plan alcanzado',
            detail: body.detail ?? 'Alcanzaste el límite de tu plan. Actualiza tu suscripción.',
            life: 8000,
          });
          return throwError(() => error);
        }
      }

      return throwError(() => error);
    }),
  );
};

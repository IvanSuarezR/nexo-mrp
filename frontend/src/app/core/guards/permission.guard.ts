import { inject } from '@angular/core';
import { ActivatedRouteSnapshot, CanActivateFn, Router } from '@angular/router';
import { AuthService } from '@core/auth/auth.service';

/**
 * Guard de autorización basado en permisos granulares (claim 'permisos' o rol 'ADMINISTRADOR').
 * Valida que el usuario posea el permiso definido en route.data['permission'].
 */
export const permissionGuard: CanActivateFn = (route: ActivatedRouteSnapshot) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  const permission = route.data['permission'] as string | undefined;

  if (!permission) {
    const path = route.routeConfig?.path ?? route.url.map((u) => u.path).join('/') ?? 'desconocida';
    console.error(`[permissionGuard] Acceso denegado: la ruta '${path}' requiere permiso pero no define 'data.permission'`);
    void router.navigate(['/dashboard']);
    return false;
  }

  if (auth.hasPermission(permission)) {
    return true;
  }

  void router.navigate(['/dashboard']);
  return false;
};

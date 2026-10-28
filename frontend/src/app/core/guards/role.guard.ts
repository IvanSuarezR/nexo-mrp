import { inject } from '@angular/core';
import { ActivatedRouteSnapshot, CanActivateFn, Router } from '@angular/router';
import { AppRole } from '@core/permissions/role.model';
import { AuthService } from '@core/auth/auth.service';

/**
 * Guard de autorización basado en roles (RBAC).
 * Valida que el rol activo del usuario coincida con los roles permitidos definidos en route.data['roles'].
 * Si no cuenta con permisos, redirige inmediatamente a /dashboard y retorna false.
 */
export const roleGuard: CanActivateFn = (route: ActivatedRouteSnapshot) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  const allowedRoles = route.data['roles'] as (AppRole | string)[] | undefined;

  // Si la ruta no requiere roles específicos, permite el paso
  if (!allowedRoles || allowedRoles.length === 0) {
    return true;
  }

  // Valida contra todos los roles que posee el usuario (soporta múltiples roles)
  if (auth.hasAnyRole(allowedRoles)) {
    return true;
  }

  // Si no tiene permisos para /dashboard (o no tiene roles asignados), desloguear a /login
  if (route.routeConfig?.path === 'dashboard') {
    auth.logout();
    void router.navigate(['/login']);
    return false;
  }

  // Redirige a su pantalla de inicio si no tiene permiso para la ruta actual
  void router.navigateByUrl(auth.inicio());
  return false;
};


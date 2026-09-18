import { inject } from '@angular/core';
import { ActivatedRouteSnapshot, CanActivateFn, Router } from '@angular/router';
import { AppRole, normalizeRole } from '../models/role.model';
import { AuthService } from './auth.service';

/**
 * Guard de autorización basado en roles (RBAC).
 * Valida que el rol activo del usuario coincida con los roles permitidos definidos en route.data['roles'].
 * Si no cuenta con permisos, redirige inmediatamente a /dashboard y retorna false.
 */
export const roleGuard: CanActivateFn = (route: ActivatedRouteSnapshot) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  const allowedRoles = route.data['roles'] as AppRole[] | undefined;
  const currentRole = auth.currentRole();
  const currentNorm = normalizeRole(currentRole);

  if (allowedRoles && allowedRoles.some((r) => normalizeRole(r) === currentNorm)) {
    return true;
  }

  void router.navigate(['/dashboard']);
  return false;
};


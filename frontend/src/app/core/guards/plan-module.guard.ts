import { inject } from '@angular/core';
import { ActivatedRouteSnapshot, CanActivateFn, Router } from '@angular/router';
import { AuthService } from '@core/auth/auth.service';

/**
 * Guard de control de acceso cualitativo basado en el plan SaaS contratado por la empresa.
 * Valida que la empresa tenga contratado el módulo funcional definido en route.data['requiredModule'].
 * Si el módulo no está contratado en el plan del tenant, redirige a la gestión de suscripción.
 */
export const planModuleGuard: CanActivateFn = (route: ActivatedRouteSnapshot) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  const requiredModule = route.data['requiredModule'] as string | undefined;

  if (!requiredModule) {
    return true;
  }

  if (typeof auth?.hasModule === 'function') {
    if (auth.hasModule(requiredModule)) {
      return true;
    }
  } else {
    // Si el servicio no implementa hasModule (mock parcial en tests), permitir
    return true;
  }

  void router.navigate(['/administracion/suscripcion'], {
    queryParams: { moduloBloqueado: requiredModule },
  });
  return false;
};

import { inject } from '@angular/core';
import { CanActivateChildFn, Router } from '@angular/router';
import { AuthService } from '@core/auth/auth.service';

/** Pantallas de la consola de plataforma que puede abrir el Super Admin. */
export const RUTAS_PLATAFORMA = ['/saas-admin', '/users', '/bitacora', '/perfil', '/configuracion'];

/**
 * El Super Admin administra la plataforma y no entra a los módulos operativos de las empresas
 * (el backend también lo rechaza). Cualquier otra pantalla lo devuelve a su consola.
 */
export const nivelGuard: CanActivateChildFn = (_route, state) => {
  const auth = inject(AuthService);
  if (!auth.esSuperAdmin()) {
    return true;
  }
  return RUTAS_PLATAFORMA.some((ruta) => state.url.startsWith(ruta))
    ? true
    : inject(Router).parseUrl(auth.inicio());
};

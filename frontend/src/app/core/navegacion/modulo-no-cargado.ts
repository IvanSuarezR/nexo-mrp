import { DOCUMENT } from '@angular/common';
import { inject } from '@angular/core';
import { NavigationError, RedirectCommand, Router } from '@angular/router';
import { MessageService } from 'primeng/api';

const CLAVE_ULTIMA_RECARGA = 'nexomrp.modulo-no-cargado';
const ESPERA_ENTRE_RECARGAS_MS = 60_000;
const INICIO = '/';

/** El navegador no pudo traer el código de una pantalla; cada uno lo dice con otras palabras. */
export function esModuloNoCargado(error: unknown): boolean {
  const mensaje = error instanceof Error ? error.message : String(error ?? '');
  return /dynamically imported module|Importing a module script failed/i.test(mensaje);
}

function puedeRecargar(ahora: number): boolean {
  try {
    const ultima = Number(sessionStorage.getItem(CLAVE_ULTIMA_RECARGA)) || 0;
    if (ahora - ultima < ESPERA_ENTRE_RECARGAS_MS) {
      return false;
    }
    sessionStorage.setItem(CLAVE_ULTIMA_RECARGA, String(ahora));
    return true;
  } catch {
    return false;
  }
}

/**
 * Si no carga el módulo de una pantalla, por un corte pasajero o porque se desplegó una versión
 * nueva con la pestaña abierta, abre esa dirección desde cero. A lo sumo una vez por minuto: si
 * vuelve a fallar, lo avisa en vez de entrar en un ciclo de recargas, y si no hay ninguna pantalla
 * abierta lleva al inicio para no dejar la página en blanco.
 */
export function recargarSiNoCargoElModulo(
  evento: NavigationError,
  abrir: (url: string) => void = (url) => inject(DOCUMENT).location.assign(url),
): RedirectCommand | void {
  if (!esModuloNoCargado(evento.error)) {
    return;
  }
  if (puedeRecargar(Date.now())) {
    abrir(evento.url);
    return;
  }
  inject(MessageService).add({
    severity: 'error',
    summary: 'No se pudo abrir la pantalla',
    detail: 'Revisa tu conexión e inténtalo de nuevo.',
    life: 8000,
  });
  const router = inject(Router);
  if (!router.navigated && evento.url !== INICIO) {
    return new RedirectCommand(router.parseUrl(INICIO));
  }
}

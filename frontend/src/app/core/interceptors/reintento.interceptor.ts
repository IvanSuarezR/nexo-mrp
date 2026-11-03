import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { retry, throwError, timer } from 'rxjs';

const REINTENTOS = 2;
const ESPERA_MS = 1500;

function esPasajero(error: unknown): boolean {
  return error instanceof HttpErrorResponse && (error.status === 429 || error.status === 503);
}

/**
 * Cloud Run responde 429 o 503 durante unos segundos mientras releva una instancia. Las consultas
 * (GET) se reintentan; lo que cambia datos no, porque podría aplicarse dos veces.
 */
export const reintentoInterceptor: HttpInterceptorFn = (request, next) => {
  if (request.method !== 'GET') {
    return next(request);
  }
  return next(request).pipe(
    retry({
      count: REINTENTOS,
      delay: (error, intento) =>
        esPasajero(error) ? timer(ESPERA_MS * intento) : throwError(() => error),
    }),
  );
};

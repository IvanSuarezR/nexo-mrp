import { Injectable } from '@angular/core';

export type ResetCallback = () => void;

/**
 * Servicio centralizado para orquestar la limpieza de estado de stores en el cierre de sesión.
 * Permite a stores 'providedIn: root' registrar sus callbacks de reset sin violar las fronteras
 * arquitectónicas (core/ no importa features/).
 */
@Injectable({ providedIn: 'root' })
export class SessionResetService {
  private readonly callbacks = new Set<ResetCallback>();

  /**
   * Registra un callback de limpieza para un store o servicio con estado.
   * Retorna una función para desregistrar si el servicio se destruye.
   */
  register(callback: ResetCallback): () => void {
    this.callbacks.add(callback);
    return () => {
      this.callbacks.delete(callback);
    };
  }

  /**
   * Ejecuta todos los callbacks de reset registrados.
   */
  resetAll(): void {
    for (const callback of this.callbacks) {
      try {
        callback();
      } catch (err) {
        console.error('[SessionResetService] Error ejecutando callback de reset:', err);
      }
    }
  }

  /** Retorna la cantidad de callbacks registrados (útil para pruebas unitarias). */
  get registeredCount(): number {
    return this.callbacks.size;
  }
}

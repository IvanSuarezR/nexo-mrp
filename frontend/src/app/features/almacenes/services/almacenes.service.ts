import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { Almacen, CreateAlmacenRequest, UpdateAlmacenRequest } from '../../../shared/models/almacen.model';

@Injectable({ providedIn: 'root' })
export class AlmacenesService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/almacenes`;

  /**
   * Obtiene la lista de todos los almacenes registrados (activos e inactivos).
   * GET /api/almacenes
   * Permiso: ALMACENES_CONSULTAR
   */
  getAlmacenes(): Observable<Almacen[]> {
    return this.http.get<Almacen[]>(this.baseUrl);
  }

  /**
   * Registra un nuevo almacén en la base de datos.
   * POST /api/almacenes
   * Body: { "nombre": string }
   * Permiso: ALMACENES_CREAR
   */
  createAlmacen(data: CreateAlmacenRequest): Observable<Almacen> {
    const payload = {
      nombre: data.nombre.trim(),
    };
    return this.http.post<Almacen>(this.baseUrl, payload);
  }

  /**
   * Actualiza el nombre y/o estado de un almacén existente.
   * PUT /api/almacenes/{id}
   * Body: { "nombre": string, "activo": boolean }
   * Permiso: ALMACENES_EDITAR (o ALMACENES_DESACTIVAR si se desactiva)
   */
  updateAlmacen(id: number, data: UpdateAlmacenRequest): Observable<Almacen> {
    const payload = {
      nombre: data.nombre.trim(),
      activo: Boolean(data.activo),
    };
    return this.http.put<Almacen>(`${this.baseUrl}/${id}`, payload);
  }

  /**
   * Desactiva lógicamente un almacén.
   * DELETE /api/almacenes/{id}
   * Retorna 204 No Content. Rechaza con 409 si tiene stock disponible.
   * Permiso: ALMACENES_DESACTIVAR
   */
  desactivarAlmacen(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }

  /**
   * Reactiva un almacén existente.
   * PUT /api/almacenes/{id} con activo: true
   * Permiso: ALMACENES_DESACTIVAR
   */
  reactivarAlmacen(id: number, nombre: string): Observable<Almacen> {
    return this.updateAlmacen(id, { nombre: nombre.trim(), activo: true });
  }

  /**
   * Alterna el estado activo/inactivo de un almacén.
   */
  toggleEstadoAlmacen(id: number, activo: boolean, nombre = 'Almacén'): Observable<Almacen> {
    if (!activo) {
      return this.desactivarAlmacen(id).pipe(
        map(() => ({
          id,
          nombre,
          activo: false,
        } as Almacen))
      );
    } else {
      return this.reactivarAlmacen(id, nombre);
    }
  }
}

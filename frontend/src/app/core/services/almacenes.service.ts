import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Almacen, CreateAlmacenRequest, UpdateAlmacenRequest } from '../../shared/models/almacen.model';

@Injectable({ providedIn: 'root' })
export class AlmacenesService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/almacenes`;

  /**
   * Obtiene la lista de todos los almacenes registrados.
   * GET /api/almacenes
   */
  getAlmacenes(): Observable<Almacen[]> {
    return this.http.get<Almacen[]>(this.baseUrl);
  }

  /**
   * Registra un nuevo almacén en la base de datos.
   * POST /api/almacenes
   * Body: { "nombre": string }
   */
  createAlmacen(data: CreateAlmacenRequest): Observable<Almacen> {
    const payload = {
      nombre: data.nombre.trim(),
    };
    return this.http.post<Almacen>(this.baseUrl, payload);
  }

  /**
   * Actualiza el nombre y estado de un almacén existente.
   * PUT /api/almacenes/{id}
   * Body: { "nombre": string, "activo": boolean }
   */
  updateAlmacen(id: number, data: UpdateAlmacenRequest): Observable<Almacen> {
    const payload = {
      nombre: data.nombre.trim(),
      activo: Boolean(data.activo),
    };
    return this.http.put<Almacen>(`${this.baseUrl}/${id}`, payload);
  }

  /**
   * Alterna el estado activo/inactivo de un almacén.
   * DELETE /api/almacenes/{id} para desactivar
   * PUT /api/almacenes/{id} con activo: true para activar
   */
  toggleEstadoAlmacen(id: number, activo: boolean, nombre = 'Almacén'): Observable<Almacen> {
    if (!activo) {
      return this.http.delete<void>(`${this.baseUrl}/${id}`).pipe(
        map(() => ({
          id,
          nombre,
          activo: false,
        } as Almacen))
      );
    } else {
      return this.updateAlmacen(id, { nombre, activo: true });
    }
  }
}

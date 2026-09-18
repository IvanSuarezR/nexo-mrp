import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../../environments/environment';
import {
  CreateUbicacionRequest,
  UbicacionResponse,
  UpdateUbicacionRequest,
} from '../models/ubicacion.model';

@Injectable({ providedIn: 'root' })
export class UbicacionesService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/almacenes`;

  /**
   * Obtiene todas las ubicaciones de un almacén específico.
   * GET /api/almacenes/{almacenId}/ubicaciones
   */
  getUbicaciones(almacenId: number): Observable<UbicacionResponse[]> {
    return this.http.get<UbicacionResponse[]>(
      `${this.baseUrl}/${almacenId}/ubicaciones`
    );
  }

  /**
   * Crea una nueva ubicación dentro de un almacén.
   * POST /api/almacenes/{almacenId}/ubicaciones
   * Body: { "nombre": string } – @NotBlank @Size(max=50)
   */
  createUbicacion(
    almacenId: number,
    request: CreateUbicacionRequest
  ): Observable<UbicacionResponse> {
    return this.http.post<UbicacionResponse>(
      `${this.baseUrl}/${almacenId}/ubicaciones`,
      request
    );
  }

  /**
   * Actualiza el nombre de una ubicación existente.
   * PUT /api/almacenes/{almacenId}/ubicaciones/{id}
   */
  updateUbicacion(
    almacenId: number,
    id: number,
    request: UpdateUbicacionRequest
  ): Observable<UbicacionResponse> {
    return this.http.put<UbicacionResponse>(
      `${this.baseUrl}/${almacenId}/ubicaciones/${id}`,
      request
    );
  }

  /**
   * Elimina una ubicación.
   * DELETE /api/almacenes/{almacenId}/ubicaciones/{id}
   * Retorna 204 No Content.
   */
  deleteUbicacion(almacenId: number, id: number): Observable<void> {
    return this.http.delete<void>(
      `${this.baseUrl}/${almacenId}/ubicaciones/${id}`
    );
  }
}

import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { ArticuloResponse } from '@shared/models/articulo.models';
import {
  ArticuloProveedorRequest,
  ArticuloProveedorResponse,
  ArticuloProveedorUpdateRequest,
  ProveedorFiltros,
  ProveedorRequest,
  ProveedorResponse,
} from '../models/proveedor.models';

/**
 * Acceso HTTP a la gestión de proveedores (HU-25).
 *
 * Nota de arquitectura: el selector de artículos usa `getArticulos` de este mismo servicio
 * (patrón ya empleado por `MrpService`). No se importa `ArticulosService` de la feature
 * `catalogo` porque la regla de fronteras lo prohíbe.
 */
@Injectable({ providedIn: 'root' })
export class ProveedoresService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/proveedores`;
  private readonly articulosUrl = `${environment.apiUrl}/api/articulos`;

  /**
   * Lista proveedores activos e inactivos, con filtro opcional por razón social o estado.
   * GET /api/proveedores?razonSocial={texto}&activo={true|false}
   */
  getProveedores(filtros?: ProveedorFiltros): Observable<ProveedorResponse[]> {
    let params = new HttpParams();

    if (filtros?.razonSocial && filtros.razonSocial.trim()) {
      params = params.set('razonSocial', filtros.razonSocial.trim());
    }
    if (filtros?.activo !== undefined) {
      params = params.set('activo', String(filtros.activo));
    }

    return this.http.get<ProveedorResponse[]>(this.baseUrl, { params });
  }

  /**
   * Obtiene un proveedor por su identificador.
   * GET /api/proveedores/{id}
   */
  getProveedorById(id: number): Observable<ProveedorResponse> {
    return this.http.get<ProveedorResponse>(`${this.baseUrl}/${id}`);
  }

  /**
   * Registra un nuevo proveedor.
   * POST /api/proveedores
   */
  crearProveedor(request: ProveedorRequest): Observable<ProveedorResponse> {
    return this.http.post<ProveedorResponse>(this.baseUrl, request);
  }

  /**
   * Actualiza los datos de un proveedor existente.
   * PUT /api/proveedores/{id}
   */
  actualizarProveedor(id: number, request: ProveedorRequest): Observable<ProveedorResponse> {
    return this.http.put<ProveedorResponse>(`${this.baseUrl}/${id}`, request);
  }

  /**
   * Desactiva lógicamente un proveedor (baja lógica).
   * DELETE /api/proveedores/{id}
   */
  desactivarProveedor(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }

  /**
   * Reactiva un proveedor previamente desactivado.
   * PUT /api/proveedores/{id}/activar
   */
  activarProveedor(id: number): Observable<ProveedorResponse> {
    return this.http.put<ProveedorResponse>(`${this.baseUrl}/${id}/activar`, {});
  }

  /**
   * Lista los artículos suministrados por un proveedor.
   * GET /api/proveedores/{id}/articulos
   */
  getArticulosDeProveedor(id: number): Observable<ArticuloProveedorResponse[]> {
    return this.http.get<ArticuloProveedorResponse[]>(`${this.baseUrl}/${id}/articulos`);
  }

  /**
   * Asocia un artículo al proveedor con su precio y tiempo de entrega.
   * POST /api/proveedores/{id}/articulos
   */
  asociarArticulo(
    id: number,
    request: ArticuloProveedorRequest,
  ): Observable<ArticuloProveedorResponse> {
    return this.http.post<ArticuloProveedorResponse>(`${this.baseUrl}/${id}/articulos`, request);
  }

  /**
   * Actualiza una asociación de artículo existente (no cambia el artículo).
   * PUT /api/proveedores/{id}/articulos/{idAsociacion}
   */
  actualizarArticulo(
    id: number,
    idAsociacion: number,
    request: ArticuloProveedorUpdateRequest,
  ): Observable<ArticuloProveedorResponse> {
    return this.http.put<ArticuloProveedorResponse>(
      `${this.baseUrl}/${id}/articulos/${idAsociacion}`,
      request,
    );
  }

  /**
   * Quita la asociación de un artículo del proveedor.
   * DELETE /api/proveedores/{id}/articulos/{idAsociacion}
   */
  quitarArticulo(id: number, idAsociacion: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}/articulos/${idAsociacion}`);
  }

  /**
   * Catálogo de artículos para el selector de asociación.
   * GET /api/articulos?q={q}
   */
  getArticulos(filtros?: { q?: string }): Observable<ArticuloResponse[]> {
    let params = new HttpParams();
    if (filtros?.q && filtros.q.trim()) {
      params = params.set('q', filtros.q.trim());
    }
    return this.http.get<ArticuloResponse[]>(this.articulosUrl, { params });
  }
}

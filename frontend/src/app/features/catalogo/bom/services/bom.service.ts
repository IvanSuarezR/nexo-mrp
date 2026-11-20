import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import {
  ExplosionNodoResponse,
  ImplosionItemResponse,
} from '@shared/models/explosion.model';
import {
  BomResponse,
  CreateBomRequest,
  UpdateBomRequest,
} from '../models/bom.model';

@Injectable({ providedIn: 'root' })
export class BomService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api`;

  /**
   * Obtiene la lista de BOMs registradas, opcionalmente filtrada por artículo.
   * GET /api/boms?articuloId={id}
   */
  listBoms(articuloId?: number): Observable<BomResponse[]> {
    let params = new HttpParams();
    if (articuloId != null) {
      params = params.set('articuloId', articuloId.toString());
    }
    return this.http.get<BomResponse[]>(`${this.baseUrl}/boms`, { params });
  }

  /**
   * Obtiene el detalle de una BOM por su ID.
   * GET /api/boms/{id}
   */
  getBom(id: number): Observable<BomResponse> {
    return this.http.get<BomResponse>(`${this.baseUrl}/boms/${id}`);
  }

  /**
   * Crea una nueva lista de materiales BOM.
   * POST /api/boms
   */
  createBom(request: CreateBomRequest): Observable<BomResponse> {
    return this.http.post<BomResponse>(`${this.baseUrl}/boms`, request);
  }

  /**
   * Actualiza una BOM existente.
   * PUT /api/boms/{id}
   */
  updateBom(id: number, request: UpdateBomRequest): Observable<BomResponse> {
    return this.http.put<BomResponse>(`${this.baseUrl}/boms/${id}`, request);
  }

  /**
   * Desactiva una BOM.
   * DELETE /api/boms/{id}
   */
  disableBom(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/boms/${id}`);
  }

  /** HU-09: copia la versión como borrador con el número siguiente. */
  nuevaVersion(id: number, nota: string | null): Observable<BomResponse> {
    return this.http.post<BomResponse>(`${this.baseUrl}/boms/${id}/versiones`, { nota });
  }

  /** HU-09: activa desde una fecha; si es futura queda programada. */
  activarVersion(id: number, vigenteDesde: string): Observable<BomResponse> {
    return this.http.post<BomResponse>(`${this.baseUrl}/boms/${id}/activar`, { vigenteDesde });
  }

  /**
   * Explosión multinivel de materiales del artículo (árbol jerárquico).
   * GET /api/articulos/{id}/explosion
   */
  getExplosion(articuloId: number): Observable<ExplosionNodoResponse> {
    return this.http.get<ExplosionNodoResponse>(`${this.baseUrl}/articulos/${articuloId}/explosion`);
  }

  /**
   * Implosión inversa (dónde se utiliza el componente).
   * GET /api/articulos/{id}/implosion
   */
  getImplosion(articuloId: number): Observable<ImplosionItemResponse[]> {
    return this.http.get<ImplosionItemResponse[]>(`${this.baseUrl}/articulos/${articuloId}/implosion`);
  }
}

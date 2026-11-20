import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import {
  CreateLoteRequest,
  LoteResponse,
  RegularizacionRequest,
  RegularizacionResponse,
  SalidaFefoPreviewResponse,
  SalidaFefoRequest,
  SalidaFefoResponse,
  StockLoteResponse,
  UpdateLoteEstadoRequest,
} from '@shared/models/lote.model';

@Injectable({ providedIn: 'root' })
export class LoteService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/inventario`;

  /**
   * Crea un nuevo lote para un artículo.
   * POST /api/inventario/lotes
   */
  createLote(request: CreateLoteRequest): Observable<LoteResponse> {
    return this.http.post<LoteResponse>(`${this.baseUrl}/lotes`, request);
  }

  /**
   * Lista los lotes maestros de un artículo.
   * GET /api/inventario/articulos/{articuloId}/lotes
   */
  listLotes(articuloId: number): Observable<LoteResponse[]> {
    return this.http.get<LoteResponse[]>(`${this.baseUrl}/articulos/${articuloId}/lotes`);
  }

  /**
   * Lista los saldos de lotes por almacén.
   * GET /api/inventario/articulos/{articuloId}/lotes/saldos?almacenId=...
   */
  listStockLotes(articuloId: number, almacenId?: number): Observable<StockLoteResponse[]> {
    let params = new HttpParams();
    if (almacenId != null) {
      params = params.set('almacenId', almacenId.toString());
    }
    return this.http.get<StockLoteResponse[]>(`${this.baseUrl}/articulos/${articuloId}/lotes/saldos`, { params });
  }

  /**
   * Actualiza el estado funcional de un lote (ACTIVO, CUARENTENA, VENCIDO).
   * PATCH /api/inventario/lotes/{id}/estado
   */
  updateEstadoLote(id: number, request: UpdateLoteEstadoRequest): Observable<LoteResponse> {
    return this.http.patch<LoteResponse>(`${this.baseUrl}/lotes/${id}/estado`, request);
  }

  /**
   * Activa el seguimiento de lotes para un artículo histórico con stock existente.
   * POST /api/inventario/articulos/{articuloId}/activar-lotes
   */
  activarSeguimientoLotes(articuloId: number): Observable<unknown> {
    return this.http.post<unknown>(`${this.baseUrl}/articulos/${articuloId}/activar-lotes`, {});
  }

  /**
   * Previsualiza la asignación FEFO de una salida sin reservar ni descontar existencias (solo lectura).
   * GET /api/inventario/lotes/previsualizar-fefo?articuloId=...&almacenId=...&cantidad=...
   */
  previsualizarSalidaFefo(
    articuloId: number,
    almacenId: number,
    cantidad: number
  ): Observable<SalidaFefoPreviewResponse> {
    const params = new HttpParams()
      .set('articuloId', articuloId.toString())
      .set('almacenId', almacenId.toString())
      .set('cantidad', cantidad.toString());
    return this.http.get<SalidaFefoPreviewResponse>(
      `${this.baseUrl}/lotes/previsualizar-fefo`,
      { params }
    );
  }

  /**
   * Registra una salida automatizada bajo criterio FEFO (First-Expired, First-Out).
   * POST /api/inventario/lotes/salida-fefo
   */
  salidaFefo(request: SalidaFefoRequest): Observable<SalidaFefoResponse> {
    return this.http.post<SalidaFefoResponse>(`${this.baseUrl}/lotes/salida-fefo`, request);
  }

  /**
   * Regulariza / transfiere saldo entre lotes de forma transaccional e idempotente.
   * POST /api/inventario/lotes/regularizar
   */
  regularizarLote(request: RegularizacionRequest, idempotencyKey?: string): Observable<RegularizacionResponse> {
    let headers = new HttpHeaders();
    if (idempotencyKey) {
      headers = headers.set('Idempotency-Key', idempotencyKey);
    }
    return this.http.post<RegularizacionResponse>(`${this.baseUrl}/lotes/regularizar`, request, { headers });
  }
}

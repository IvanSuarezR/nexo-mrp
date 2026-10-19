import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { ArticuloResponse } from '@shared/models/articulo.models';
import { PedidoFiltros, PedidoRequest, PedidoResponse } from '../models/pedido.models';

/**
 * Acceso HTTP a los pedidos de clientes (HU-16).
 *
 * Nota de arquitectura: el selector de artículos usa `getArticulos` de este mismo servicio
 * (patrón ya empleado por `MrpService`/`ProveedoresService`). No se importa `ArticulosService`
 * de la feature `catalogo` porque la regla de fronteras lo prohíbe.
 */
@Injectable({ providedIn: 'root' })
export class PedidosService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/pedidos-clientes`;
  private readonly articulosUrl = `${environment.apiUrl}/api/articulos`;

  /**
   * Lista los pedidos del tenant con filtros opcionales.
   * GET /api/pedidos-clientes?estado=&cliente=&desde=&hasta=
   */
  getPedidos(filtros?: PedidoFiltros): Observable<PedidoResponse[]> {
    let params = new HttpParams();

    if (filtros?.estado) {
      params = params.set('estado', filtros.estado);
    }
    if (filtros?.cliente && filtros.cliente.trim()) {
      params = params.set('cliente', filtros.cliente.trim());
    }
    if (filtros?.desde) {
      params = params.set('desde', filtros.desde);
    }
    if (filtros?.hasta) {
      params = params.set('hasta', filtros.hasta);
    }

    return this.http.get<PedidoResponse[]>(this.baseUrl, { params });
  }

  /**
   * Obtiene un pedido por su identificador.
   * GET /api/pedidos-clientes/{id}
   */
  getPedidoById(id: number): Observable<PedidoResponse> {
    return this.http.get<PedidoResponse>(`${this.baseUrl}/${id}`);
  }

  /**
   * Registra un nuevo pedido.
   * POST /api/pedidos-clientes
   */
  crearPedido(request: PedidoRequest): Observable<PedidoResponse> {
    return this.http.post<PedidoResponse>(this.baseUrl, request);
  }

  /**
   * Actualiza un pedido existente (reemplaza todas sus líneas).
   * PUT /api/pedidos-clientes/{id}
   */
  actualizarPedido(id: number, request: PedidoRequest): Observable<PedidoResponse> {
    return this.http.put<PedidoResponse>(`${this.baseUrl}/${id}`, request);
  }

  /**
   * Cancela lógicamente un pedido (estado CANCELADO).
   * DELETE /api/pedidos-clientes/{id}
   */
  cancelarPedido(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }

  /**
   * Catálogo de productos terminados activos para las líneas del pedido.
   * GET /api/articulos?tipo=PRODUCTO_TERMINADO&q={q}
   */
  getArticulos(filtros?: { tipo?: string; q?: string }): Observable<ArticuloResponse[]> {
    let params = new HttpParams().set('tipo', filtros?.tipo ?? 'PRODUCTO_TERMINADO');
    if (filtros?.q && filtros.q.trim()) {
      params = params.set('q', filtros.q.trim());
    }
    return this.http.get<ArticuloResponse[]>(this.articulosUrl, { params });
  }
}

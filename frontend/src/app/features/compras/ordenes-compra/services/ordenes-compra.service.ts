import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { environment } from '@env/environment';
import { Observable } from 'rxjs';
import {
  CandidataCompra,
  DetalleOrdenCompra,
  EvaluacionProveedor,
  OpcionesCompra,
  OrdenCompra,
  OrdenCompraRequest,
  PrecioProveedor,
  RecepcionRequest,
} from '../models/orden-compra.models';

/** Órdenes de compra, aprobación, recepción y evaluación de proveedores (HU-26 a HU-29). */
@Injectable({ providedIn: 'root' })
export class OrdenesCompraService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/api/compras`;

  listar(): Observable<OrdenCompra[]> {
    return this.http.get<OrdenCompra[]>(`${this.url}/ordenes`);
  }

  detalle(id: number): Observable<DetalleOrdenCompra> {
    return this.http.get<DetalleOrdenCompra>(`${this.url}/ordenes/${id}`);
  }

  opciones(): Observable<OpcionesCompra> {
    return this.http.get<OpcionesCompra>(`${this.url}/opciones`);
  }

  precios(proveedorId: number): Observable<PrecioProveedor[]> {
    return this.http.get<PrecioProveedor[]>(`${this.url}/proveedores/${proveedorId}/precios`);
  }

  crear(orden: OrdenCompraRequest): Observable<OrdenCompra> {
    return this.http.post<OrdenCompra>(`${this.url}/ordenes`, orden);
  }

  actualizar(id: number, orden: OrdenCompraRequest): Observable<OrdenCompra> {
    return this.http.put<OrdenCompra>(`${this.url}/ordenes/${id}`, orden);
  }

  candidatas(): Observable<CandidataCompra[]> {
    return this.http.get<CandidataCompra[]>(`${this.url}/candidatas-mrp`);
  }

  desdeMrp(ids: number[]): Observable<{ creadas: OrdenCompra[]; omitidas: string[] }> {
    return this.http.post<{ creadas: OrdenCompra[]; omitidas: string[] }>(`${this.url}/ordenes/desde-mrp`, {
      ordenesPlanificadas: ids,
    });
  }

  enviar(id: number): Observable<OrdenCompra> {
    return this.http.post<OrdenCompra>(`${this.url}/ordenes/${id}/enviar`, {});
  }

  aprobar(id: number): Observable<OrdenCompra> {
    return this.http.post<OrdenCompra>(`${this.url}/ordenes/${id}/aprobar`, {});
  }

  rechazar(id: number, motivo: string): Observable<OrdenCompra> {
    return this.http.post<OrdenCompra>(`${this.url}/ordenes/${id}/rechazar`, { motivo });
  }

  cancelar(id: number, motivo: string): Observable<OrdenCompra> {
    return this.http.post<OrdenCompra>(`${this.url}/ordenes/${id}/cancelar`, { motivo });
  }

  recibir(id: number, recepcion: RecepcionRequest): Observable<DetalleOrdenCompra> {
    return this.http.post<DetalleOrdenCompra>(`${this.url}/ordenes/${id}/recepciones`, recepcion);
  }

  pdf(id: number): Observable<Blob> {
    return this.http.get(`${this.url}/ordenes/${id}/pdf`, { responseType: 'blob' });
  }

  evaluacion(proveedorId?: number): Observable<EvaluacionProveedor[]> {
    let params = new HttpParams();
    if (proveedorId) params = params.set('proveedorId', proveedorId);
    return this.http.get<EvaluacionProveedor[]>(`${this.url}/evaluacion-proveedores`, { params });
  }
}

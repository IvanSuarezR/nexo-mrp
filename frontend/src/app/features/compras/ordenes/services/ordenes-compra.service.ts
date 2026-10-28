import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { Almacen } from '@shared/models/almacen.model';
import {
  CrearOrdenCompraRequest,
  CrearRecepcionRequest,
  OrdenCompra,
  OrdenCompraResumen,
  PageResponse,
  RecepcionCompra,
} from '../models/orden-compra.models';

@Injectable({ providedIn: 'root' })
export class OrdenesCompraService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/ordenes-compra`;

  listar(pendientes: boolean, pagina = 0, tamano = 20): Observable<PageResponse<OrdenCompraResumen>> {
    const params = new HttpParams()
      .set('pendientes', String(pendientes))
      .set('pagina', String(pagina))
      .set('tamano', String(tamano));
    return this.http.get<PageResponse<OrdenCompraResumen>>(this.baseUrl, { params });
  }

  obtener(id: number): Observable<OrdenCompra> {
    return this.http.get<OrdenCompra>(`${this.baseUrl}/${id}`);
  }

  listarRecepciones(id: number): Observable<RecepcionCompra[]> {
    return this.http.get<RecepcionCompra[]>(`${this.baseUrl}/${id}/recepciones`);
  }

  crear(request: CrearOrdenCompraRequest): Observable<OrdenCompra> {
    return this.http.post<OrdenCompra>(this.baseUrl, request);
  }

  recibir(id: number, request: CrearRecepcionRequest): Observable<RecepcionCompra> {
    return this.http.post<RecepcionCompra>(`${this.baseUrl}/${id}/recepciones`, request);
  }

  getAlmacenes(): Observable<Almacen[]> {
    return this.http.get<Almacen[]>(`${environment.apiUrl}/api/almacenes`);
  }
}

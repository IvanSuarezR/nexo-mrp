import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { environment } from '@env/environment';
import { Observable } from 'rxjs';
import {
  CandidataMrp,
  CierreOrden,
  ConversionResultado,
  CrearOrdenProduccion,
  DetalleOrdenProduccion,
  Disponibilidad,
  OpcionesProduccion,
  OrdenProduccion,
  ReporteMermas,
} from '../models/orden-produccion.models';

/** Órdenes de producción (HU-30 a HU-33). */
@Injectable({ providedIn: 'root' })
export class OrdenesProduccionService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/api/produccion`;

  listar(): Observable<OrdenProduccion[]> {
    return this.http.get<OrdenProduccion[]>(`${this.url}/ordenes`);
  }

  detalle(id: number): Observable<DetalleOrdenProduccion> {
    return this.http.get<DetalleOrdenProduccion>(`${this.url}/ordenes/${id}`);
  }

  opciones(): Observable<OpcionesProduccion> {
    return this.http.get<OpcionesProduccion>(`${this.url}/opciones`);
  }

  crear(orden: CrearOrdenProduccion): Observable<OrdenProduccion> {
    return this.http.post<OrdenProduccion>(`${this.url}/ordenes`, orden);
  }

  candidatas(): Observable<CandidataMrp[]> {
    return this.http.get<CandidataMrp[]>(`${this.url}/candidatas-mrp`);
  }

  desdeMrp(ids: number[], almacenComponentesId: number | null, almacenDestinoId: number): Observable<ConversionResultado> {
    return this.http.post<ConversionResultado>(`${this.url}/ordenes/desde-mrp`, {
      ordenesPlanificadas: ids,
      almacenComponentesId,
      almacenDestinoId,
    });
  }

  disponibilidad(id: number): Observable<Disponibilidad> {
    return this.http.get<Disponibilidad>(`${this.url}/ordenes/${id}/disponibilidad`);
  }

  liberar(id: number): Observable<OrdenProduccion> {
    return this.http.post<OrdenProduccion>(`${this.url}/ordenes/${id}/liberar`, {});
  }

  cerrar(id: number, cierre: CierreOrden): Observable<DetalleOrdenProduccion> {
    return this.http.post<DetalleOrdenProduccion>(`${this.url}/ordenes/${id}/cierres`, cierre);
  }

  anular(id: number, motivo: string): Observable<OrdenProduccion> {
    return this.http.post<OrdenProduccion>(`${this.url}/ordenes/${id}/anular`, { motivo });
  }

  mermas(desde: string | null, hasta: string | null): Observable<ReporteMermas> {
    let params = new HttpParams();
    if (desde) params = params.set('desde', desde);
    if (hasta) params = params.set('hasta', hasta);
    return this.http.get<ReporteMermas>(`${this.url}/mermas`, { params });
  }
}

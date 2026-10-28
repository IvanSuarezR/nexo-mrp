import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import {
  CrearSolicitudMaterialRequest,
  EntregaMaterial,
  PageResponse,
  RegistrarEntregaMaterialRequest,
  SolicitudMaterial,
  SolicitudMaterialResumen,
} from '../models/solicitud-material.models';

@Injectable({ providedIn: 'root' })
export class SolicitudesMaterialesService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/solicitudes-materiales`;

  pendientes(pagina = 0, tamano = 20): Observable<PageResponse<SolicitudMaterialResumen>> {
    const params = new HttpParams().set('pagina', String(pagina)).set('tamano', String(tamano));
    return this.http.get<PageResponse<SolicitudMaterialResumen>>(`${this.baseUrl}/pendientes`, {
      params,
    });
  }

  listar(pagina = 0, tamano = 20): Observable<PageResponse<SolicitudMaterialResumen>> {
    const params = new HttpParams()
      .set('pendientes', 'false')
      .set('pagina', String(pagina))
      .set('tamano', String(tamano));
    return this.http.get<PageResponse<SolicitudMaterialResumen>>(this.baseUrl, { params });
  }

  obtener(id: number): Observable<SolicitudMaterial> {
    return this.http.get<SolicitudMaterial>(`${this.baseUrl}/${id}`);
  }

  entregas(id: number): Observable<EntregaMaterial[]> {
    return this.http.get<EntregaMaterial[]>(`${this.baseUrl}/${id}/entregas`);
  }

  crear(request: CrearSolicitudMaterialRequest): Observable<SolicitudMaterial> {
    return this.http.post<SolicitudMaterial>(this.baseUrl, request);
  }

  entregar(id: number, request: RegistrarEntregaMaterialRequest): Observable<EntregaMaterial> {
    return this.http.post<EntregaMaterial>(`${this.baseUrl}/${id}/entregas`, request);
  }
}

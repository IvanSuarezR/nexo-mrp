import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import {
  FiltrosNotificacion,
  Notificacion,
  PreferenciaNotificacion,
} from '../models/notificacion.model';

@Injectable({ providedIn: 'root' })
export class NotificacionesService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/notificaciones`;

  listar(filtros: FiltrosNotificacion = {}): Observable<Notificacion[]> {
    let params = new HttpParams();
    if (filtros.tipo) params = params.set('tipo', filtros.tipo);
    if (filtros.severidad) params = params.set('severidad', filtros.severidad);
    if (filtros.desde) params = params.set('desde', filtros.desde);
    if (filtros.hasta) params = params.set('hasta', filtros.hasta);
    if (filtros.soloNoLeidas) params = params.set('soloNoLeidas', true);
    return this.http.get<Notificacion[]>(this.baseUrl, { params });
  }

  resumen(): Observable<{ noLeidas: number }> {
    return this.http.get<{ noLeidas: number }>(`${this.baseUrl}/resumen`);
  }

  marcarLeida(id: number): Observable<Notificacion> {
    return this.http.patch<Notificacion>(`${this.baseUrl}/${id}/leer`, {});
  }

  marcarTodasLeidas(): Observable<{ noLeidas: number }> {
    return this.http.patch<{ noLeidas: number }>(`${this.baseUrl}/leer-todas`, {});
  }

  obtenerPreferencias(): Observable<PreferenciaNotificacion[]> {
    return this.http.get<PreferenciaNotificacion[]>(`${this.baseUrl}/preferencias`);
  }

  actualizarPreferencias(preferencias: PreferenciaNotificacion[]): Observable<PreferenciaNotificacion[]> {
    return this.http.put<PreferenciaNotificacion[]>(`${this.baseUrl}/preferencias`, { preferencias });
  }
}

import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { FiltroBitacora, PaginaBitacora, VerificacionBitacora } from '../models/bitacora.models';

/** Consulta y verificación de la bitácora: el servidor decide la cadena (empresa o plataforma). */
@Injectable({ providedIn: 'root' })
export class BitacoraService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/auditoria`;

  consultar(filtro: FiltroBitacora, pagina: number, tamano: number): Observable<PaginaBitacora> {
    let params = new HttpParams().set('pagina', pagina).set('tamano', tamano);
    for (const [clave, valor] of Object.entries(filtro)) {
      if (valor) {
        params = params.set(clave, String(valor).trim());
      }
    }
    return this.http.get<PaginaBitacora>(this.baseUrl, { params });
  }

  verificar(): Observable<VerificacionBitacora> {
    return this.http.get<VerificacionBitacora>(`${this.baseUrl}/verificar`);
  }
}

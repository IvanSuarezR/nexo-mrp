import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';

export interface ModuloRespaldo {
  codigo: string;
  nombre: string;
  /** Qué guarda el módulo, en palabras de quien lo usa. */
  descripcion?: string;
}

export interface Respaldo {
  id: number;
  tipo: 'MANUAL' | 'AUTOMATICO';
  creadoEn: string;
  modulos: string[];
  tamanoBytes: number;
  registros: number;
  creadoPor: string | null;
  checksum: string;
  estado: string;
}

export interface Restauracion {
  modo: 'COMPLETA' | 'MODULOS';
  modulos: string[];
  filasPorModulo: Record<string, number>;
  totalFilas: number;
  duracionMs: number;
}

export interface ProgramacionRespaldo {
  /** false si el plan de la empresa no incluye respaldos automáticos. */
  disponible: boolean;
  activo: boolean;
  frecuencia: 'DIARIA' | 'SEMANAL';
  hora: number;
  retener: number;
  ultimoRespaldo: string | null;
}

/** Respaldos de la empresa: generar, descargar, restaurar y programar los automáticos. */
@Injectable({ providedIn: 'root' })
export class RespaldosService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/respaldos`;

  modulos(): Observable<ModuloRespaldo[]> {
    return this.http.get<ModuloRespaldo[]>(`${this.baseUrl}/modulos`);
  }

  listar(): Observable<Respaldo[]> {
    return this.http.get<Respaldo[]>(this.baseUrl);
  }

  generar(modulos: string[]): Observable<Respaldo> {
    return this.http.post<Respaldo>(this.baseUrl, { modulos });
  }

  restaurar(id: number, modo: 'COMPLETA' | 'MODULOS', modulos: string[]): Observable<Restauracion> {
    return this.http.post<Restauracion>(`${this.baseUrl}/${id}/restaurar`, { modo, modulos });
  }

  descargar(id: number): Observable<Blob> {
    return this.http.get(`${this.baseUrl}/${id}/descargar`, { responseType: 'blob' });
  }

  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }

  programacion(): Observable<ProgramacionRespaldo> {
    return this.http.get<ProgramacionRespaldo>(`${this.baseUrl}/programacion`);
  }

  programar(datos: Pick<ProgramacionRespaldo, 'activo' | 'frecuencia' | 'hora' | 'retener'>): Observable<ProgramacionRespaldo> {
    return this.http.put<ProgramacionRespaldo>(`${this.baseUrl}/programacion`, datos);
  }
}

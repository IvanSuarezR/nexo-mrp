import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { MrpCorridaResponse, MrpMatrizFilaResponse } from '../../mrp/models/mrp.models';
import {
  FaltanteCriticoItem,
  InventarioProyectadoReportResponse,
} from '../models/reportes.models';

@Injectable({ providedIn: 'root' })
export class ReportesService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/reportes`;
  private readonly mrpUrl = `${environment.apiUrl}/api/mrp`;

  /**
   * Obtiene la lista de corridas MRP disponibles para seleccionar en el reporte.
   * GET /api/mrp/corridas
   */
  getCorridas(): Observable<MrpCorridaResponse[]> {
    return this.http.get<MrpCorridaResponse[]>(`${this.mrpUrl}/corridas`);
  }

  /**
   * Obtiene el reporte de inventario proyectado período a período (HU-38).
   * GET /api/reportes/inventario-proyectado?corridaId={id}&clasificacionAbc={...}&origen={...}
   */
  getInventarioProyectado(
    corridaId?: number | null,
    clasificacionAbc?: string,
    origen?: string,
    page?: number,
    size?: number
  ): Observable<InventarioProyectadoReportResponse> {
    let params = new HttpParams();
    if (corridaId != null) {
      params = params.set('corridaId', corridaId.toString());
    }
    if (clasificacionAbc?.trim()) {
      params = params.set('clasificacionAbc', clasificacionAbc.trim());
    }
    if (origen?.trim()) {
      params = params.set('origen', origen.trim());
    }
    if (page != null) {
      params = params.set('page', page.toString());
    }
    if (size != null) {
      params = params.set('size', size.toString());
    }

    return this.http.get<InventarioProyectadoReportResponse>(
      `${this.baseUrl}/inventario-proyectado`,
      { params }
    );
  }

  /**
   * Obtiene el reporte de faltantes críticos y riesgos de rotura de stock (HU-38).
   * GET /api/reportes/faltantes-criticos?corridaId={id}
   */
  getFaltantesCriticos(
    corridaId?: number | null,
    clasificacionAbc?: string,
    origen?: string,
    page?: number,
    size?: number
  ): Observable<FaltanteCriticoItem[]> {
    let params = new HttpParams();
    if (corridaId != null) {
      params = params.set('corridaId', corridaId.toString());
    }
    if (clasificacionAbc?.trim()) {
      params = params.set('clasificacionAbc', clasificacionAbc.trim());
    }
    if (origen?.trim()) {
      params = params.set('origen', origen.trim());
    }
    if (page != null) {
      params = params.set('page', page.toString());
    }
    if (size != null) {
      params = params.set('size', size.toString());
    }

    return this.http.get<FaltanteCriticoItem[]>(
      `${this.baseUrl}/faltantes-criticos`,
      { params }
    );
  }

  /**
   * Obtiene la matriz APICS completa de la corrida para contrastar necesidades brutas y recepciones.
   * GET /api/mrp/corridas/{id}/matriz
   */
  getMatrizCorrida(corridaId: number): Observable<MrpMatrizFilaResponse[]> {
    return this.http.get<MrpMatrizFilaResponse[]>(`${this.mrpUrl}/corridas/${corridaId}/matriz`);
  }

  /**
   * Exporta el reporte de inventario proyectado en formato binario Excel (.xlsx) o PDF (.pdf) (HU-40).
   * GET /api/reportes/inventario-proyectado/export?formato={xlsx|pdf}&corridaId={id}
   */
  exportarInventarioProyectado(
    corridaId?: number | null,
    formato: 'xlsx' | 'pdf' = 'xlsx',
    clasificacionAbc?: string,
    origen?: string
  ): Observable<Blob> {
    let params = new HttpParams().set('formato', formato);
    if (corridaId != null) {
      params = params.set('corridaId', corridaId.toString());
    }
    if (clasificacionAbc?.trim()) {
      params = params.set('clasificacionAbc', clasificacionAbc.trim());
    }
    if (origen?.trim()) {
      params = params.set('origen', origen.trim());
    }

    return this.http.get(`${this.baseUrl}/inventario-proyectado/export`, {
      params,
      responseType: 'blob',
    });
  }

  /**
   * Exporta el reporte de faltantes críticos en formato binario Excel o PDF (HU-40).
   * GET /api/reportes/faltantes-criticos/export?formato={xlsx|pdf}&corridaId={id}
   */
  exportarFaltantesCriticos(
    corridaId?: number | null,
    formato: 'xlsx' | 'pdf' = 'pdf',
    clasificacionAbc?: string,
    origen?: string
  ): Observable<Blob> {
    let params = new HttpParams().set('formato', formato);
    if (corridaId != null) {
      params = params.set('corridaId', corridaId.toString());
    }
    if (clasificacionAbc?.trim()) {
      params = params.set('clasificacionAbc', clasificacionAbc.trim());
    }
    if (origen?.trim()) {
      params = params.set('origen', origen.trim());
    }

    return this.http.get(`${this.baseUrl}/faltantes-criticos/export`, {
      params,
      responseType: 'blob',
    });
  }

  /**
   * Utilidad para descargar en el navegador un archivo binario tipo Blob (Excel o PDF).
   */
  descargarArchivo(blob: Blob, nombreArchivo: string): void {
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = nombreArchivo;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    window.URL.revokeObjectURL(url);
  }

  // =========================================================================
  // Métodos Nivel 2: Consultas Dinámicas QBE (Query By Example)
  // =========================================================================

  getMetadatosQbe(): Observable<import('../models/reportes.models').QbeEntidadMetadato[]> {
    return this.http.get<import('../models/reportes.models').QbeEntidadMetadato[]>(
      `${this.baseUrl}/qbe/metadatos`
    );
  }

  consultarQbe(
    request: import('../models/reportes.models').QbeConsultaRequest
  ): Observable<import('../models/reportes.models').QbeResultadoResponse> {
    return this.http.post<import('../models/reportes.models').QbeResultadoResponse>(
      `${this.baseUrl}/qbe/consultar`,
      request
    );
  }

  exportarQbeCsv(
    request: import('../models/reportes.models').QbeConsultaRequest
  ): Observable<Blob> {
    return this.http.post(`${this.baseUrl}/qbe/exportar`, request, {
      responseType: 'blob',
    });
  }

  interpretarQbe(
    prompt: string
  ): Observable<import('../models/reportes.models').QbeInterpretacionResponse> {
    return this.http.post<import('../models/reportes.models').QbeInterpretacionResponse>(
      `${this.baseUrl}/qbe/interpretar`,
      { prompt }
    );
  }

  // =========================================================================
  // Métodos Nivel 3: Tablero Analítico y Business Intelligence (BI)
  // =========================================================================

  getDashboardBi(): Observable<import('../models/reportes.models').BiDashboardResponse> {
    return this.http.get<import('../models/reportes.models').BiDashboardResponse>(
      `${this.baseUrl}/bi/dashboard`
    );
  }

  // =========================================================================
  // Métodos Nivel 4: Asistente de Reportes por Voz & IA
  // =========================================================================

  consultarAsistenteIa(
    pregunta: string
  ): Observable<import('../models/reportes.models').AsistenteIaConsultaResponse> {
    return this.http.post<import('../models/reportes.models').AsistenteIaConsultaResponse>(
      `${this.baseUrl}/asistente-ia/consultar`,
      { pregunta }
    );
  }
}

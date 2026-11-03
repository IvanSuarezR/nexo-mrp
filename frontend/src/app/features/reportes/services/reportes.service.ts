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
   * Obtiene el reporte de inventario proyectado período a período.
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
   * Obtiene el reporte de faltantes críticos y riesgos de rotura de stock.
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
   * Exporta el reporte de inventario proyectado en formato binario Excel (.xlsx) o PDF (.pdf).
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
   * Exporta el reporte de faltantes críticos en formato binario Excel o PDF.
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

  exportarQbe(
    request: import('../models/reportes.models').QbeConsultaRequest,
    formato: import('../models/reportes.models').FormatoExportacionQbe = 'csv'
  ): Observable<Blob> {
    return this.http.post(`${this.baseUrl}/qbe/exportar`, request, {
      params: { formato },
      responseType: 'blob',
    });
  }

  /** Preguntas de ejemplo armadas con los nombres reales de la empresa. */
  getSugerenciasQbe(): Observable<string[]> {
    return this.http.get<string[]>(`${this.baseUrl}/qbe/sugerencias`);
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

  // =========================================================================
  // Métodos: Catálogo de Reportes Generales con Filtros y Paginación
  // =========================================================================

  /**
   * Obtiene la lista de reportes disponibles en el catálogo del sistema.
   * GET /api/reportes/catalogo
   */
  getCatalogoReportes(): Observable<import('../models/reportes.models').CatalogoReporteItem[]> {
    return this.http.get<import('../models/reportes.models').CatalogoReporteItem[]>(
      `${this.baseUrl}/catalogo`
    );
  }

  /**
   * Consulta paginada del Kárdex de Movimientos de Inventario.
   * GET /api/reportes/catalogo/kardex-movimientos
   */
  getKardexMovimientos(params: {
    page?: number;
    size?: number;
    almacenId?: number | null;
    articuloId?: number | null;
    tipoMovimiento?: string;
    fechaInicio?: string;
    fechaFin?: string;
  }): Observable<import('../models/reportes.models').ReportePaginadoResponse<import('../models/reportes.models').KardexMovimientoItem>> {
    let httpParams = new HttpParams();
    if (params.page != null) httpParams = httpParams.set('page', params.page.toString());
    if (params.size != null) httpParams = httpParams.set('size', params.size.toString());
    if (params.almacenId != null) httpParams = httpParams.set('almacenId', params.almacenId.toString());
    if (params.articuloId != null) httpParams = httpParams.set('articuloId', params.articuloId.toString());
    if (params.tipoMovimiento?.trim()) httpParams = httpParams.set('tipoMovimiento', params.tipoMovimiento.trim());
    if (params.fechaInicio?.trim()) httpParams = httpParams.set('fechaInicio', params.fechaInicio.trim());
    if (params.fechaFin?.trim()) httpParams = httpParams.set('fechaFin', params.fechaFin.trim());

    return this.http.get<import('../models/reportes.models').ReportePaginadoResponse<import('../models/reportes.models').KardexMovimientoItem>>(
      `${this.baseUrl}/catalogo/kardex-movimientos`,
      { params: httpParams }
    );
  }

  /**
   * Consulta paginada del Catálogo de Artículos Valorizado ABC.
   * GET /api/reportes/catalogo/articulos-abc
   */
  getArticulosAbc(params: {
    page?: number;
    size?: number;
    clasificacionAbc?: string;
    tipo?: string;
    origen?: string;
    soloActivos?: boolean;
  }): Observable<import('../models/reportes.models').ReportePaginadoResponse<import('../models/reportes.models').ArticuloAbcReporteItem>> {
    let httpParams = new HttpParams();
    if (params.page != null) httpParams = httpParams.set('page', params.page.toString());
    if (params.size != null) httpParams = httpParams.set('size', params.size.toString());
    if (params.clasificacionAbc?.trim()) httpParams = httpParams.set('clasificacionAbc', params.clasificacionAbc.trim());
    if (params.tipo?.trim()) httpParams = httpParams.set('tipo', params.tipo.trim());
    if (params.origen?.trim()) httpParams = httpParams.set('origen', params.origen.trim());
    if (params.soloActivos != null) httpParams = httpParams.set('soloActivos', params.soloActivos.toString());

    return this.http.get<import('../models/reportes.models').ReportePaginadoResponse<import('../models/reportes.models').ArticuloAbcReporteItem>>(
      `${this.baseUrl}/catalogo/articulos-abc`,
      { params: httpParams }
    );
  }

  /**
   * Consulta paginada del Programa Maestro de Producción (MPS) y Cumplimiento.
   * GET /api/reportes/catalogo/mps-cumplimiento
   */
  getMpsCumplimiento(params: {
    page?: number;
    size?: number;
    anio?: number | null;
    articuloId?: number | null;
  }): Observable<import('../models/reportes.models').ReportePaginadoResponse<import('../models/reportes.models').MpsCumplimientoItem>> {
    let httpParams = new HttpParams();
    if (params.page != null) httpParams = httpParams.set('page', params.page.toString());
    if (params.size != null) httpParams = httpParams.set('size', params.size.toString());
    if (params.anio != null) httpParams = httpParams.set('anio', params.anio.toString());
    if (params.articuloId != null) httpParams = httpParams.set('articuloId', params.articuloId.toString());

    return this.http.get<import('../models/reportes.models').ReportePaginadoResponse<import('../models/reportes.models').MpsCumplimientoItem>>(
      `${this.baseUrl}/catalogo/mps-cumplimiento`,
      { params: httpParams }
    );
  }

  /**
   * Consulta paginada del Cartera de Pedidos de Clientes.
   * GET /api/reportes/catalogo/pedidos-clientes
   */
  getPedidosClientes(params: {
    page?: number;
    size?: number;
    estado?: string;
    cliente?: string;
  }): Observable<import('../models/reportes.models').ReportePaginadoResponse<import('../models/reportes.models').PedidoClienteReporteItem>> {
    let httpParams = new HttpParams();
    if (params.page != null) httpParams = httpParams.set('page', params.page.toString());
    if (params.size != null) httpParams = httpParams.set('size', params.size.toString());
    if (params.estado?.trim()) httpParams = httpParams.set('estado', params.estado.trim());
    if (params.cliente?.trim()) httpParams = httpParams.set('cliente', params.cliente.trim());

    return this.http.get<import('../models/reportes.models').ReportePaginadoResponse<import('../models/reportes.models').PedidoClienteReporteItem>>(
      `${this.baseUrl}/catalogo/pedidos-clientes`,
      { params: httpParams }
    );
  }

  /**
   * Exportación universal del catálogo de reportes generales (Excel o PDF).
   * GET /api/reportes/catalogo/exportar?codigoReporte={codigo}&formato={xlsx|pdf}&...
   */
  exportarReporteGeneral(
    codigo: string,
    formato: 'xlsx' | 'pdf',
    filtros: Record<string, any>
  ): Observable<Blob> {
    let httpParams = new HttpParams()
      .set('codigoReporte', codigo)
      .set('formato', formato);

    for (const [key, value] of Object.entries(filtros)) {
      if (value != null && value !== '') {
        httpParams = httpParams.set(key, String(value));
      }
    }

    return this.http.get(`${this.baseUrl}/catalogo/exportar`, {
      params: httpParams,
      responseType: 'blob',
    });
  }

  // =========================================================================
  // Métodos: Guardar y Reutilizar Consultas Dinámicas QBE
  // =========================================================================

  getConsultasQbeGuardadas(): Observable<import('../models/reportes.models').ConsultaQbeGuardadaItem[]> {
    return this.http.get<import('../models/reportes.models').ConsultaQbeGuardadaItem[]>(
      `${this.baseUrl}/qbe/consultas-guardadas`
    );
  }

  guardarConsultaQbe(
    request: import('../models/reportes.models').GuardarConsultaQbeRequest
  ): Observable<import('../models/reportes.models').ConsultaQbeGuardadaItem> {
    return this.http.post<import('../models/reportes.models').ConsultaQbeGuardadaItem>(
      `${this.baseUrl}/qbe/consultas-guardadas`,
      request
    );
  }

  eliminarConsultaQbe(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/qbe/consultas-guardadas/${id}`);
  }

  // =========================================================================
  // Métodos Analíticos para Toma de Decisiones (Catálogo de Reportes)
  // =========================================================================

  getAnaliticaInventario(corridaId?: number): Observable<import('../models/reportes.models').AnaliticaInventarioEvolucionDto> {
    let params = new HttpParams();
    if (corridaId != null) params = params.set('corridaId', corridaId.toString());
    return this.http.get<import('../models/reportes.models').AnaliticaInventarioEvolucionDto>(
      `${this.baseUrl}/catalogo/analitica/inventario`,
      { params }
    );
  }

  getAnaliticaParetoAbc(): Observable<import('../models/reportes.models').AnaliticaParetoAbcDto> {
    return this.http.get<import('../models/reportes.models').AnaliticaParetoAbcDto>(
      `${this.baseUrl}/catalogo/analitica/pareto-abc`
    );
  }

  getAnaliticaMpsCumplimiento(anio?: number): Observable<import('../models/reportes.models').AnaliticaMpsCumplimientoDto> {
    let params = new HttpParams();
    if (anio != null) params = params.set('anio', anio.toString());
    return this.http.get<import('../models/reportes.models').AnaliticaMpsCumplimientoDto>(
      `${this.baseUrl}/catalogo/analitica/mps-cumplimiento`,
      { params }
    );
  }

  getAnaliticaKardexFlujo(): Observable<import('../models/reportes.models').AnaliticaKardexFlujoDto> {
    return this.http.get<import('../models/reportes.models').AnaliticaKardexFlujoDto>(
      `${this.baseUrl}/catalogo/analitica/kardex-flujo`
    );
  }

  getAnaliticaCarteraPedidos(): Observable<import('../models/reportes.models').AnaliticaCarteraPedidosDto> {
    return this.http.get<import('../models/reportes.models').AnaliticaCarteraPedidosDto>(
      `${this.baseUrl}/catalogo/analitica/pedidos-servicio`
    );
  }
}


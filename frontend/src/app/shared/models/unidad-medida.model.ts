/**
 * Alineado con SettingsDtos.UnidadMedidaResponse del backend.
 * GET /api/unidades-medida
 * Colocado en shared/models porque es un catálogo de referencia
 * consumido por múltiples features (articulos, bom).
 */
export interface UnidadMedidaResponse {
  id: number;
  nombre: string;
  simbolo: string;
}

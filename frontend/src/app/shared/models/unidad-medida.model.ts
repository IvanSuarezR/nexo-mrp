/**
 * Alineado con SettingsDtos.UnidadMedidaResponse del backend.
 * GET /api/unidades-medida
 * Modelo propio del feature unidades-medida; lo consume articulos.
 */
export interface UnidadMedidaResponse {
  id: number;
  nombre: string;
  simbolo: string;
}

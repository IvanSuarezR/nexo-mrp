export interface ConfiguracionResponse {
  id: number;
  horizonteSemanas: number;
  unidadTiempoDefecto: string;
  moneda: string;
  creadoEn?: string;
  actualizadoEn?: string;
}

export interface UpdateConfiguracionRequest {
  horizonteSemanas: number;
  unidadTiempoDefecto: string;
  moneda: string;
}

/** Valores iniciales sembrados en la base de datos (semillas iniciales de la base de datos) */
export const VALORES_DEFECTO_CONFIGURACION: Readonly<UpdateConfiguracionRequest> = {
  horizonteSemanas: 12,
  unidadTiempoDefecto: 'SEMANA',
  moneda: 'BOB',
};

export interface OpcionCatalogo {
  value: string;
  label: string;
  descripcion?: string;
}

export const CATALOGO_UNIDADES_TIEMPO: readonly OpcionCatalogo[] = [
  { value: 'SEMANA', label: 'SEMANA (Semanas)', descripcion: 'Planificación por semanas (estándar MRP)' },
  { value: 'DIA', label: 'DIA (Días)', descripcion: 'Planificación diaria a corto plazo' },
  { value: 'MES', label: 'MES (Meses)', descripcion: 'Planificación mensual agregada' },
];

export const CATALOGO_MONEDAS: readonly OpcionCatalogo[] = [
  { value: 'BOB', label: 'BOB (Boliviano)', descripcion: 'Moneda de curso legal en Bolivia' },
  { value: 'USD', label: 'USD (Dólar estadounidense)', descripcion: 'Divisa internacional' },
  { value: 'EUR', label: 'EUR (Euro)', descripcion: 'Divisa europea' },
];

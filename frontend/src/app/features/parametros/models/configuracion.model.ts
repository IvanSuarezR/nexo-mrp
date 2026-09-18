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

export interface CalendarioResponse {
  id: number;
  fecha: string; // YYYY-MM-DD
  esLaborable: boolean;
  motivoNoLaborable: string | null;
}

export interface CreateCalendarioRequest {
  fecha: string;
  esLaborable: boolean;
  motivoNoLaborable?: string | null;
}

export interface UpdateCalendarioRequest {
  esLaborable: boolean;
  motivoNoLaborable?: string | null;
}

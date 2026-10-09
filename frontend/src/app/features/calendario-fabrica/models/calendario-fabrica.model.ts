export interface CalendarioResponse {
  id: number;
  fecha: string; // YYYY-MM-DD
  esLaborable: boolean;
  motivoNoLaborable: string | null;
}

export interface CreateCalendarioRequest {
  fecha: string; // YYYY-MM-DD
  esLaborable: boolean;
  motivoNoLaborable?: string | null;
}

export interface UpdateCalendarioRequest {
  esLaborable: boolean;
  motivoNoLaborable?: string | null;
}

export type VistaCalendario = 'mes' | 'semana' | 'lista';

export interface DiaCalendarioCell {
  fechaIso: string; // YYYY-MM-DD
  fecha: Date;
  numeroDia: number;
  esDelMes: boolean;
  esHoy: boolean;
  esFinDeSemana: boolean; // Sábado (6) o Domingo (0)
  esLaborable: boolean; // Si tiene excepción usa registro.esLaborable; si no, !esFinDeSemana
  tieneExcepcion: boolean;
  registro?: CalendarioResponse;
  motivo?: string | null;
}

export interface ResumenMes {
  diasLaborales: number;
  diasNoLaborables: number;
  finesDeSemana: number;
}

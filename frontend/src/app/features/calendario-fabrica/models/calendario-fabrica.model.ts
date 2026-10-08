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

export type TipoFiltroCalendario = 'TODOS' | 'LABORABLES' | 'NO_LABORABLES';

export interface DiaCalendarioGrid {
  fechaIso: string; // YYYY-MM-DD
  numeroDia: number;
  esDelMes: boolean;
  esHoy: boolean;
  esLaborable: boolean;
  motivo: string | null;
  registroId: number | null;
  tieneRegistro: boolean;
}

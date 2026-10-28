export interface ConsumoRecursoResumen {
  usados: number;
  limite: number | null;
  ilimitado: boolean;
}

export interface SuscripcionResumenResponse {
  plan: {
    id: number;
    nombre: string;
    maxUsuarios: number | null;
    modulos?: string[];
  };
  estado: string;
  usuarios: ConsumoRecursoResumen;
}

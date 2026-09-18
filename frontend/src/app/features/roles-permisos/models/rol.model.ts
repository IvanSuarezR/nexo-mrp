export interface PermisoResponse {
  id: number;
  modulo: string;
  accion: string;
  authority: string;
}

export interface RolResponse {
  id: number;
  nombre: string;
  permisos: PermisoResponse[];
}

export interface UbicacionResponse {
  id: number;
  idAlmacen: number;
  nombreAlmacen: string;
  nombre: string;
}

export interface CreateUbicacionRequest {
  nombre: string;
}

export interface UpdateUbicacionRequest {
  nombre: string;
}

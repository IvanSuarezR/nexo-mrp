/**
 * Modelo de Almacén alineado estrictamente con el backend de Spring Boot:
 * - InventoryDtos.AlmacenResponse: (Long id, String nombre, boolean activo)
 * - InventoryDtos.CreateAlmacenRequest: (@NotBlank @Size(max = 100) String nombre)
 * - InventoryDtos.UpdateAlmacenRequest: (@NotBlank @Size(max = 100) String nombre, Boolean activo)
 */

export interface Almacen {
  id: number;
  nombre: string;
  activo: boolean;
}

export type AlmacenResponse = Almacen;

export interface CreateAlmacenRequest {
  nombre: string;
}

export type CreateAlmacenDto = CreateAlmacenRequest;

export interface UpdateAlmacenRequest {
  nombre: string;
  activo: boolean;
}

export type UpdateAlmacenDto = UpdateAlmacenRequest;

export interface AlmacenFiltros {
  search?: string;
  estado?: 'ACTIVO' | 'INACTIVO' | '';
}

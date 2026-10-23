/** Respuesta de GET /api/saas/planes */
export interface PlanSuscripcionResponse {
  id: number;
  nombre: string;
  maxUsuarios: number | null;
  maxArticulos: number | null;
  maxAlmacenes: number | null;
  backupsAutomaticos: boolean;
  reportesVozIa: boolean;
  precioMensual: number;
}

/** Body de POST /api/saas/registro */
export interface RegistroEmpresaRequest {
  nit: string;
  razonSocial: string;
  tipoRubro?: string;
  planId: number;
  metodoPago: string;
  referenciaPago: string;
  adminNombre: string;
  adminApellido: string;
  adminEmail: string;
  adminPassword: string;
  adminTelefono?: string;
}

/** Elemento de consumo de recurso dentro de MiSuscripcionResponse */
export interface ConsumoRecursoDto {
  usados: number;
  limite: number | null;
  ilimitado: boolean;
}

/** Respuesta de GET /api/saas/mi-suscripcion */
export interface MiSuscripcionResponse {
  plan: PlanSuscripcionResponse;
  estado: string;
  fechaInicio: string;
  fechaFin: string;
  diasRestantes: number;
  usuarios: ConsumoRecursoDto;
  articulos: ConsumoRecursoDto;
  almacenes: ConsumoRecursoDto;
}

/** Opciones de método de pago presentadas al usuario */
export const METODOS_PAGO = [
  { label: 'Tarjeta de Crédito/Débito', value: 'TARJETA' },
  { label: 'QR (código de pago)', value: 'QR' },
  { label: 'Transferencia Bancaria', value: 'TRANSFERENCIA' },
] as const;

export type MetodoPago = (typeof METODOS_PAGO)[number]['value'];

/** Respuesta de GET /api/saas/planes */
export interface PlanSuscripcionResponse {
  id: number;
  nombre: string;
  descripcion?: string;
  maxUsuarios: number | null;
  maxArticulos: number | null;
  maxAlmacenes: number | null;
  backupsAutomaticos: boolean;
  reportesVozIa: boolean;
  precioMensual: number;
  precioAnual?: number;
  caracteristicas?: string[];
  modulos?: string[];
}

/** Body de POST /api/saas/registro */
export interface RegistroEmpresaRequest {
  razonSocial: string;
  nit: string;
  ciudad?: string;
  correoEmpresa?: string;
  telefonoEmpresa?: string;
  tipoRubro?: string;
  planId: number;
  periodicidad: 'MENSUAL' | 'ANUAL';
  adminNombre: string;
  adminApellido: string;
  adminEmail: string;
  adminPassword: string;
  adminTelefono?: string;
  metodoPago: string;
  comprobantePago: string;
  referenciaPago?: string;
  paymentIntentId?: string;
  codigoEmpresa?: string;
  dominioSlug?: string;
  // Campos del cuestionario de Onboarding fabril
  rubro?: string;
  diasLaborales?: number;
  turnosTrabajo?: number;
  horizonteSemanas?: number;
  tipoManufactura?: string;
}

/** Respuesta de GET /api/saas/mi-onboarding */
export interface CuestionarioOnboardingResponse {
  id: number;
  idEmpresa: number;
  rubro: string;
  diasLaborales: number;
  turnosTrabajo: number;
  horizonteSemanas: number;
  tipoManufactura: string;
  tamanoPersonal?: string;
}

/** Elemento de consumo de recurso dentro de MiSuscripcionResponse */
export interface ConsumoRecursoDto {
  usados: number;
  limite: number | null;
  ilimitado: boolean;
}

export interface SolicitudUpgradeResponse {
  id: number;
  planSolicitadoId: number;
  planSolicitadoNombre: string;
  periodicidad: PeriodicidadSaas;
  monto: number;
  metodoPago: 'QR' | 'TRANSFERENCIA';
  referenciaPago: string;
  estado: 'PENDIENTE_VERIFICACION' | 'APROBADA' | 'RECHAZADA';
  fechaSolicitud: string;
  fechaResolucion?: string | null;
  motivoRechazo?: string | null;
}

/** Respuesta de GET /api/saas/mi-suscripcion */
export interface MiSuscripcionResponse {
  plan: PlanSuscripcionResponse;
  estado: string;
  periodicidad?: string;
  fechaInicio: string;
  fechaFin: string | null;
  diasRestantes: number | null;
  usuarios: ConsumoRecursoDto;
  articulos: ConsumoRecursoDto;
  almacenes: ConsumoRecursoDto;
  solicitudUpgradePendiente?: SolicitudUpgradeResponse | null;
}

export type PeriodicidadSaas = 'MENSUAL' | 'ANUAL';

export type MetodoPagoSaas = 'TARJETA' | 'QR' | 'TRANSFERENCIA';

export interface CrearPaymentIntentRequest {
  planId: number;
  periodicidad: PeriodicidadSaas;
  /** Obligatorio en el registro público (sin sesión). */
  email?: string;
}

export interface InfoPagoQrResponse {
  monto: number;
  moneda: string;
  banco: string;
  numeroCuenta: string;
  titular: string;
  glosa: string;
  qrPayload: string;
}

export interface PaymentIntentResponse {
  paymentIntentId: string;
  clientSecret: string;
  amount: number;
  currency: string;
  simulated: boolean;
  publicKey: string;
}

export interface StripeConfigResponse {
  simulated: boolean;
  publicKey: string;
  currency: string;
}

export interface UpgradePlanRequest {
  nuevoPlanId: number;
  periodicidad: PeriodicidadSaas;
  metodoPago: MetodoPagoSaas;
  paymentIntentId?: string;
  comprobantePago?: string;
}

export interface TenantResumenDto {
  idEmpresa: number;
  razonSocial: string;
  nit: string | null;
  ciudad?: string | null;
  correoContacto?: string | null;
  telefono?: string | null;
  fechaRegistro: string | null;
  adminNombre: string | null;
  adminEmail: string | null;
  planActual: string | null;
  periodicidad: string | null;
  estadoSuscripcion: string;
  fechaVencimiento: string | null;
  totalUsuarios: number;
  totalArticulos: number;
  solicitudUpgradePendiente?: SolicitudUpgradeResponse | null;
}

export interface ConteoPlataforma {
  clave: string;
  empresas: number;
}

/** Indicadores globales de la plataforma (respetan los filtros aplicados). */
export interface ReportePlataformaResponse {
  fecha: string;
  empresas: number;
  empresasActivas: number;
  usuarios: number;
  articulos: number;
  ingresoMensualEstimado: number;
  vencenEn30Dias: number;
  nuevasEn30Dias: number;
  porPlan: ConteoPlataforma[];
  porEstado: ConteoPlataforma[];
}

export interface FiltroReportePlataforma {
  plan?: string;
  estado?: string;
  texto?: string;
}

export interface CambiarEstadoTenantRequest {
  nuevoEstado: 'ACTIVA' | 'VENCIDA' | 'CANCELADA' | 'SUSPENDIDA';
  motivo: string;
}

/** Opciones de método de pago presentadas al usuario */
export const METODOS_PAGO = [
  { label: 'Tarjeta de Crédito/Débito', value: 'TARJETA' },
  { label: 'QR (código de pago)', value: 'QR' },
  { label: 'Transferencia Bancaria', value: 'TRANSFERENCIA' },
] as const;

export type MetodoPago = (typeof METODOS_PAGO)[number]['value'];

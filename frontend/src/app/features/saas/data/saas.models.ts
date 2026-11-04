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

/** Recursos usados frente al límite del plan; limite null es ilimitado. */
export interface UsoRecursoDto {
  recurso: 'USUARIOS' | 'ALMACENES' | 'ARTICULOS';
  usados: number;
  limite: number | null;
}

export interface SuscripcionDetalleDto {
  idSuscripcion: number;
  idPlan: number | null;
  plan: string | null;
  periodicidad: PeriodicidadSaas | null;
  estado: string;
  estadoPago: string | null;
  fechaInicio: string | null;
  fechaFin: string | null;
  metodoPago: string | null;
  montoPagado: number | null;
  referenciaPago: string | null;
}

export interface MovimientoSuscripcionDto {
  id: number;
  fecha: string;
  accion: string;
  estadoAnterior: string | null;
  estadoNuevo: string | null;
  estadoPagoNuevo: string | null;
  motivo: string | null;
  ipOrigen: string | null;
}

/** Ficha de una empresa en la consola del Super Admin. */
export interface TenantDetalleDto {
  resumen: TenantResumenDto;
  codigoEmpresa: string | null;
  rubro: string | null;
  suscripcion: SuscripcionDetalleDto | null;
  uso: UsoRecursoDto[];
  modulos: string[];
  historial: MovimientoSuscripcionDto[];
  solicitudes: SolicitudUpgradeResponse[];
}

export interface MiembroEmpresaDto {
  id: number;
  nombre: string;
  apellido: string;
  email: string;
  telefono: string | null;
  activo: boolean;
  roles: string[];
  creadoEn: string | null;
  nivel: 'SUPER_ADMIN' | 'ADMIN' | 'USUARIO';
}

export interface ModificarSuscripcionRequest {
  planId: number;
  periodicidad: PeriodicidadSaas;
  fechaFin: string | null;
  motivo: string;
}

export interface EnlaceRecuperacionDto {
  enlace: string;
  venceEn: string;
}

/** Plan en la consola del Super Admin: incluye los retirados y cuántas empresas lo usan. */
export interface PlanAdmin {
  id: number;
  nombre: string;
  descripcion: string;
  maxUsuarios: number | null;
  maxAlmacenes: number | null;
  maxArticulos: number | null;
  precioMensual: number;
  precioAnual: number;
  backupsAutomaticos: boolean;
  activo: boolean;
  modulos: string[];
  empresas: number;
}

export interface GuardarPlanRequest {
  nombre: string | null;
  descripcion: string;
  maxUsuarios: number | null;
  maxAlmacenes: number | null;
  maxArticulos: number | null;
  precioMensual: number;
  precioAnual: number;
  backupsAutomaticos: boolean;
  activo: boolean;
  modulos: string[];
}

export interface ModuloPlan {
  codigo: string;
  nombre: string;
  descripcion: string;
}

export interface AjustesPlataforma {
  banco: string;
  cuenta: string;
  titular: string;
  aprobarComprobantes: boolean;
  registroAbierto: boolean;
  avisoTexto: string;
  avisoTipo: 'INFO' | 'ALERTA';
  correoSoporte: string;
}

export interface ServicioPlataforma {
  nombre: string;
  activo: boolean;
  detalle: string;
  comoCambiarlo: string;
}

export interface AjustesResponse {
  ajustes: AjustesPlataforma;
  monedaCobro: string;
  servicios: ServicioPlataforma[];
}

/** Lo que cualquiera ve de los ajustes de la plataforma. */
export interface PlataformaPublica {
  avisoTexto: string;
  avisoTipo: 'INFO' | 'ALERTA';
  registroAbierto: boolean;
  correoSoporte: string;
}

export interface MovimientoPago {
  id: number;
  fecha: string;
  idEmpresa: number;
  empresa: string;
  accion: string;
  estadoNuevo: string;
  estadoPagoNuevo: string | null;
  detalle: string | null;
}

export interface CrearEmpresaRequest {
  razonSocial: string;
  nit: string;
  tipoRubro: string;
  ciudad: string;
  correoEmpresa: string;
  telefonoEmpresa: string;
  planId: number | null;
  periodicidad: PeriodicidadSaas;
  fechaFin: string | null;
  adminNombre: string;
  adminApellido: string;
  adminEmail: string;
  adminPassword: string;
  adminTelefono: string;
  motivo: string;
}

export interface EditarEmpresaRequest {
  razonSocial: string;
  nit: string;
  tipoRubro: string;
  ciudad: string;
  correoContacto: string;
  telefono: string;
}

export interface RolEmpresa {
  id: number;
  nombre: string;
  propio: boolean;
}

export interface GuardarMiembroRequest {
  nombre: string;
  apellido: string;
  email: string;
  telefono: string | null;
  password: string | null;
  passwordConfirmation: string | null;
  rolIds: number[];
}

/** Rubros que se eligen al registrar una empresa. */
export const RUBROS_EMPRESA = [
  { value: 'MANUFACTURA_GENERAL', label: 'Manufactura general' },
  { value: 'ALIMENTOS_BEBIDAS', label: 'Alimentos y bebidas' },
  { value: 'MADERA_MUEBLES', label: 'Madera y muebles' },
  { value: 'TEXTIL_CONFECCION', label: 'Textil y confección' },
  { value: 'METALMECANICA', label: 'Metalmecánica' },
  { value: 'QUIMICA_COSMETICA', label: 'Química y cosmética' },
  { value: 'ELECTRONICA_ENSAMBLAGE', label: 'Electrónica y ensamblaje' },
];

/** Nombre legible de los módulos del plan. */
export const NOMBRE_MODULO: Record<string, string> = {
  CATALOGO: 'Catálogo de artículos',
  PRODUCCION_BASICA: 'Estructuras (BOM)',
  INVENTARIOS: 'Inventario',
  NOTIFICACIONES: 'Alertas',
  RESPALDOS: 'Respaldos',
  DEMANDA_PEDIDOS: 'Pedidos de clientes',
  PROVEEDORES: 'Proveedores',
  MPS: 'Plan maestro (MPS y ATP)',
  MOTOR_MRP: 'Cálculo MRP',
  REPORTES: 'Reportes, QBE y tablero BI',
  REPORTES_IA: 'Reportes en lenguaje natural y por voz',
};

/** Nombre legible de un plan: BASICO → Básico. */
export function nombrePlan(codigo: string | null | undefined): string {
  const limpio = (codigo ?? '').trim().toUpperCase();
  const conocidos: Record<string, string> = {
    GRATIS: 'Gratis',
    BASICO: 'Básico',
    INTERMEDIO: 'Intermedio',
    AVANZADO: 'Avanzado',
  };
  if (!limpio) return 'Sin plan';
  return conocidos[limpio] ?? limpio.charAt(0) + limpio.slice(1).toLowerCase().replaceAll('_', ' ');
}

/** Estado de la suscripción en palabras. */
export function estadoSuscripcion(codigo: string | null | undefined): string {
  const estados: Record<string, string> = {
    ACTIVA: 'Activa',
    PENDIENTE_VERIFICACION: 'Pago por verificar',
    SUSPENDIDA: 'Suspendida',
    CANCELADA: 'Cancelada',
    VENCIDA: 'Vencida',
    SIN_SUSCRIPCION: 'Sin suscripción',
    APROBADA: 'Aprobada',
    RECHAZADA: 'Rechazada',
    PAGADO: 'Pagado',
    RECHAZADO: 'Rechazado',
  };
  return estados[codigo ?? ''] ?? (codigo ?? '—');
}

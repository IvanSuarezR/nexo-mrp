/** Registro de la bitácora de auditoría tal como lo devuelve /api/auditoria. */
export interface RegistroBitacora {
  id: number;
  fecha: string;
  usuario: string | null;
  ip: string;
  agente: string | null;
  metodo: string;
  ruta: string;
  operacion: string;
  accion: string | null;
  entidad: string | null;
  idEntidad: string | null;
  resultado: number;
  datos: string | null;
  hash: string;
}

export interface PaginaBitacora {
  registros: RegistroBitacora[];
  total: number;
  pagina: number;
  tamano: number;
  /** true si además se escriben archivos cifrados en el bucket. */
  archivosCifrados: boolean;
}

export interface VerificacionBitacora {
  integra: boolean;
  registrosVerificados: number;
  registroRoto: number | null;
  detalle: string;
}

export interface FiltroBitacora {
  usuario?: string;
  operacion?: string;
  ip?: string;
  resultado?: '' | 'EXITO' | 'ERROR';
  desde?: string;
  hasta?: string;
}

/** Operaciones que registra el servidor, con su etiqueta para la interfaz. */
export const OPERACIONES_BITACORA: { value: string; label: string }[] = [
  { value: 'CREAR', label: 'Crear' },
  { value: 'ACTUALIZAR', label: 'Actualizar' },
  { value: 'MODIFICAR', label: 'Modificar' },
  { value: 'ELIMINAR', label: 'Eliminar o desactivar' },
  { value: 'INICIO_SESION', label: 'Inicio de sesión' },
  { value: 'INICIO_SESION_FALLIDO', label: 'Inicio de sesión fallido' },
  { value: 'CIERRE_SESION', label: 'Cierre de sesión' },
  { value: 'ACCESO_DENEGADO', label: 'Acceso denegado' },
  { value: 'NO_AUTENTICADO', label: 'Sin autenticación' },
  { value: 'CONSULTA_BITACORA', label: 'Consulta de la bitácora' },
  { value: 'VERIFICACION_BITACORA', label: 'Verificación de la bitácora' },
  { value: 'DESBLOQUEO_BITACORA', label: 'Apertura de bitácoras con la clave' },
  { value: 'LECTURA_CAJA_NEGRA', label: 'Lectura de la caja negra' },
];

/** Etiqueta legible de una operación; si es nueva, el código sin guiones bajos. */
export function etiquetaOperacionBitacora(codigo: string): string {
  return OPERACIONES_BITACORA.find((o) => o.value === codigo)?.label ?? codigo.replaceAll('_', ' ').toLowerCase();
}

/** Pase que entrega el servidor al abrir las bitácoras con su clave (vale 30 minutos). */
export interface PaseBitacora {
  pase: string;
  venceEn: string;
}

export interface ArchivoCajaNegra {
  nombre: string;
  tamano: number;
  actualizado: string;
  registros: number;
  ilegibles: number;
}

/** COINCIDE: la base guarda lo mismo que el archivo; DIFERENTE: cambió; FALTA_EN_BASE: se borró. */
export type EstadoCajaNegra = 'COINCIDE' | 'DIFERENTE' | 'FALTA_EN_BASE';

export interface RegistroCajaNegra {
  id: number;
  fecha: string | null;
  usuario: string | null;
  ip: string | null;
  metodo: string | null;
  ruta: string | null;
  operacion: string | null;
  resultado: number;
  hash: string;
  estado: EstadoCajaNegra;
}

export interface CajaNegraBitacora {
  archivos: ArchivoCajaNegra[];
  registros: RegistroCajaNegra[];
  coinciden: number;
  diferentes: number;
  faltanEnBase: number;
  lineasIlegibles: number;
  truncado: boolean;
}

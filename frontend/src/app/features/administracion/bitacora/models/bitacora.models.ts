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
];

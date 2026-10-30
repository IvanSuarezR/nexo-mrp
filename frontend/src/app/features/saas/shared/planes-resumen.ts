import { PlanSuscripcionResponse, nombrePlan } from '../data/saas.models';

/** Nombre corto de cada módulo para las tarjetas de los planes. */
const MODULO_CORTO: Record<string, string> = {
  CATALOGO: 'Catálogo con clasificación ABC',
  PRODUCCION_BASICA: 'Estructuras de producto (BOM)',
  INVENTARIOS: 'Inventario, movimientos y kárdex',
  NOTIFICACIONES: 'Alertas de stock bajo',
  DEMANDA_PEDIDOS: 'Pedidos de clientes',
  PROVEEDORES: 'Proveedores y precios',
  MPS: 'Plan maestro y promesa de entrega (ATP)',
  MOTOR_MRP: 'Cálculo MRP con órdenes sugeridas',
  REPORTES: 'Reportes, consultas QBE y tablero BI',
  REPORTES_IA: 'Reportes por voz con IA',
};

/** Descripción completa de cada módulo para la comparación detallada. */
const MODULO_DETALLE: { codigo: string; texto: string }[] = [
  { codigo: 'CATALOGO', texto: 'Catálogo de artículos con clasificación ABC' },
  { codigo: 'PRODUCCION_BASICA', texto: 'Listas de materiales (BOM) con explosión e implosión' },
  { codigo: 'INVENTARIOS', texto: 'Almacenes, ubicaciones, movimientos y kárdex' },
  { codigo: 'NOTIFICACIONES', texto: 'Alertas de stock bajo y de excepciones' },
  { codigo: 'DEMANDA_PEDIDOS', texto: 'Pedidos de clientes con fecha comprometida' },
  { codigo: 'PROVEEDORES', texto: 'Proveedores y artículos que suministran' },
  { codigo: 'MPS', texto: 'Plan maestro de producción y promesa de entrega (ATP)' },
  { codigo: 'MOTOR_MRP', texto: 'Cálculo MRP con políticas de lote, excepciones y pegging' },
  { codigo: 'REPORTES', texto: 'Reportes, consultas QBE y tablero BI con Excel y PDF' },
  { codigo: 'REPORTES_IA', texto: 'Consultas de reportes en lenguaje natural y por voz' },
];

/** Lo que trae cualquier plan: se dice una vez y no se repite en cada tarjeta. */
export const INCLUIDO_EN_TODOS = [
  'Roles y permisos por módulo',
  'Bitácora de auditoría',
  'Personalización de colores, logo e idioma',
  'App móvil con escáner',
];

export interface LimitePlan {
  icono: string;
  texto: string;
}

export interface ResumenPlan {
  plan: PlanSuscripcionResponse;
  nombre: string;
  /** Plan anterior (por precio) del que hereda todo; null en el primero. */
  anterior: string | null;
  limites: LimitePlan[];
  /** Lo que agrega frente al plan anterior (o todo lo que trae, si es el primero). */
  novedades: string[];
  gratis: boolean;
}

export interface FilaComparacion {
  grupo: string;
  texto: string;
  /** Un valor por plan: true/false (incluido o no) o un texto (límites). */
  valores: (boolean | string)[];
}

/** Planes ordenados del más barato al más caro. */
export function ordenarPlanes(planes: PlanSuscripcionResponse[]): PlanSuscripcionResponse[] {
  return [...planes].sort((a, b) => (a.precioMensual ?? 0) - (b.precioMensual ?? 0));
}

function limite(valor: number | null, singular: string, plural: string): string {
  if (valor == null) return `${plural.charAt(0).toUpperCase()}${plural.slice(1)} ilimitados`;
  return `${valor.toLocaleString('es-BO')} ${valor === 1 ? singular : plural}`;
}

function modulosCortos(plan: PlanSuscripcionResponse, excluir: Set<string>): string[] {
  return MODULO_DETALLE.filter((m) => plan.modulos?.includes(m.codigo) && !excluir.has(m.codigo)).map(
    (m) => MODULO_CORTO[m.codigo] ?? m.texto,
  );
}

/**
 * Tarjeta de cada plan con solo lo que importa al elegir: sus límites y lo que agrega frente al plan
 * anterior ("Todo lo de Básico, más: …"). Lo que traen todos los planes va aparte, una sola vez.
 */
export function resumirPlanes(planes: PlanSuscripcionResponse[]): ResumenPlan[] {
  const ordenados = ordenarPlanes(planes);
  return ordenados.map((plan, indice) => {
    const previo = indice > 0 ? ordenados[indice - 1] : null;
    const novedades = modulosCortos(plan, new Set(previo?.modulos ?? []));
    if (plan.backupsAutomaticos && !previo?.backupsAutomaticos) {
      novedades.push('Respaldos automáticos');
    } else if (!previo && plan.modulos?.includes('RESPALDOS')) {
      novedades.push('Respaldos manuales');
    }
    return {
      plan,
      nombre: nombrePlan(plan.nombre),
      anterior: previo ? nombrePlan(previo.nombre) : null,
      limites: [
        { icono: 'pi-users', texto: limite(plan.maxUsuarios, 'usuario', 'usuarios') },
        { icono: 'pi-building', texto: limite(plan.maxAlmacenes, 'almacén', 'almacenes') },
        { icono: 'pi-box', texto: limite(plan.maxArticulos, 'artículo', 'artículos') },
      ],
      novedades,
      gratis: !plan.precioMensual,
    };
  });
}

/** Tabla completa para quien quiere ver cada plan en detalle. */
export function compararPlanes(planes: PlanSuscripcionResponse[]): FilaComparacion[] {
  const ordenados = ordenarPlanes(planes);
  const filas: FilaComparacion[] = [
    {
      grupo: 'Capacidad',
      texto: 'Usuarios',
      valores: ordenados.map((p) => (p.maxUsuarios == null ? 'Ilimitados' : p.maxUsuarios.toLocaleString('es-BO'))),
    },
    {
      grupo: 'Capacidad',
      texto: 'Almacenes',
      valores: ordenados.map((p) => (p.maxAlmacenes == null ? 'Ilimitados' : p.maxAlmacenes.toLocaleString('es-BO'))),
    },
    {
      grupo: 'Capacidad',
      texto: 'Artículos',
      valores: ordenados.map((p) => (p.maxArticulos == null ? 'Ilimitados' : p.maxArticulos.toLocaleString('es-BO'))),
    },
  ];
  for (const modulo of MODULO_DETALLE) {
    filas.push({ grupo: 'Módulos', texto: modulo.texto, valores: ordenados.map((p) => !!p.modulos?.includes(modulo.codigo)) });
  }
  filas.push({ grupo: 'Módulos', texto: 'Respaldos manuales con restauración por módulo', valores: ordenados.map((p) => !!p.modulos?.includes('RESPALDOS')) });
  filas.push({ grupo: 'Módulos', texto: 'Respaldos automáticos programados', valores: ordenados.map((p) => p.backupsAutomaticos) });
  for (const texto of INCLUIDO_EN_TODOS) {
    filas.push({ grupo: 'En todos los planes', texto, valores: ordenados.map(() => true) });
  }
  return filas;
}

/** Precio que se cobra en la periodicidad elegida. */
export function precioPlan(plan: PlanSuscripcionResponse, periodicidad: 'MENSUAL' | 'ANUAL'): number {
  return periodicidad === 'ANUAL' ? (plan.precioAnual ?? plan.precioMensual * 10) : plan.precioMensual;
}

/** Ahorro anual frente a pagar doce meses. */
export function ahorroAnual(plan: PlanSuscripcionResponse): number {
  return Math.max(0, plan.precioMensual * 12 - precioPlan(plan, 'ANUAL'));
}

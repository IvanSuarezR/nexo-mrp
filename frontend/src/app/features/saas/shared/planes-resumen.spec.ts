import { describe, expect, it } from 'vitest';
import { PlanSuscripcionResponse } from '../data/saas.models';
import { INCLUIDO_EN_TODOS, compararPlanes, precioPlan, resumirPlanes } from './planes-resumen';

const BASE = ['CATALOGO', 'PRODUCCION_BASICA', 'INVENTARIOS', 'NOTIFICACIONES', 'RESPALDOS'];
const planes: PlanSuscripcionResponse[] = [
  { id: 3, nombre: 'INTERMEDIO', precioMensual: 49, precioAnual: 470.4, maxUsuarios: 40, maxAlmacenes: 15, maxArticulos: 10000,
    backupsAutomaticos: true, reportesVozIa: false, modulos: [...BASE, 'DEMANDA_PEDIDOS', 'PROVEEDORES', 'MPS', 'MOTOR_MRP', 'REPORTES'] },
  { id: 1, nombre: 'GRATIS', precioMensual: 0, maxUsuarios: 5, maxAlmacenes: 2, maxArticulos: 300,
    backupsAutomaticos: false, reportesVozIa: false, modulos: BASE },
  { id: 2, nombre: 'BASICO', precioMensual: 19, precioAnual: 182.4, maxUsuarios: 15, maxAlmacenes: 5, maxArticulos: 2000,
    backupsAutomaticos: true, reportesVozIa: false, modulos: [...BASE, 'DEMANDA_PEDIDOS', 'PROVEEDORES'] },
  { id: 4, nombre: 'AVANZADO', precioMensual: 99, precioAnual: 950.4, maxUsuarios: null, maxAlmacenes: 50, maxArticulos: null,
    backupsAutomaticos: true, reportesVozIa: true,
    modulos: [...BASE, 'DEMANDA_PEDIDOS', 'PROVEEDORES', 'MPS', 'MOTOR_MRP', 'REPORTES', 'REPORTES_IA'] },
];

describe('resumen de los planes', () => {
  it('ordena por precio y cada tarjeta dice solo lo que agrega frente al plan anterior', () => {
    const [gratis, basico, intermedio, avanzado] = resumirPlanes(planes);
    expect([gratis.nombre, basico.nombre, intermedio.nombre, avanzado.nombre]).toEqual([
      'Gratis', 'Básico', 'Intermedio', 'Avanzado',
    ]);
    expect(gratis.anterior).toBeNull();
    expect(gratis.novedades).toContain('Respaldos manuales');
    expect(basico.anterior).toBe('Gratis');
    expect(basico.novedades).toEqual(['Pedidos de clientes', 'Proveedores y precios', 'Respaldos automáticos']);
    expect(intermedio.novedades).toEqual([
      'Plan maestro y promesa de entrega (ATP)',
      'Cálculo MRP con órdenes sugeridas',
      'Reportes, consultas QBE y tablero BI',
    ]);
    expect(avanzado.novedades).toEqual(['Reportes por voz con IA']);
    expect(avanzado.limites[0].texto).toBe('Usuarios ilimitados');
  });

  it('lo que traen todos los planes no se repite en las tarjetas', () => {
    for (const resumen of resumirPlanes(planes)) {
      for (const comun of INCLUIDO_EN_TODOS) {
        expect(resumen.novedades).not.toContain(comun);
      }
    }
  });

  it('la comparación detallada marca cada módulo por plan', () => {
    const filas = compararPlanes(planes);
    const mrp = filas.find((f) => f.texto.startsWith('Cálculo MRP'));
    expect(mrp?.valores).toEqual([false, false, true, true]);
    expect(filas.find((f) => f.texto === 'Usuarios')?.valores).toEqual(['5', '15', '40', 'Ilimitados']);
    expect(filas.filter((f) => f.grupo === 'En todos los planes').every((f) => f.valores.every(Boolean))).toBe(true);
  });

  it('el precio anual usa el precio del plan y, si falta, diez meses', () => {
    expect(precioPlan(planes[2], 'ANUAL')).toBe(182.4);
    expect(precioPlan({ ...planes[2], precioAnual: undefined }, 'ANUAL')).toBe(190);
    expect(precioPlan(planes[2], 'MENSUAL')).toBe(19);
  });
});

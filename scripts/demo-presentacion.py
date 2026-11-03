"""Carga la fábrica de muebles de la demostración en una empresa ya registrada de un servidor local.

Muebles Chiquitanos debe existir con un plan con planificación (Intermedio o Avanzado). Crea o completa artículos,
BOM, almacenes, proveedores, pedidos, Kardex, plan maestro, MRP, reportes guardados y el equipo con un usuario por rol.
Se puede correr varias veces: lo que ya existe no se duplica. Sin SQL, todo queda con la fecha de hoy (para la carga
completa, con fechas e historia de seis meses, ver scripts/poblar-produccion.py).

Las credenciales salen de un archivo de variables (por defecto .env.verify.local) o, si en su lugar se pasa "-", de las
variables de entorno. Nunca se imprimen:

  DEMO_ADMIN_EMAIL / DEMO_ADMIN_PASSWORD                     Admin de la empresa (obligatorias)
  DEMO_ALMACENERO_EMAIL / DEMO_ALMACENERO_PASSWORD           con un archivo se generan y se agregan
  DEMO_PLANIFICADOR_EMAIL / DEMO_PLANIFICADOR_PASSWORD       si faltan; con "-" son obligatorias
  DEMO_COMPRADOR_EMAIL / DEMO_COMPRADOR_PASSWORD
  DEMO_JEFE_PRODUCCION_EMAIL / DEMO_JEFE_PRODUCCION_PASSWORD

Uso: python scripts/demo-presentacion.py [http://localhost:8080] [.env.verify.local | -]
"""
import os
import secrets
import sys

from demo.cargador import Carga
from demo.cliente import Servidor
from demo.datos_muebles import MUEBLES
from demo.historial import generar

BASE = sys.argv[1] if len(sys.argv) > 1 else 'http://localhost:8080'
ARCHIVO = sys.argv[2] if len(sys.argv) > 2 else '.env.verify.local'
DESDE_ENTORNO = ARCHIVO == '-'
EQUIPO_BASE = {'DEMO_ALMACENERO': 'luis.vaca', 'DEMO_PLANIFICADOR': 'ana.suarez', 'DEMO_COMPRADOR': 'carla.rojas',
               'DEMO_JEFE_PRODUCCION': 'marco.gutierrez'}


def leer_variables():
    if DESDE_ENTORNO:
        return {clave: valor for clave, valor in os.environ.items() if clave.startswith('DEMO_')}
    valores = {}
    with open(ARCHIVO, encoding='utf-8') as archivo:
        for linea in archivo:
            linea = linea.strip()
            if linea and not linea.startswith('#') and '=' in linea:
                clave, valor = linea.split('=', 1)
                valores[clave.strip()] = valor.strip().strip('"\'')
    return valores


def completar_cuentas(variables):
    """Con un archivo, genera las cuentas que falten y las agrega; con el entorno, deben existir."""
    dominio = variables['DEMO_ADMIN_EMAIL'].split('@', 1)[1]
    for prefijo, usuario in EQUIPO_BASE.items():
        for campo, valor in (('EMAIL', f'{usuario}@{dominio}'), ('PASSWORD', 'Demo-' + secrets.token_urlsafe(9))):
            clave = f'{prefijo}_{campo}'
            if clave in variables:
                continue
            if DESDE_ENTORNO:
                raise SystemExit(f'Falta la variable {clave}.')
            with open(ARCHIVO, 'a', encoding='utf-8') as archivo:
                archivo.write(f'{clave}={valor}\n')
            variables[clave] = valor


def main():
    variables = leer_variables()
    completar_cuentas(variables)
    historia = generar(MUEBLES)
    carga = Carga(Servidor(BASE), MUEBLES, historia, variables)
    movimientos = carga.cargar_base()
    corridas = carga.cargar_final()
    origen = 'variables de entorno' if DESDE_ENTORNO else ARCHIVO
    print(f"Datos de demostración listos: {len(MUEBLES['articulos'])} artículos, {len(historia['pedidos'])} pedidos, "
          f"{movimientos} movimientos nuevos, {'; '.join(corridas) or 'las corridas MRP ya existían'} "
          f'(credenciales en {origen}).')


if __name__ == '__main__':
    main()

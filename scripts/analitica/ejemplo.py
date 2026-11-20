"""Ejemplo: imprime los análisis de la empresa de la cuenta y, si se pide, los guarda en un Excel.

Desde scripts/, con NEXOMRP_URL, NEXOMRP_EMAIL y NEXOMRP_PASSWORD definidas:
  python -m analitica.ejemplo
  python -m analitica.ejemplo --desde 2026-05-01 --hasta 2026-10-31 --excel analisis.xlsx
"""
import argparse
import sys

import pandas as pd

from . import ClienteNexo, ErrorNexo, analisis, reportes


def calcular(cliente, desde=None, hasta=None):
    catalogo = reportes.catalogo_abc(cliente)
    kardex = reportes.kardex(cliente, desde, hasta)
    pedidos = reportes.pedidos(cliente)
    faltantes = reportes.faltantes(cliente)
    ordenes = reportes.ordenes_mrp(cliente)
    return {
        'Clase ABC': analisis.resumen_abc(catalogo),
        'Pareto del inventario': analisis.pareto_inventario(catalogo).set_index('codigo'),
        'Rotacion': analisis.rotacion(kardex, catalogo, desde, hasta).set_index('codigo'),
        'Faltantes': analisis.resumen_faltantes(faltantes),
        'Cartera de pedidos': analisis.cartera_pedidos(pedidos),
        'Cartera por cliente': analisis.cartera_por_cliente(pedidos),
        'Ordenes MRP por semana': analisis.ordenes_por_semana(ordenes),
    }


def main():
    # Los nombres de la demostración llevan tildes: la consola de Windows puede no estar en UTF-8.
    sys.stdout.reconfigure(encoding='utf-8')
    argumentos = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    argumentos.add_argument('--desde', help='inicio del período de rotación (AAAA-MM-DD)')
    argumentos.add_argument('--hasta', help='fin del período de rotación (AAAA-MM-DD)')
    argumentos.add_argument('--excel', help='archivo .xlsx donde guardar las tablas')
    opciones = argumentos.parse_args()

    try:
        tablas = calcular(ClienteNexo.desde_entorno(), opciones.desde, opciones.hasta)
    except ErrorNexo as error:
        sys.exit(str(error))

    pd.set_option('display.width', 160, 'display.max_columns', 20, 'display.max_colwidth', 32)
    for titulo, tabla in tablas.items():
        print(f'\n=== {titulo} ({len(tabla)} filas) ===')
        print(tabla.head(10).to_string() if not tabla.empty else 'Sin datos.')

    if opciones.excel:
        with pd.ExcelWriter(opciones.excel) as libro:
            for titulo, tabla in tablas.items():
                tabla.to_excel(libro, sheet_name=titulo[:31])
        print(f'\nGuardado en {opciones.excel}')


if __name__ == '__main__':
    main()

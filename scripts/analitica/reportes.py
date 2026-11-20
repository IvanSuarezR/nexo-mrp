"""Descarga los reportes de NexoMRP y los entrega como DataFrames con columnas en snake_case.

Cada función recibe un ClienteNexo. Los topes del servidor se avisan con un warning: un análisis sobre datos cortados
no debe pasar por completo sin que nadie lo sepa.
"""
import io
import json
import warnings

import pandas as pd

from .cliente import ErrorNexo

# Topes de las exportaciones en el servidor (CatalogoReportesService y QbeReportService).
TOPE_EXCEL = 20000
TOPE_QBE = 5000

RUTA_CATALOGO = '/api/reportes/catalogo/exportar'
RUTA_FALTANTES = '/api/reportes/faltantes-criticos/export'
RUTA_QBE = '/api/reportes/qbe/exportar'
RUTA_CORRIDAS = '/api/mrp/corridas'

COLUMNAS_CATALOGO = {
    'Código': 'codigo', 'Descripción': 'descripcion', 'Unidad': 'unidad', 'Tipo': 'tipo', 'Origen': 'origen',
    'Clase ABC': 'clase_abc', 'Stock Seg.': 'stock_seguridad', 'Stock Actual': 'stock_actual',
}
COLUMNAS_KARDEX = {
    'Fecha': 'fecha', 'Tipo': 'tipo', 'Código': 'codigo', 'Artículo': 'articulo', 'Almacén': 'almacen',
    'Cantidad': 'cantidad', 'Motivo': 'motivo', 'Usuario': 'usuario',
}
COLUMNAS_PEDIDOS = {
    'Código Pedido': 'codigo', 'Cliente': 'cliente', 'Emisión': 'fecha_emision', 'Comprometida': 'fecha_comprometida',
    'Estado': 'estado', 'Líneas': 'lineas', 'Cantidad Total': 'cantidad_total',
}
COLUMNAS_FALTANTES = {
    'Código': 'codigo', 'Descripción': 'descripcion', 'Unidad': 'unidad', 'ABC': 'clase_abc',
    'Stock Actual': 'stock_actual', 'Stock Seg.': 'stock_seguridad', 'Sem. Quiebre': 'semana_quiebre',
    'Fecha Est.': 'fecha_estimada', 'Cant. Faltante': 'cantidad_faltante', 'Acción Recomendada': 'accion_recomendada',
}
COLUMNAS_ORDENES = {
    'id': 'orden', 'articuloCodigo': 'codigo', 'articuloDescripcion': 'descripcion', 'tipoOrden': 'tipo',
    'cantidad': 'cantidad', 'fechaRequerida': 'fecha_requerida', 'fechaLiberacion': 'fecha_liberacion',
    'estado': 'estado',
}


def _leer_excel(contenido, encabezado=0):
    with warnings.catch_warnings():
        # El Excel del servidor no define un estilo por defecto y openpyxl lo avisa en cada lectura.
        warnings.filterwarnings('ignore', message='Workbook contains no default style')
        return pd.read_excel(io.BytesIO(contenido), engine='openpyxl', header=encabezado)


def _numeros(tabla, *columnas):
    for columna in columnas:
        tabla[columna] = pd.to_numeric(tabla[columna], errors='coerce')


def _fechas(tabla, *columnas):
    """El servidor manda fechas ISO o marcas de tiempo; lo que no es fecha ("-", vacío) queda como NaT."""
    for columna in columnas:
        tabla[columna] = pd.to_datetime(tabla[columna], errors='coerce', format='ISO8601', utc=True).dt.tz_localize(None)


def _avisar_tope(tabla, tope, nombre):
    if len(tabla) >= tope:
        warnings.warn(f'{nombre}: se recibieron {tope} filas, el tope del servidor. Puede haber más: filtra la consulta.',
                      stacklevel=3)


def _reporte_catalogo(cliente, codigo, filtros):
    parametros = {'codigoReporte': codigo, 'formato': 'xlsx', **{k: v for k, v in filtros.items() if v is not None}}
    return _leer_excel(cliente.pedir('GET', RUTA_CATALOGO, parametros))


def catalogo_abc(cliente, solo_activos=True):
    """Artículos con su clase ABC, costo, existencias y valor. La moneda queda en `tabla.attrs['moneda']`."""
    return leer_catalogo_abc(_reporte_catalogo(cliente, 'CATALOGO_ABC', {'soloActivos': str(solo_activos).lower()}))


def leer_catalogo_abc(crudo):
    moneda = None
    nombres = dict(COLUMNAS_CATALOGO)
    for columna in crudo.columns:
        if columna.startswith('Costo Unit.'):
            nombres[columna] = 'costo_unitario'
            moneda = columna[columna.find('(') + 1:columna.find(')')] or None
        elif columna.startswith('Valor Total'):
            nombres[columna] = 'valor_total'
    tabla = crudo.rename(columns=nombres)
    _numeros(tabla, 'costo_unitario', 'stock_seguridad', 'stock_actual', 'valor_total')
    tabla.attrs['moneda'] = moneda
    _avisar_tope(tabla, TOPE_EXCEL, 'Catálogo ABC')
    return tabla


def kardex(cliente, desde=None, hasta=None):
    """Movimientos de inventario, opcionalmente entre dos fechas ('AAAA-MM-DD', ambas incluidas)."""
    # El servidor compara texto: sin la hora, el último día quedaría fuera.
    fin = f'{hasta} 23:59:59' if hasta else None
    return leer_kardex(_reporte_catalogo(cliente, 'KARDEX_VALORIZADO', {'fechaInicio': desde, 'fechaFin': fin}))


def leer_kardex(crudo):
    tabla = crudo.rename(columns=COLUMNAS_KARDEX)
    _numeros(tabla, 'cantidad')
    _fechas(tabla, 'fecha')
    _avisar_tope(tabla, TOPE_EXCEL, 'Kárdex')
    return tabla


def pedidos(cliente, estado=None, nombre_cliente=None):
    """Pedidos de clientes con sus líneas y unidades. `estado` usa el código: CONFIRMADO, EN_PRODUCCION..."""
    return leer_pedidos(_reporte_catalogo(cliente, 'PEDIDOS_CLIENTES', {'estado': estado, 'cliente': nombre_cliente}))


def leer_pedidos(crudo):
    tabla = crudo.rename(columns=COLUMNAS_PEDIDOS)
    _numeros(tabla, 'lineas', 'cantidad_total')
    _fechas(tabla, 'fecha_emision', 'fecha_comprometida')
    _avisar_tope(tabla, TOPE_EXCEL, 'Pedidos')
    return tabla


def faltantes(cliente, corrida_id=None):
    """Faltantes críticos de una corrida MRP (por defecto, la vigente: la última oficial). Vacío si no hay corridas."""
    parametros = {'formato': 'xlsx'}
    if corrida_id is not None:
        parametros['corridaId'] = corrida_id
    try:
        contenido = cliente.pedir('GET', RUTA_FALTANTES, parametros)
    except ErrorNexo as error:
        if error.estado != 404:
            raise
        return pd.DataFrame(columns=list(COLUMNAS_FALTANTES.values()))
    return leer_faltantes(_leer_excel(contenido, encabezado=3))


def leer_faltantes(crudo):
    tabla = crudo.rename(columns=COLUMNAS_FALTANTES)
    _numeros(tabla, 'stock_actual', 'stock_seguridad', 'cantidad_faltante')
    tabla['semana_quiebre'] = pd.to_numeric(tabla['semana_quiebre'].astype(str).str.extract(r'(\d+)')[0], errors='coerce')
    _fechas(tabla, 'fecha_estimada')
    return tabla


def corrida_vigente(cliente):
    """La corrida vigente: la última OFICIAL completada; una simulación solo cuenta si no hay ninguna oficial. None si no
    hay corridas completadas. Es la misma regla del servidor (`corridaVigente`), la que usan los reportes, la consulta
    dinámica y el tablero: una simulación nunca reemplaza al plan oficial.
    """
    completadas = [c for c in cliente.pedir_json(RUTA_CORRIDAS) if c.get('estado') == 'COMPLETADA']
    oficiales = [c for c in completadas if c.get('tipo', 'OFICIAL') == 'OFICIAL']
    candidatas = oficiales or completadas
    return max(candidatas, key=lambda c: pd.Timestamp(c['fechaEjecucion'])) if candidatas else None


# Nombre anterior, para quien ya lo usaba.
ultima_corrida = corrida_vigente


def ordenes_mrp(cliente, corrida_id=None):
    """Órdenes planificadas de UNA corrida (por defecto, la vigente: la última oficial); el código queda en
    `attrs['corrida']`. La consulta dinámica `ORDENES_MRP` también cuenta solo la corrida vigente, pero no dice cuál es:
    aquí se sabe y se puede pedir otra con `corrida_id`.
    """
    codigo = None
    if corrida_id is None:
        corrida = corrida_vigente(cliente)
        if corrida is None:
            return leer_ordenes([])
        corrida_id, codigo = corrida['id'], corrida.get('codigo')
    tabla = leer_ordenes(cliente.pedir_json(f'{RUTA_CORRIDAS}/{corrida_id}/ordenes'))
    tabla.attrs['corrida'] = codigo or corrida_id
    return tabla


def leer_ordenes(filas):
    tabla = pd.DataFrame(filas, columns=list(COLUMNAS_ORDENES)).rename(columns=COLUMNAS_ORDENES)
    _numeros(tabla, 'cantidad')
    _fechas(tabla, 'fecha_requerida', 'fecha_liberacion')
    return tabla


def consulta(cliente, entidad, filtros=None, orden=None, descendente=False):
    """Consulta dinámica (QBE) sobre ARTICULOS, INVENTARIO_STOCK, PEDIDOS_CLIENTE, PLAN_MPS u ORDENES_MRP.

    `filtros` es una lista como [{'campo': 'clasificacionAbc', 'operador': 'IGUAL', 'valor': 'A'}]; los campos están en
    `metadatos()`. Las columnas son las etiquetas legibles del servidor, como en la descarga de la web.
    """
    cuerpo = {'entidad': entidad, 'filtros': filtros or [], 'ordenCampo': orden,
              'ordenDireccion': 'DESC' if descendente else 'ASC'}
    contenido = cliente.pedir('POST', RUTA_QBE, {'formato': 'csv'}, cuerpo)
    tabla = leer_csv_qbe(contenido)
    _avisar_tope(tabla, TOPE_QBE, f'Consulta {entidad}')
    return tabla


def leer_csv_qbe(contenido):
    return pd.read_csv(io.BytesIO(contenido), sep=';', encoding='utf-8-sig')


def metadatos(cliente):
    """Entidades de la consulta dinámica y sus campos: una fila por campo."""
    filas = [{'entidad': entidad['entidad'], 'campo': campo['campo'], 'etiqueta': campo['etiqueta'], 'tipo': campo['tipo'],
              'opciones': ', '.join(campo['opciones'])}
             for entidad in json.loads(cliente.pedir('GET', '/api/reportes/qbe/metadatos'))
             for campo in entidad['campos']]
    return pd.DataFrame(filas)

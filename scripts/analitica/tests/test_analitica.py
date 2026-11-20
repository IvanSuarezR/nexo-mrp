"""Pruebas sin red. Desde scripts/: python -m unittest discover -s analitica/tests -t ."""
import io
import json
import unittest
import urllib.error
import warnings

import openpyxl
import pandas as pd

from analitica import ClienteNexo, ErrorNexo, analisis, reportes


def excel(filas):
    """Un .xlsx con las mismas filas que arma el servidor (una fila vacía no se escribe)."""
    libro = openpyxl.Workbook()
    hoja = libro.active
    for fila in filas:
        hoja.append(fila)
    salida = io.BytesIO()
    libro.save(salida)
    return salida.getvalue()


CATALOGO = excel([
    ['Código', 'Descripción', 'Unidad', 'Tipo', 'Origen', 'Clase ABC', 'Costo Unit. (BOB)', 'Stock Seg.', 'Stock Actual', 'Valor Total (BOB)'],
    ['A1', 'Mesa', 'und', 'Producto terminado', 'Fabricado', 'A', 100, 1, 10, 1000],
    ['B1', 'Tabla', 'und', 'Materia prima', 'Comprado', 'B', 10, 1, 30, 300],
    ['C1', 'Clavo', 'und', 'Materia prima', 'Comprado', 'C', None, 0, 50, None],
])
KARDEX = excel([
    ['Fecha', 'Tipo', 'Código', 'Artículo', 'Almacén', 'Cantidad', 'Motivo', 'Usuario'],
    ['2026-01-01 08:00:00+00', 'Entrada', 'A1', 'Mesa', 'Central', 30, '', 'Ana'],
    ['2026-01-20 08:00:00+00', 'Salida', 'A1', 'Mesa', 'Central', 20, '', 'Ana'],
    ['2026-03-01 08:00:00+00', 'Ajuste negativo', 'A1', 'Mesa', 'Central', 5, '', 'Ana'],
    ['2026-03-31 08:00:00+00', 'Ajuste positivo', 'A1', 'Mesa', 'Central', 5, '', 'Ana'],
])
PEDIDOS = excel([
    ['Código Pedido', 'Cliente', 'Emisión', 'Comprometida', 'Estado', 'Líneas', 'Cantidad Total'],
    ['P1', 'Hotel', '2026-01-01', '2026-01-09', 'Confirmado', 1, 10],
    ['P2', 'Hotel', '2026-01-01', '2026-01-10', 'En producción', 1, 20],
    ['P3', 'Colegio', '2026-01-01', '2026-01-17', 'Confirmado', 2, 30],
    ['P4', 'Colegio', '2026-01-01', '2026-01-18', 'Borrador', 1, 40],
    ['P5', 'Hotel', '2026-01-01', '2026-01-02', 'Completado', 1, 50],
    ['P6', 'Hotel', '2026-01-01', '2026-01-02', 'Cancelado', 1, 60],
])
FALTANTES = excel([
    ['NexoMRP - Tablero de Faltantes Críticos y Quiebres de Stock'],
    ['Corrida: MRP-1 | Total Faltantes: 2'],
    [None],
    ['Código', 'Descripción', 'Unidad', 'ABC', 'Stock Actual', 'Stock Seg.', 'Sem. Quiebre', 'Fecha Est.', 'Cant. Faltante', 'Acción Recomendada'],
    ['A1', 'Mesa', 'und', 'A', 1, 2, 'Sem 45', '2026-11-02', 7, 'Producción'],
    ['B1', 'Tabla', 'und', 'A', 0, 2, 'Sem 46', '-', 3, 'Compra'],
])
ORDENES = [
    {'id': 1, 'articuloCodigo': 'A1', 'articuloDescripcion': 'Mesa', 'tipoOrden': 'PRODUCCION', 'cantidad': 5,
     'fechaRequerida': '2026-11-09', 'fechaLiberacion': '2026-11-04', 'estado': 'PLANIFICADA'},
    {'id': 2, 'articuloCodigo': 'B1', 'articuloDescripcion': 'Tabla', 'tipoOrden': 'COMPRA', 'cantidad': 7,
     'fechaRequerida': '2026-11-09', 'fechaLiberacion': '2026-11-08', 'estado': 'LIBERADA'},
    {'id': 3, 'articuloCodigo': 'B1', 'articuloDescripcion': 'Tabla', 'tipoOrden': 'COMPRA', 'cantidad': 9,
     'fechaRequerida': '2026-11-16', 'fechaLiberacion': '2026-11-09', 'estado': 'PLANIFICADA'},
    {'id': 4, 'articuloCodigo': 'B1', 'articuloDescripcion': 'Tabla', 'tipoOrden': 'COMPRA', 'cantidad': 99,
     'fechaRequerida': '2026-11-16', 'fechaLiberacion': '2026-11-09', 'estado': 'CANCELADA'},
]
CORRIDAS = [
    {'id': 7, 'codigo': 'MRP-7', 'fechaEjecucion': '2026-10-01T10:00:00Z', 'estado': 'COMPLETADA', 'tipo': 'OFICIAL'},
    {'id': 9, 'codigo': 'MRP-9', 'fechaEjecucion': '2026-10-20T10:00:00Z', 'estado': 'COMPLETADA', 'tipo': 'OFICIAL'},
    {'id': 10, 'codigo': 'SIM-10', 'fechaEjecucion': '2026-10-22T10:00:00Z', 'estado': 'COMPLETADA', 'tipo': 'SIMULACION'},
    {'id': 11, 'codigo': 'MRP-11', 'fechaEjecucion': '2026-10-25T10:00:00Z', 'estado': 'FALLIDA', 'tipo': 'OFICIAL'},
]


def catalogo():
    return reportes.leer_catalogo_abc(pd.read_excel(io.BytesIO(CATALOGO)))


def kardex():
    return reportes.leer_kardex(pd.read_excel(io.BytesIO(KARDEX)))


def pedidos():
    return reportes.leer_pedidos(pd.read_excel(io.BytesIO(PEDIDOS)))


class Respuesta(io.BytesIO):
    def __enter__(self):
        return self

    def __exit__(self, *_):
        return False


class ServidorFalso:
    """Reemplaza a urlopen: responde según la ruta y anota lo que se le pidió."""

    def __init__(self, rutas):
        self.rutas = rutas
        self.peticiones = []

    def __call__(self, peticion, timeout=None):
        self.peticiones.append(peticion)
        ruta = peticion.full_url.split('?')[0].replace('http://nexo', '')
        respuesta = self.rutas[ruta]
        if callable(respuesta):
            respuesta = respuesta(peticion)
        if isinstance(respuesta, int):
            raise urllib.error.HTTPError(peticion.full_url, respuesta, 'error', {}, io.BytesIO(b'detalle'))
        return Respuesta(respuesta if isinstance(respuesta, bytes) else json.dumps(respuesta).encode())


LOGIN = {'/api/auth/login': {'accessToken': 'token-de-prueba'}}
CLAVE = 'clave-de-prueba'


def cliente(rutas):
    servidor = ServidorFalso({**LOGIN, **rutas})
    return ClienteNexo('http://nexo/', 'a@b.test', CLAVE, abrir=servidor, dormir=lambda _: None), servidor


class Cliente(unittest.TestCase):
    def test_lee_las_variables_de_entorno_y_avisa_las_que_faltan(self):
        with self.assertRaisesRegex(ErrorNexo, 'NEXOMRP_EMAIL, NEXOMRP_PASSWORD'):
            ClienteNexo.desde_entorno({'NEXOMRP_URL': 'http://nexo'})
        self.assertEqual(ClienteNexo.desde_entorno(
            {'NEXOMRP_URL': 'http://nexo/', 'NEXOMRP_EMAIL': 'a', 'NEXOMRP_PASSWORD': 'b'}).url, 'http://nexo')

    def test_inicia_sesion_y_envia_el_token_sin_cabecera_de_empresa(self):
        c, servidor = cliente({'/x': b'ok'})
        self.assertEqual(c.pedir('GET', '/x'), b'ok')
        peticion = servidor.peticiones[-1]
        self.assertEqual(peticion.get_header('Authorization'), 'Bearer token-de-prueba')
        self.assertIsNone(peticion.get_header('X-tenant-id'))

    def test_renueva_la_sesion_una_vez_si_vencio(self):
        respuestas = [401, b'ok']
        c, servidor = cliente({'/x': lambda _: respuestas.pop(0)})
        self.assertEqual(c.pedir('GET', '/x'), b'ok')
        self.assertEqual(sum(p.full_url.endswith('/login') for p in servidor.peticiones), 2)

    def test_reintenta_los_cortes_pasajeros(self):
        respuestas = [503, 429, b'ok']
        c, _ = cliente({'/x': lambda _: respuestas.pop(0)})
        self.assertEqual(c.pedir('GET', '/x'), b'ok')

    def test_se_rinde_si_el_corte_no_pasa(self):
        c, servidor = cliente({'/x': 503})
        with self.assertRaises(ErrorNexo) as error:
            c.pedir('GET', '/x')
        self.assertEqual(error.exception.estado, 503)
        self.assertEqual(sum(p.full_url.endswith('/x') for p in servidor.peticiones), 6)

    def test_explica_un_403_y_no_filtra_la_clave(self):
        c, _ = cliente({'/x': 403})
        with self.assertRaisesRegex(ErrorNexo, 'Super Admin') as error:
            c.pedir('GET', '/x')
        self.assertNotIn(CLAVE, str(error.exception))

    def test_clave_incorrecta(self):
        c, _ = cliente({'/api/auth/login': 401})
        with self.assertRaisesRegex(ErrorNexo, 'correo o la clave'):
            c.pedir('GET', '/x')


class Reportes(unittest.TestCase):
    def test_catalogo_nombra_columnas_y_toma_la_moneda(self):
        c, servidor = cliente({reportes.RUTA_CATALOGO: CATALOGO})
        tabla = reportes.catalogo_abc(c)
        self.assertEqual(tabla.attrs['moneda'], 'BOB')
        self.assertIn('valor_total', tabla.columns)
        self.assertTrue(pd.isna(tabla.loc[2, 'costo_unitario']))
        self.assertIn('soloActivos=true', servidor.peticiones[-1].full_url)
        self.assertIn('codigoReporte=CATALOGO_ABC', servidor.peticiones[-1].full_url)

    def test_kardex_incluye_el_ultimo_dia_del_filtro(self):
        c, servidor = cliente({reportes.RUTA_CATALOGO: KARDEX})
        tabla = reportes.kardex(c, '2026-01-01', '2026-03-31')
        self.assertIn('fechaFin=2026-03-31+23%3A59%3A59', servidor.peticiones[-1].full_url)
        self.assertEqual(tabla['fecha'].iloc[0], pd.Timestamp('2026-01-01 08:00:00'))

    def test_pedidos_envia_los_filtros(self):
        c, servidor = cliente({reportes.RUTA_CATALOGO: PEDIDOS})
        tabla = reportes.pedidos(c, estado='CONFIRMADO', nombre_cliente='Hotel')
        self.assertEqual(tabla['cantidad_total'].sum(), 210)
        self.assertEqual(tabla['fecha_comprometida'].iloc[0], pd.Timestamp('2026-01-09'))
        self.assertIn('estado=CONFIRMADO', servidor.peticiones[-1].full_url)
        self.assertIn('cliente=Hotel', servidor.peticiones[-1].full_url)

    def test_faltantes_salta_el_titulo_y_limpia_semana_y_fecha(self):
        c, _ = cliente({reportes.RUTA_FALTANTES: FALTANTES})
        tabla = reportes.faltantes(c)
        self.assertEqual(tabla['semana_quiebre'].tolist(), [45, 46])
        self.assertEqual(tabla['fecha_estimada'].iloc[0], pd.Timestamp('2026-11-02'))
        self.assertTrue(pd.isna(tabla['fecha_estimada'].iloc[1]))

    def test_faltantes_sin_corridas_devuelve_una_tabla_vacia(self):
        c, _ = cliente({reportes.RUTA_FALTANTES: 404})
        tabla = reportes.faltantes(c)
        self.assertTrue(tabla.empty)
        self.assertIn('cantidad_faltante', tabla.columns)

    def test_una_simulacion_solo_cuenta_si_no_hay_oficiales(self):
        solo_simulacion = [c for c in CORRIDAS if c['tipo'] == 'SIMULACION']
        c, _ = cliente({reportes.RUTA_CORRIDAS: solo_simulacion})
        self.assertEqual(reportes.corrida_vigente(c)['codigo'], 'SIM-10')

    def test_ordenes_son_de_la_ultima_corrida_oficial_aunque_haya_una_simulacion_posterior(self):
        c, servidor = cliente({reportes.RUTA_CORRIDAS: CORRIDAS, f'{reportes.RUTA_CORRIDAS}/9/ordenes': ORDENES})
        tabla = reportes.ordenes_mrp(c)
        self.assertEqual(tabla.attrs['corrida'], 'MRP-9')
        self.assertEqual(len(tabla), 4)
        self.assertTrue(servidor.peticiones[-1].full_url.endswith('/9/ordenes'))

    def test_ordenes_sin_corridas(self):
        c, _ = cliente({reportes.RUTA_CORRIDAS: []})
        self.assertTrue(reportes.ordenes_mrp(c).empty)

    def test_consulta_dinamica_envia_los_filtros_y_lee_el_csv(self):
        csv = '﻿Código SKU;Clase ABC\r\nA1;A\r\nB1;"x;y"\r\n'.encode()
        c, servidor = cliente({reportes.RUTA_QBE: csv})
        filtros = [{'campo': 'clasificacionAbc', 'operador': 'IGUAL', 'valor': 'A'}]
        tabla = reportes.consulta(c, 'ARTICULOS', filtros, orden='codigo', descendente=True)
        self.assertEqual(list(tabla.columns), ['Código SKU', 'Clase ABC'])
        self.assertEqual(tabla.iloc[1, 1], 'x;y')
        cuerpo = json.loads(servidor.peticiones[-1].data)
        self.assertEqual((cuerpo['entidad'], cuerpo['filtros'], cuerpo['ordenDireccion']), ('ARTICULOS', filtros, 'DESC'))

    def test_avisa_si_la_consulta_llega_al_tope_del_servidor(self):
        csv = ('Código\r\n' + 'A\r\n' * reportes.TOPE_QBE).encode()
        c, _ = cliente({reportes.RUTA_QBE: csv})
        with self.assertWarnsRegex(UserWarning, 'tope del servidor'):
            reportes.consulta(c, 'ARTICULOS')

    def test_no_avisa_por_debajo_del_tope(self):
        c, _ = cliente({reportes.RUTA_QBE: b'Codigo\r\nA\r\n'})
        with warnings.catch_warnings():
            warnings.simplefilter('error')
            reportes.consulta(c, 'ARTICULOS')

    def test_metadatos_una_fila_por_campo(self):
        c, _ = cliente({'/api/reportes/qbe/metadatos': [{'entidad': 'ARTICULOS', 'campos': [
            {'campo': 'tipo', 'etiqueta': 'Tipo', 'tipo': 'OPCION', 'opciones': ['A', 'B']}]}]})
        self.assertEqual(reportes.metadatos(c).iloc[0].to_dict(), {
            'entidad': 'ARTICULOS', 'campo': 'tipo', 'etiqueta': 'Tipo', 'tipo': 'OPCION', 'opciones': 'A, B'})


class Abc(unittest.TestCase):
    def test_resumen_por_clase_sin_contar_como_cero_lo_que_no_tiene_costo(self):
        tabla = analisis.resumen_abc(catalogo())
        self.assertEqual(tabla.loc['A', 'pct_valor'], 76.9)
        self.assertEqual(tabla.loc['C', 'sin_costo'], 1)
        self.assertEqual(tabla['articulos'].sum(), 3)

    def test_resumen_siempre_trae_las_tres_clases(self):
        tabla = analisis.resumen_abc(catalogo().iloc[:1])
        self.assertEqual(list(tabla.index), ['A', 'B', 'C'])
        self.assertEqual(tabla.loc['B', 'articulos'], 0)

    def test_resumen_sin_valor_no_divide_entre_cero(self):
        sin_valor = catalogo().assign(valor_total=float('nan'))
        self.assertEqual(analisis.resumen_abc(sin_valor)['pct_valor'].sum(), 0)

    def test_pareto_acumula_y_excluye_lo_que_no_tiene_valor(self):
        tabla = analisis.pareto_inventario(catalogo())
        self.assertEqual(tabla['codigo'].tolist(), ['A1', 'B1'])
        self.assertEqual(tabla['pct_acumulado'].tolist(), [76.9, 100.0])


class Rotacion(unittest.TestCase):
    def test_reconstruye_los_saldos_hacia_atras(self):
        # Existencia actual 10; neto del período 30 - 20 - 5 + 5 = 10, así que empezó en 0.
        fila = analisis.rotacion(kardex(), catalogo()).set_index('codigo').loc['A1']
        self.assertEqual((fila['inventario_inicial'], fila['inventario_final'], fila['salidas']), (0, 10, 20))
        # Cierres: 19 días en 30, 40 en 10, 30 en 5 y 1 en 10.
        self.assertAlmostEqual(fila['inventario_promedio'], 1130 / 90, places=5)
        self.assertEqual(fila['rotacion'], round(20 / (1130 / 90), 2))

    def test_los_ajustes_no_cuentan_como_consumo(self):
        solo_ajuste = kardex().iloc[[2]]
        fila = analisis.rotacion(solo_ajuste, catalogo()).set_index('codigo').loc['A1']
        self.assertEqual(fila['salidas'], 0)
        self.assertTrue(pd.isna(fila['dias_cobertura']))

    def test_anualiza_y_calcula_cobertura_con_el_periodo(self):
        tabla = analisis.rotacion(kardex(), catalogo())
        self.assertEqual(tabla.attrs['dias'], 90)
        fila = tabla.set_index('codigo').loc['A1']
        self.assertEqual(fila['rotacion_anual'], round(fila['rotacion'] * 365 / 90, 2))
        self.assertEqual(fila['dias_cobertura'], 45)

    def test_no_anualiza_con_poca_historia(self):
        tabla = analisis.rotacion(kardex(), catalogo(), '2026-01-01', '2026-01-20')
        self.assertTrue(tabla['rotacion_anual'].isna().all())

    def test_los_movimientos_posteriores_se_descuentan_del_saldo_final(self):
        fila = analisis.rotacion(kardex(), catalogo(), '2026-01-01', '2026-01-31').set_index('codigo').loc['A1']
        self.assertEqual((fila['inventario_inicial'], fila['inventario_final'], fila['salidas']), (0, 10, 20))
        fila = analisis.rotacion(kardex(), catalogo(), '2026-02-01', '2026-02-28').set_index('codigo').loc['A1']
        self.assertEqual((fila['inventario_inicial'], fila['inventario_final'], fila['salidas']), (10, 10, 0))

    def test_saldo_inicial_negativo_no_da_una_rotacion_inflada(self):
        # Entraron 30 y hoy hay 10, sin salidas a la vista: el saldo inicial daría -20, la historia está incompleta.
        fila = analisis.rotacion(kardex().iloc[[0]], catalogo()).set_index('codigo').loc['A1']
        self.assertEqual(fila['inventario_inicial'], -20)
        self.assertTrue(pd.isna(fila['rotacion']))

    def test_saldo_negativo_a_mitad_del_periodo_no_da_rotacion(self):
        # Sale 40 y luego entra 40 con existencia final 10: el saldo pasa por -30.
        movimientos = reportes.leer_kardex(pd.DataFrame({
            'Fecha': ['2026-01-01', '2026-01-05'], 'Tipo': ['Salida', 'Entrada'], 'Código': ['A1', 'A1'],
            'Artículo': ['Mesa', 'Mesa'], 'Almacén': ['X', 'X'], 'Cantidad': [40, 40], 'Motivo': ['', ''], 'Usuario': ['', '']}))
        fila = analisis.rotacion(movimientos, catalogo()).set_index('codigo').loc['A1']
        self.assertTrue(pd.isna(fila['rotacion']))

    def test_los_decimales_no_dejan_un_saldo_inicial_fantasma(self):
        movimientos = kardex().iloc[[0]].assign(cantidad=0.1 + 0.2)
        fila = analisis.rotacion(movimientos, catalogo().assign(stock_actual=0.3)).set_index('codigo').loc['A1']
        self.assertEqual(fila['inventario_inicial'], 0)

    def test_articulo_sin_movimientos_rota_cero(self):
        fila = analisis.rotacion(kardex(), catalogo()).set_index('codigo').loc['B1']
        self.assertEqual((fila['salidas'], fila['rotacion'], fila['inventario_promedio']), (0, 0, 30))

    def test_kardex_vacio(self):
        tabla = analisis.rotacion(kardex().iloc[0:0], catalogo())
        self.assertEqual(tabla.attrs['dias'], 0)
        self.assertEqual(len(tabla), 3)

    def test_reportes_sin_filas_no_rompen_los_analisis(self):
        solo_encabezado = reportes.leer_kardex(pd.read_excel(io.BytesIO(excel([list(reportes.COLUMNAS_KARDEX)]))))
        self.assertEqual(analisis.rotacion(solo_encabezado, catalogo()).attrs['dias'], 0)
        sin_articulos = catalogo().iloc[0:0]
        self.assertTrue(analisis.rotacion(solo_encabezado, sin_articulos).empty)
        self.assertEqual(analisis.resumen_abc(sin_articulos)['articulos'].sum(), 0)
        self.assertTrue(analisis.pareto_inventario(sin_articulos).empty)

    def test_rechaza_un_tipo_de_movimiento_desconocido(self):
        with self.assertRaisesRegex(ValueError, 'Traslado'):
            analisis.rotacion(kardex().assign(tipo='Traslado'), catalogo())


class Faltantes(unittest.TestCase):
    def test_resume_por_clase(self):
        c, _ = cliente({reportes.RUTA_FALTANTES: FALTANTES})
        fila = analisis.resumen_faltantes(reportes.faltantes(c)).loc['A']
        self.assertEqual((fila['articulos'], fila['cantidad_faltante']), (2, 10))
        self.assertEqual(fila['primer_quiebre'], pd.Timestamp('2026-11-02'))

    def test_tabla_vacia(self):
        c, _ = cliente({reportes.RUTA_FALTANTES: 404})
        self.assertTrue(analisis.resumen_faltantes(reportes.faltantes(c)).empty)


class Pedidos(unittest.TestCase):
    HOY = '2026-01-10'

    def test_clasifica_con_los_limites_del_tablero(self):
        tabla = analisis.situacion_pedidos(pedidos(), self.HOY).set_index('codigo')['situacion']
        self.assertEqual(tabla.to_dict(), {'P1': 'Atrasado', 'P2': 'En riesgo', 'P3': 'En riesgo', 'P4': 'A tiempo',
                                           'P5': 'Completado', 'P6': 'Cancelado'})

    def test_cartera_resume_por_situacion(self):
        tabla = analisis.cartera_pedidos(pedidos(), self.HOY)
        self.assertEqual(list(tabla.index), analisis.ORDEN_SITUACION)
        self.assertEqual(tabla.loc['En riesgo'].tolist(), [2, 50])
        self.assertEqual(tabla['pedidos'].sum(), 6)

    def test_por_cliente_solo_cuenta_lo_abierto(self):
        tabla = analisis.cartera_por_cliente(pedidos(), self.HOY)
        self.assertEqual(list(tabla.index), ['Colegio', 'Hotel'])
        self.assertEqual((tabla.loc['Hotel', 'pedidos'], tabla.loc['Hotel', 'unidades'], tabla.loc['Hotel', 'atrasados']), (2, 30, 1))

    def test_sin_pedidos(self):
        self.assertEqual(analisis.cartera_pedidos(pedidos().iloc[0:0], self.HOY)['pedidos'].sum(), 0)
        self.assertTrue(analisis.cartera_por_cliente(pedidos().iloc[0:0], self.HOY).empty)


class Ordenes(unittest.TestCase):
    def test_agrupa_por_el_lunes_de_la_semana_sin_canceladas(self):
        tabla = analisis.ordenes_por_semana(reportes.leer_ordenes(ORDENES))
        self.assertEqual(list(tabla.index), [pd.Timestamp('2026-11-02'), pd.Timestamp('2026-11-09')])
        self.assertEqual(tabla.iloc[0].to_dict(), {'ordenes_compra': 1, 'ordenes_produccion': 1,
                                                   'cantidad_compra': 7, 'cantidad_produccion': 5})
        self.assertEqual(tabla.iloc[1].to_dict(), {'ordenes_compra': 1, 'ordenes_produccion': 0,
                                                   'cantidad_compra': 9, 'cantidad_produccion': 0})

    def test_puede_agrupar_por_la_fecha_requerida(self):
        tabla = analisis.ordenes_por_semana(reportes.leer_ordenes(ORDENES), fecha='fecha_requerida')
        self.assertEqual(tabla['cantidad_compra'].to_dict(), {pd.Timestamp('2026-11-09'): 7, pd.Timestamp('2026-11-16'): 9})

    def test_solo_un_tipo_de_orden(self):
        tabla = analisis.ordenes_por_semana(reportes.leer_ordenes(ORDENES[:1]))
        self.assertEqual(tabla['ordenes_compra'].sum(), 0)
        self.assertEqual(tabla['ordenes_produccion'].sum(), 1)

    def test_sin_ordenes(self):
        tabla = analisis.ordenes_por_semana(reportes.leer_ordenes([]))
        self.assertTrue(tabla.empty)


if __name__ == '__main__':
    unittest.main()

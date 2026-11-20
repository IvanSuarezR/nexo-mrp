"""Batería de frases habladas: qué entendió el asistente de reportes y cuántas filas devolvió.
Solo lee, así que sirve en local y en producción. Uso: API=http://localhost:8080 python frases_ia.py [frase...]"""
import json
import os
import sys
import time
import urllib.error
import urllib.request

API = os.environ.get('API', 'http://localhost:8080')
EMAIL = os.environ.get('NL_EMAIL', 'rosa.justiniano@muebleschiquitanos.test')
CLAVE = os.environ.get('NL_CLAVE', '12345678')
ESPERA = int(os.environ.get('ESPERA', '15'))  # El proveedor de IA limita los tokens por minuto; con menos, responde el intérprete local.
# MODO=qbe prueba la traducción de Consultas (/qbe/interpretar) y muestra qué motor respondió (IA o LOCAL).

FRASES = [
    '¿qué me falta comprar esta semana?',
    'qué tengo que pedirle a los proveedores',
    'cuánto hay de barniz',
    'nos queda pino',
    'cuántos tornillos tenemos',
    'qué se está acabando en el almacén',
    'qué pedidos están atrasados',
    'cuáles pedidos no se han entregado todavía',
    'muéstrame los pedidos del mes pasado',
    'qué pedidos tengo para entregar esta semana',
    'quién me pidió mesas',
    'cuántas sillas nos pidieron',
    'qué vamos a producir la próxima semana',
    'qué hay que fabricar',
    'dame el plan maestro de este mes',
    'los 5 artículos que más tardan en llegar',
    'cuáles son los materiales más importantes',
    'qué productos terminados tengo',
    'quién me vende pino',
    'a cuánto compramos el barniz',
    'qué entró ayer al almacén',
    'cuáles fueron las salidas de esta semana',
    'qué ajustes de inventario se hicieron este mes',
    'qué alertas dejó el MRP',
    'hay algún problema en la última corrida',
    'cuánto vale mi inventario',
    'cuánta plata tengo metida en existencias',
    'qué me va a faltar en las próximas semanas',
    'hola, qué puedes hacer',
    'cómo vamos',
    'cuál es la capital de Francia',
    'pasame la lista de proveedores',
    'órdenes de compra de más de cien unidades',
    'artículos de clase A que se compran',
    'stock del almacén de terminados',
    # Compras, producción, lotes y lista de materiales (Sprint 3)
    'qué lleva la silla',
    'en qué productos se usa el barniz',
    'órdenes de compra por aprobar',
    'qué compras están atrasadas',
    'cuánto gastamos en compras este mes',
    'qué falta recibir de barniz',
    'compras por proveedor',
    'órdenes de producción en proceso',
    'qué se está fabricando esta semana',
    'qué producción está atrasada',
    'lotes por vencer',
    'qué lotes vencen el próximo mes',
    # Agrupaciones, fechas y sinónimos
    'stock por almacén',
    'cuántos pedidos hay por cliente',
    'total de salidas por almacén este mes',
    'movimientos de los últimos treinta días',
    'pedidos del 1 al 15 de diciembre',
    'entradas desde el 1 de noviembre',
    'los diez artículos con más stock',
    'qué materiales están agotados',
    'kardex del barniz',
    'quién es el proveedor más barato de tornillos',
]


def pedir(metodo, ruta, token=None, cuerpo=None):
    datos = json.dumps(cuerpo).encode() if cuerpo is not None else None
    req = urllib.request.Request(API + ruta, data=datos, method=metodo)
    req.add_header('Content-Type', 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            return r.status, json.loads(r.read() or b'null')
    except urllib.error.HTTPError as e:
        return e.code, e.read()[:300]


e, r = pedir('POST', '/api/auth/login', cuerpo={'email': EMAIL, 'password': CLAVE})
assert e == 200, e
t = r.get('accessToken') or r.get('token')
malas = 0
MODO = os.environ.get('MODO', 'asistente')
for frase in sys.argv[1:] or FRASES:
    ini = time.time()
    if MODO == 'qbe':
        e, a = pedir('POST', '/api/reportes/qbe/interpretar', t, {'prompt': frase})
        ms = int((time.time() - ini) * 1000)
        c = a.get('consulta') or {} if e == 200 else {}
        filtros = '; '.join(f"{f['campo']} {f['operador']} {f['valor']}{'..' + f['valorHasta'] if f.get('valorHasta') else ''}" for f in c.get('filtros') or [])
        print(f"«{frase}» {ms} ms {a.get('motor') if e == 200 else e} entendido={a.get('entendido') if e == 200 else '-'}\n   {c.get('entidad', '')} [{filtros}] agrupacion={c.get('agrupacion')}")
        time.sleep(ESPERA)
        continue
    e, a = pedir('POST', '/api/reportes/asistente-ia/consultar', t, {'pregunta': frase})
    ms = int((time.time() - ini) * 1000)
    if e != 200:
        print(f'[{e}] {frase} -> {a}')
        malas += 1
        continue
    consulta = (a.get('metadata') or {}).get('consulta') or {}
    filtros = '; '.join(f"{f['campo']} {f['operador']} {f['valor']}{'..' + f['valorHasta'] if f.get('valorHasta') else ''}" for f in consulta.get('filtros') or [])
    print(f"«{frase}» {ms} ms\n   {a['intencion']} {consulta.get('entidad', '')} [{filtros}] agrupacion={consulta.get('agrupacion')} orden={consulta.get('ordenCampo')} {consulta.get('ordenDireccion')} tam={consulta.get('tamano')} total={(a.get('metadata') or {}).get('totalResultados')}\n   {a['mensajeTexto'][:210]!r}")
    time.sleep(ESPERA)
print('errores', malas)

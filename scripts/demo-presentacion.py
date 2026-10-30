"""Carga datos de demostración en una empresa de NexoMRP para presentar el sistema.

Crea (si no existen) almacenes, artículos de una fábrica de muebles, sus estructuras (BOM),
parámetros de planificación, stock inicial con algunos movimientos del mes, proveedores, pedidos de
clientes, el plan maestro y una corrida MRP, además de un usuario por rol: Almacenero, Planificador,
Comprador y Jefe de producción. Se puede correr varias veces: lo que ya existe no se duplica y la
corrida MRP solo se hace si la empresa todavía no tiene ninguna.

La empresa debe existir y tener un plan con planificación (Intermedio o Avanzado). Las credenciales
salen de un archivo de variables (por defecto .env.verify.local) o, si en su lugar se pasa "-", de las
variables de entorno (GitHub Actions). Nunca se imprimen:

  DEMO_ADMIN_EMAIL / DEMO_ADMIN_PASSWORD                     Admin de la empresa (obligatorias)
  DEMO_ALMACENERO_EMAIL / DEMO_ALMACENERO_PASSWORD           con un archivo se generan y se agregan
  DEMO_PLANIFICADOR_EMAIL / DEMO_PLANIFICADOR_PASSWORD       si faltan; con "-" son obligatorias
  DEMO_COMPRADOR_EMAIL / DEMO_COMPRADOR_PASSWORD
  DEMO_JEFE_PRODUCCION_EMAIL / DEMO_JEFE_PRODUCCION_PASSWORD

Uso: python scripts/demo-presentacion.py [http://localhost:8080] [.env.verify.local | -]
"""
import datetime
import json
import os
import secrets
import sys
import unicodedata
import urllib.error
import urllib.request

BASE = sys.argv[1] if len(sys.argv) > 1 else 'http://localhost:8080'
ARCHIVO = sys.argv[2] if len(sys.argv) > 2 else '.env.verify.local'
DESDE_ENTORNO = ARCHIVO == '-'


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


ENV = leer_variables()


def asegurar_variable(clave, valor):
    """Agrega una variable al archivo si falta (para las cuentas que crea el script)."""
    if clave not in ENV:
        if DESDE_ENTORNO:
            raise SystemExit(f'Falta la variable {clave}.')
        with open(ARCHIVO, 'a', encoding='utf-8') as archivo:
            archivo.write(f'{clave}={valor}\n')
        ENV[clave] = valor
    return ENV[clave]


def sin_tildes(texto):
    return unicodedata.normalize('NFKD', texto).encode('ascii', 'ignore').decode()


class ErrorApi(Exception):
    pass


def llamar(metodo, ruta, cuerpo=None, token=None, ok=(200, 201, 204)):
    datos = json.dumps(cuerpo).encode() if cuerpo is not None else None
    peticion = urllib.request.Request(BASE + ruta, data=datos, method=metodo)
    peticion.add_header('Content-Type', 'application/json')
    if token:
        peticion.add_header('Authorization', 'Bearer ' + token)
    try:
        with urllib.request.urlopen(peticion, timeout=120) as respuesta:
            texto = respuesta.read()
            return json.loads(texto) if texto else None
    except urllib.error.HTTPError as error:
        detalle = error.read()[:300].decode('utf-8', 'replace')
        if error.code in ok:
            return None
        raise ErrorApi(f'{metodo} {ruta} -> {error.code}: {detalle}') from None


def iniciar_sesion(email, clave):
    return llamar('POST', '/api/auth/login', {'email': email, 'password': clave})['accessToken']


def lista(respuesta):
    if isinstance(respuesta, dict):
        for clave in ('content', 'items', 'datos'):
            if isinstance(respuesta.get(clave), list):
                return respuesta[clave]
    return respuesta or []


hoy = datetime.date.today()
TOKEN = iniciar_sesion(ENV['DEMO_ADMIN_EMAIL'], ENV['DEMO_ADMIN_PASSWORD'])
resumen = []

# Unidades de medida
registradas = lista(llamar('GET', '/api/unidades-medida', token=TOKEN))
por_simbolo = {u['simbolo'].lower(): u['id'] for u in registradas}
por_nombre = {u['nombre'].lower(): u['id'] for u in registradas}
unidades = {}
for nombre, simbolo in [('Unidad', 'und'), ('Metro cuadrado', 'm2'), ('Litro', 'l'), ('Kilogramo', 'kg')]:
    existente = por_simbolo.get(simbolo) or por_nombre.get(nombre.lower())
    unidades[simbolo] = existente or llamar(
        'POST', '/api/unidades-medida', {'nombre': nombre, 'simbolo': simbolo}, TOKEN)['id']

# Almacenes
almacenes = {a['nombre']: a['id'] for a in lista(llamar('GET', '/api/almacenes', token=TOKEN))}
for nombre in ['Almacén de Materia Prima', 'Almacén de Producto Terminado']:
    if nombre not in almacenes:
        almacenes[nombre] = llamar('POST', '/api/almacenes', {'nombre': nombre}, TOKEN)['id']
MP, PT = almacenes['Almacén de Materia Prima'], almacenes['Almacén de Producto Terminado']
resumen.append(f'{len(almacenes)} almacenes')

# Artículos: código, descripción, tipo, origen, unidad, plazo (días), consumo anual
ARTICULOS = [
    ('PT-SIL-001', 'Silla de comedor de madera', 'PRODUCTO_TERMINADO', 'FABRICADO', 'und', 1, 2400),
    ('PT-MES-001', 'Mesa de comedor para 6 personas', 'PRODUCTO_TERMINADO', 'FABRICADO', 'und', 2, 600),
    ('SE-ASI-001', 'Asiento tapizado', 'SUBENSAMBLE', 'FABRICADO', 'und', 1, 2400),
    ('MP-TAB-018', 'Tablero de madera 18 mm', 'MATERIA_PRIMA', 'COMPRADO', 'm2', 5, 1800),
    ('CP-PAT-001', 'Pata torneada de madera', 'COMPONENTE', 'COMPRADO', 'und', 4, 12000),
    ('MP-TOR-002', 'Tornillo para madera 2"', 'MATERIA_PRIMA', 'COMPRADO', 'und', 3, 50000),
    ('MP-ESP-001', 'Espuma de alta densidad', 'MATERIA_PRIMA', 'COMPRADO', 'und', 4, 2400),
    ('MP-TEL-001', 'Tela de tapiz', 'MATERIA_PRIMA', 'COMPRADO', 'm2', 6, 1500),
    ('MP-BAR-001', 'Barniz para madera', 'MATERIA_PRIMA', 'COMPRADO', 'l', 5, 400),
]
articulos = {a['codigo']: a['id'] for a in lista(llamar('GET', '/api/articulos', token=TOKEN))}
creados = 0
for codigo, descripcion, tipo, origen, unidad, plazo, consumo in ARTICULOS:
    if codigo not in articulos:
        articulos[codigo] = llamar('POST', '/api/articulos', {
            'codigo': codigo, 'descripcion': descripcion, 'tipo': tipo, 'origen': origen,
            'idUnidad': unidades[unidad], 'leadTime': plazo, 'consumoAnual': consumo,
        }, TOKEN)['id']
        creados += 1
resumen.append(f'{len(ARTICULOS)} artículos ({creados} nuevos)')
# Clasificación ABC según el consumo anual (la usan los reportes y el Pareto)
llamar('POST', '/api/articulos/calcular-abc', token=TOKEN)

# Estructuras de producto (BOM): padre -> [(componente, cantidad, merma %)]
BOMS = {
    'SE-ASI-001': [('MP-ESP-001', 1, 0), ('MP-TEL-001', 0.6, 5), ('MP-TAB-018', 0.15, 3), ('MP-TOR-002', 4, 2)],
    'PT-SIL-001': [('SE-ASI-001', 1, 0), ('CP-PAT-001', 4, 1), ('MP-TAB-018', 0.35, 3),
                   ('MP-TOR-002', 12, 2), ('MP-BAR-001', 0.1, 5)],
    'PT-MES-001': [('MP-TAB-018', 1.8, 3), ('CP-PAT-001', 4, 1), ('MP-TOR-002', 16, 2), ('MP-BAR-001', 0.4, 5)],
}
con_bom = {b.get('idArticulo') for b in lista(llamar('GET', '/api/boms', token=TOKEN))}
for padre, componentes in BOMS.items():
    if articulos[padre] not in con_bom:
        llamar('POST', '/api/boms', {
            'idArticulo': articulos[padre], 'fecha': hoy.isoformat(), 'estado': 'ACTIVO',
            'componentes': [{'idComponente': articulos[c], 'cantidad': q, 'merma': m} for c, q, m in componentes],
        }, TOKEN)
resumen.append(f'{len(BOMS)} estructuras de producto')

# Parámetros de planificación: stock de seguridad, punto de reorden, lote mínimo, múltiplo, política
PARAMETROS = {
    'PT-SIL-001': (20, 40, 1, 1, 'LOTE_A_LOTE', None),
    'PT-MES-001': (4, 8, 1, 1, 'LOTE_A_LOTE', None),
    'SE-ASI-001': (10, 20, 1, 1, 'LOTE_A_LOTE', None),
    'MP-TAB-018': (30, 60, 50, 10, 'CANTIDAD_FIJA', None),
    'CP-PAT-001': (80, 160, 100, 50, 'CANTIDAD_FIJA', None),
    'MP-TOR-002': (1000, 2000, 1000, 500, 'POQ', 2),
    'MP-ESP-001': (20, 40, 1, 1, 'POQ', 2),
    'MP-TEL-001': (15, 30, 1, 1, 'LOTE_A_LOTE', None),
    'MP-BAR-001': (5, 10, 5, 5, 'CANTIDAD_FIJA', None),
}
for codigo, (seguridad, reorden, minimo, multiplo, politica, periodos) in PARAMETROS.items():
    llamar('PUT', f'/api/articulos/{articulos[codigo]}/parametros-planificacion', {
        'stockSeguridad': seguridad, 'puntoReorden': reorden, 'loteMinimo': minimo,
        'loteMultiplo': multiplo, 'politicaLote': politica, 'periodosPoq': periodos,
    }, TOKEN)

# Stock inicial (solo si el artículo todavía no tiene existencias en ese almacén)
STOCK = [('MP-TAB-018', MP, 120), ('CP-PAT-001', MP, 300), ('MP-TOR-002', MP, 4000), ('MP-ESP-001', MP, 80),
         ('MP-TEL-001', MP, 60), ('MP-BAR-001', MP, 25), ('PT-SIL-001', PT, 30), ('PT-MES-001', PT, 6)]
saldos = {(s['idArticulo'], s['idAlmacen']) for s in lista(llamar('GET', '/api/saldos', token=TOKEN))
          if float(s.get('cantidadDisponible') or 0) > 0}
for codigo, almacen, cantidad in STOCK:
    if (articulos[codigo], almacen) not in saldos:
        llamar('POST', '/api/movimientos', {
            'idArticulo': articulos[codigo], 'idAlmacen': almacen, 'tipo': 'ENTRADA',
            'cantidad': cantidad, 'motivo': 'Inventario inicial',
        }, TOKEN)
resumen.append(f'stock inicial de {len(STOCK)} artículos')

# Movimientos del mes, para que el Kardex tenga historia: (artículo, almacén, tipo, cantidad, motivo)
MOVIMIENTOS = [
    ('MP-TOR-002', MP, 'ENTRADA', 2000, 'Compra a Ferretería Industrial Santa Cruz, factura 4512'),
    ('MP-TAB-018', MP, 'SALIDA', 18, 'Consumo del lote 14 de sillas de comedor'),
    ('CP-PAT-001', MP, 'SALIDA', 48, 'Consumo del lote 14 de sillas de comedor'),
    ('MP-TEL-001', MP, 'SALIDA', 7, 'Consumo del lote 14 de sillas de comedor'),
    ('PT-SIL-001', PT, 'SALIDA', 12, 'Despacho a Restaurante El Arriero, nota de entrega 0231'),
    ('MP-BAR-001', MP, 'AJUSTE_NEGATIVO', 2, 'Ajuste por inventario físico: envase dañado'),
    ('MP-ESP-001', MP, 'AJUSTE_POSITIVO', 3, 'Ajuste por inventario físico: piezas sin registrar'),
]
# El Kardex se consulta por almacén
motivos = {m.get('motivo') for almacen in (MP, PT)
           for m in lista(llamar('GET', f'/api/movimientos?almacenId={almacen}', token=TOKEN))}
for codigo, almacen, tipo, cantidad, motivo in MOVIMIENTOS:
    if motivo not in motivos:
        llamar('POST', '/api/movimientos', {
            'idArticulo': articulos[codigo], 'idAlmacen': almacen, 'tipo': tipo,
            'cantidad': cantidad, 'motivo': motivo,
        }, TOKEN)
        motivos.add(motivo)
resumen.append(f'{len(MOVIMIENTOS)} movimientos de inventario del mes')

# Proveedores y lo que suministran: (artículo, precio unitario USD, días de entrega)
PROVEEDORES = {
    ('Maderas del Oriente S.A.', 'Jorge Saucedo', '+591 3 3341122', 'ventas@maderasdeloriente.test', 5):
        [('MP-TAB-018', 18.5, 5), ('CP-PAT-001', 3.2, 4)],
    ('Ferretería Industrial Santa Cruz', 'Patricia Ortiz', '+591 3 3529870', 'pedidos@ferreteriasc.test', 3):
        [('MP-TOR-002', 0.04, 3), ('MP-BAR-001', 6.9, 5)],
    ('Textiles Andinos S.R.L.', 'Rubén Mamani', '+591 2 2481300', 'comercial@textilesandinos.test', 6):
        [('MP-TEL-001', 7.4, 6), ('MP-ESP-001', 4.1, 4)],
}
proveedores = {p['razonSocial']: p['id'] for p in lista(llamar('GET', '/api/proveedores', token=TOKEN))}
for (razon, contacto, telefono, email, plazo), suministros in PROVEEDORES.items():
    if razon not in proveedores:
        proveedores[razon] = llamar('POST', '/api/proveedores', {
            'razonSocial': razon, 'contacto': contacto, 'telefono': telefono, 'email': email, 'leadTimeDias': plazo,
        }, TOKEN)['id']
        for codigo, precio, dias in suministros:
            llamar('POST', f'/api/proveedores/{proveedores[razon]}/articulos', {
                'idArticulo': articulos[codigo], 'precioUnitario': precio, 'tiempoEntregaDias': dias,
                'esPredeterminado': True,
            }, TOKEN, ok=(200, 201, 409))
resumen.append(f'{len(PROVEEDORES)} proveedores')

# Pedidos de clientes confirmados en las próximas semanas
PEDIDOS = [
    ('Hotel Los Tajibos', 14, [('PT-SIL-001', 120), ('PT-MES-001', 20)]),
    ('Restaurante El Arriero', 21, [('PT-SIL-001', 40), ('PT-MES-001', 8)]),
    ('Unidad Educativa San Andrés', 35, [('PT-SIL-001', 200)]),
    ('Mueblería El Roble', 28, [('PT-MES-001', 10), ('PT-SIL-001', 60)]),
    ('Condominio Las Palmas', 49, [('PT-SIL-001', 24), ('PT-MES-001', 4)]),
]
existentes = {p.get('cliente') for p in lista(llamar('GET', '/api/pedidos-clientes', token=TOKEN))}
for cliente, dias, lineas in PEDIDOS:
    if cliente not in existentes:
        llamar('POST', '/api/pedidos-clientes', {
            'cliente': cliente,
            'fechaComprometida': (hoy + datetime.timedelta(days=dias)).isoformat(),
            'lineas': [{'idArticulo': articulos[c], 'cantidad': q} for c, q in lineas],
        }, TOKEN)
resumen.append(f'{len(PEDIDOS)} pedidos de clientes')

# Plan maestro y MRP: solo la primera vez, para no sumar una corrida en cada ejecución del script
if lista(llamar('GET', '/api/mrp/corridas', token=TOKEN)):
    resumen.append('la empresa ya tenía corridas MRP (no se repite)')
else:
    llamar('POST', '/api/mps/consolidar', {
        'desde': hoy.isoformat(), 'hasta': (hoy + datetime.timedelta(weeks=8)).isoformat(),
    }, TOKEN)
    corrida = llamar('POST', '/api/mrp/ejecutar', {'tipo': 'OFICIAL', 'observaciones': 'Corrida de demostración'}, TOKEN)
    resumen.append(f"corrida MRP {corrida.get('codigo')} con {corrida.get('totalOrdenesGeneradas')} órdenes planificadas")

# Un usuario por rol (nivel Usuario); con un archivo, la contraseña se genera y se guarda en él
roles = {r['nombre']: r['id'] for r in lista(llamar('GET', '/api/roles', token=TOKEN))}
usuarios = {u['email'] for u in lista(llamar('GET', '/api/users', token=TOKEN))}
dominio = ENV['DEMO_ADMIN_EMAIL'].split('@', 1)[1]
EQUIPO = [('ALMACENERO', 'Luis', 'Vaca', 'ALMACENERO'),
          ('PLANIFICADOR', 'Ana', 'Suárez', 'PLANIFICADOR'),
          ('COMPRADOR', 'Carla', 'Rojas', 'COMPRADOR'),
          ('JEFE_PRODUCCION', 'Marco', 'Gutiérrez', 'JEFE_PRODUCCION')]
for prefijo, nombre, apellido, rol in EQUIPO:
    email = asegurar_variable(f'DEMO_{prefijo}_EMAIL', sin_tildes(f'{nombre}.{apellido}@{dominio}').lower())
    clave = asegurar_variable(f'DEMO_{prefijo}_PASSWORD', 'Demo-' + secrets.token_urlsafe(9))
    if email not in usuarios:
        llamar('POST', '/api/users', {
            'nombre': nombre, 'apellido': apellido, 'email': email, 'password': clave,
            'passwordConfirmation': clave, 'rolIds': [roles[rol]],
        }, TOKEN)
origen = 'variables de entorno' if DESDE_ENTORNO else ARCHIVO
resumen.append(f'usuarios Almacenero, Planificador, Comprador y Jefe de producción (credenciales en {origen})')

print('Datos de demostración listos: ' + '; '.join(resumen) + '.')

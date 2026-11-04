"""Descarga cada reporte en Excel, PDF y CSV y lo lee por dentro: fechas sin formato, números en inglés, códigos internos."""
import io
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
import zipfile

sys.path.insert(0, os.path.join(os.getcwd(), 'py'))  # pypdf se instala aparte: pip install --target py pypdf
from pypdf import PdfReader  # noqa: E402

API = sys.argv[1] if len(sys.argv) > 1 else 'http://localhost:8080'
SALIDA = sys.argv[2] if len(sys.argv) > 2 else 'exportes'
os.makedirs(SALIDA, exist_ok=True)

MALOS = [
    ('fecha ISO', re.compile(r'\b20\d{2}-\d{2}-\d{2}\b')),
    ('instante', re.compile(r'\d{2}:\d{2}:\d{2}(\.\d+)?Z')),
    ('número inglés', re.compile(r'\b\d{1,3}(,\d{3})+\.\d{1,2}\b')),
    ('decimal con punto', re.compile(r'(?<![\d.,/])\d+\.(\d{1,2}|\d{4})(?![\d.,/])')),  # 2.000 es dos mil
    ('código', re.compile(r'\b[A-Z]{3,}_[A-Z_]{3,}\b')),
    ('null', re.compile(r'\b(null|undefined|NaN)\b')),
]


def pedir(metodo, ruta, cuerpo=None, token=None):
    datos = json.dumps(cuerpo).encode() if cuerpo is not None else None
    req = urllib.request.Request(API + ruta, data=datos, method=metodo)
    if datos:
        req.add_header('Content-Type', 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            return r.status, r.read(), r.headers.get('Content-Disposition', '')
    except urllib.error.HTTPError as e:
        return e.code, e.read()[:200], ''


def texto_xlsx(contenido):
    z = zipfile.ZipFile(io.BytesIO(contenido))
    ns = {'m': 'http://schemas.openxmlformats.org/spreadsheetml/2006/main'}
    comunes = []
    if 'xl/sharedStrings.xml' in z.namelist():
        for si in ET.fromstring(z.read('xl/sharedStrings.xml')).findall('m:si', ns):
            comunes.append(''.join(t.text or '' for t in si.iter('{%s}t' % ns['m'])))
    lineas = []
    for nombre in sorted(n for n in z.namelist() if n.startswith('xl/worksheets/sheet')):
        for fila in ET.fromstring(z.read(nombre)).iter('{%s}row' % ns['m']):
            celdas = []
            for c in fila.findall('m:c', ns):
                v = c.find('m:v', ns)
                i = c.find('m:is', ns)
                if c.get('t') == 's' and v is not None:
                    celdas.append(comunes[int(v.text)])
                elif i is not None:
                    celdas.append(''.join(t.text or '' for t in i.iter('{%s}t' % ns['m'])))
                elif v is not None:
                    celdas.append('#' + v.text)  # número de verdad: lo formatea el Excel
            lineas.append(' | '.join(celdas))
    return lineas


def texto_pdf(contenido):
    lector = PdfReader(io.BytesIO(contenido))
    lineas = []
    for pagina in lector.pages[:3]:
        lineas.extend((pagina.extract_text() or '').splitlines())
    return lineas


def revisar(nombre, formato, contenido, muestra=6):
    ruta = os.path.join(SALIDA, f'{nombre}.{formato}')
    with open(ruta, 'wb') as f:
        f.write(contenido)
    if formato == 'xlsx':
        lineas = texto_xlsx(contenido)
    elif formato == 'pdf':
        lineas = texto_pdf(contenido)
    else:
        lineas = contenido.decode('utf-8-sig', 'replace').splitlines()
    print(f'\n=== {nombre}.{formato}: {len(lineas)} líneas, {len(contenido)} bytes')
    for l in lineas[:muestra]:
        print('   ', l[:170])
    hallados = {}
    for l in lineas:
        limpia = re.sub(r'#\S+', '', l) if formato == 'xlsx' else l
        for etiqueta, patron in MALOS:
            m = patron.search(limpia)
            if m:
                hallados.setdefault(etiqueta, []).append(m.group(0))
    for etiqueta, valores in hallados.items():
        print(f'   !! {etiqueta}: {len(valores)} (por ejemplo {valores[:3]})')


_, s, _ = pedir('POST', '/api/auth/login', {'email': 'rosa.justiniano@muebleschiquitanos.test', 'password': '12345678'})
T = json.loads(s)['accessToken']

for ruta, nombre in (('/api/reportes/inventario-proyectado/export', 'inventario'), ('/api/reportes/faltantes-criticos/export', 'faltantes')):
    for formato in ('xlsx', 'pdf'):
        c, d, _ = pedir('GET', f'{ruta}?formato={formato}', token=T)
        if c != 200:
            print('!!', nombre, formato, c, d[:120])
            continue
        revisar(nombre, formato, d)

_, cat, _ = pedir('GET', '/api/reportes/catalogo', token=T)
codigos = [r.get('codigo') for r in json.loads(cat)] if cat[:1] == b'[' else []
print('\ncatálogo', codigos)
# Inventario proyectado y faltantes se descargan por su propia ruta, arriba.
for codigo in [c for c in codigos if c not in ('INVENTARIO_PROYECTADO', 'FALTANTES_CRITICOS')]:
    for formato in ('xlsx', 'pdf'):
        c, d, _ = pedir('GET', f'/api/reportes/catalogo/exportar?codigoReporte={urllib.parse.quote(codigo)}&formato={formato}', token=T)
        if c != 200:
            print('!!', codigo, formato, c, d[:160])
            continue
        revisar(f'catalogo-{codigo}', formato, d)

for entidad in ('PEDIDOS_CLIENTE', 'ORDENES_MRP', 'EXCEPCIONES_MRP', 'MOVIMIENTOS_INVENTARIO'):
    for formato in ('xlsx', 'pdf', 'csv'):
        c, d, _ = pedir('POST', f'/api/reportes/qbe/exportar?formato={formato}', {'entidad': entidad, 'filtros': []}, token=T)
        if c != 200:
            print('!!', entidad, formato, c, d[:160])
            continue
        revisar(f'qbe-{entidad}', formato, d)

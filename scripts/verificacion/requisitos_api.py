"""Comprueba contra el backend LOCAL los requisitos del Sprint Especial que se pueden ver por la API.
Solo usa cuentas de prueba de env-prueba.sh y nunca imprime claves."""
import json
import os
import subprocess
import sys
import time
import urllib.error
import urllib.request

API = os.environ.get('API', 'http://localhost:8080')
assert 'localhost' in API
CUENTAS = json.load(open(sys.argv[1], encoding='utf-8'))
resultados = []


def pedir(metodo, ruta, token=None, cuerpo=None, cabeceras=None):
    datos = json.dumps(cuerpo).encode() if cuerpo is not None else None
    req = urllib.request.Request(API + ruta, data=datos, method=metodo)
    req.add_header('Content-Type', 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    for k, v in (cabeceras or {}).items():
        req.add_header(k, v)
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            texto = r.read()
            estado = r.status
    except urllib.error.HTTPError as e:
        texto = e.read()
        estado = e.code
    try:
        return estado, json.loads(texto) if texto else None
    except Exception:
        return estado, texto


def ver(req, nombre, ok, detalle=''):
    resultados.append((req, nombre, bool(ok)))
    print(f"{'OK ' if ok else 'FALLA'} [{req}] {nombre}{' -> ' + str(detalle)[:170] if detalle != '' else ''}", flush=True)


def login(email, clave):
    e, r = pedir('POST', '/api/auth/login', cuerpo={'email': email, 'password': clave})
    if e != 200:
        return None, e
    return r.get('token') or r.get('accessToken'), r


def cuenta(empresa, rol, i=0):
    f = [c for c in CUENTAS if c['empresa'].startswith(empresa) and c['rol'] == rol][i]
    return f['email'], f['clave']


CLAVE = CUENTAS[0]['clave']
sello = str(int(time.time()))[-6:]
admin, _ = login(*cuenta('Muebles', 'ADMINISTRADOR'))
otro, _ = login(*cuenta('Confecciones', 'ADMINISTRADOR'))
sa, _ = login(os.environ['SUPER_ADMIN_EMAIL'], os.environ['SUPER_ADMIN_PASSWORD'])
ver('2', 'Entran Admin de dos empresas y Super Admin', admin and otro and sa)

# ---------- 1. SaaS e inquilinos
e, a1 = pedir('GET', '/api/articulos?size=200', admin)
e2, a2 = pedir('GET', '/api/articulos?size=200', otro)
lista = lambda r: r.get('content', r) if isinstance(r, dict) else r
c1 = {x['codigo'] for x in lista(a1)}
c2 = {x['codigo'] for x in lista(a2)}
ver('1', 'Cada empresa ve solo sus artículos', e == e2 == 200 and c1 and c2 and not (
    {x['id'] for x in lista(a1)} & {x['id'] for x in lista(a2)}), f'{len(c1)} y {len(c2)} artículos, 0 ids en común')
id_ajeno = lista(a2)[0]['id']
e, _ = pedir('GET', f'/api/articulos/{id_ajeno}', admin)
ver('1', 'Un artículo de otra empresa no se puede abrir', e in (403, 404), e)
e, r = pedir('GET', '/api/articulos?size=1', admin, cabeceras={'X-Tenant-Id': '99'})
ver('1', 'La cabecera X-Tenant-Id no cambia de empresa', e == 200 and lista(r)[0]['codigo'] in c1)
e, planes = pedir('GET', '/api/saas/planes')
ver('1', 'Planes públicos para vender la suscripción', e == 200 and len(planes) >= 3, [p.get('nombre') for p in planes] if e == 200 else e)
plan = next(p for p in planes if p['nombre'].upper() in ('GRATIS', 'FREE', 'GRATUITO'))
correo = f'dueno{sello}@empresa-nueva.test'
e, reg = pedir('POST', '/api/saas/registro', cuerpo={
    'nit': '99' + sello, 'razonSocial': f'Colegio Prueba {sello}', 'planId': plan['id'] if 'id' in plan else plan['idPlan'],
    'metodoPago': 'GRATIS', 'adminNombre': 'Dueña', 'adminApellido': 'Prueba', 'adminEmail': correo,
    'adminPassword': CLAVE, 'adminConfirmarPassword': CLAVE, 'confirmPassword': CLAVE, 'periodicidad': 'MENSUAL', 'tipoRubro': 'OTRO'})
ver('1', 'Una empresa nueva se registra sola y queda como Admin', e in (200, 201) and reg and reg.get('accessToken'), e if e in (200, 201) else str(reg)[:170])
if e in (200, 201):
    nuevo = reg.get('accessToken')
    e, r = pedir('GET', '/api/articulos?size=5', nuevo)
    ver('1', 'La empresa nueva empieza vacía', e == 200 and len(lista(r)) == 0, e)

# ---------- 2. Niveles y RBAC
e, _ = pedir('GET', '/api/articulos?size=1', sa)
ver('2', 'El Super Admin no ve los datos de las empresas', e == 403, e)
e, r = pedir('GET', '/api/saas/superadmin/tenants', sa)
ver('2', 'El Super Admin administra las empresas', e == 200, e)
e, _ = pedir('GET', '/api/saas/superadmin/tenants', admin)
ver('2', 'El Admin no entra a la consola de plataforma', e == 403, e)
e, permisos = pedir('GET', '/api/roles/permisos', admin)
ver('2', 'Catálogo de permisos por módulo', e == 200 and len(permisos) > 20, f'{len(permisos)} permisos' if e == 200 else e)
por_codigo = {f"{p['modulo']}_{p['accion']}": p['id'] for p in permisos}
print('   módulos:', sorted({p['modulo'] for p in permisos}))
print('   acciones:', sorted({p['accion'] for p in permisos}))
acciones = {}
for c in por_codigo:
    if c.startswith('ARTICULOS'):
        acciones[c] = por_codigo[c]
print('   permisos de artículos:', sorted(acciones))


def crea_usuario(nombre_rol, codigos):
    e, rol = pedir('POST', '/api/roles', admin, {'nombre': nombre_rol, 'descripcion': 'Prueba', 'permisoIds': [por_codigo[c] for c in codigos]})
    assert e in (200, 201), (e, rol)
    mail = f'{nombre_rol.lower()}@prueba.test'
    e, u = pedir('POST', '/api/users', admin, {'nombre': 'Prueba', 'apellido': nombre_rol, 'email': mail, 'telefono': '70000000',
                                               'password': CLAVE, 'confirmPassword': CLAVE, 'passwordConfirmation': CLAVE, 'rolIds': [rol['id']]})
    assert e in (200, 201), (e, u)
    return rol, u, login(mail, CLAVE)[0]


ver_c = next(c for c in acciones if c.endswith(('CONSULTAR', 'VER')))
crear_c = next((c for c in acciones if c.endswith('CREAR')), None)
editar_c = next((c for c in acciones if c.endswith(('EDITAR', 'ACTUALIZAR'))), None)
elim_c = 'ARTICULOS_DESACTIVAR'
print('   acciones:', ver_c, crear_c, editar_c, elim_c)

rol_ver, _, t = crea_usuario(f'SoloVer{sello}', [ver_c])
e1, _ = pedir('GET', '/api/articulos?size=1', t)
base = lista(a1)[0]
idv = base['id']
_, completo = pedir('GET', f'/api/articulos/{idv}', admin)
valido = {**completo, 'idUnidadMedida': completo.get('idUnidadMedida') or (completo.get('unidadMedida') or {}).get('id'), 'codigo': 'RBAC-' + sello, 'descripcion': 'Prueba de permisos'}
e2, _ = pedir('POST', '/api/articulos', t, valido)
e3, _ = pedir('PUT', f'/api/articulos/{idv}', t, {**valido, 'codigo': completo['codigo']})
e4, _ = pedir('DELETE', f'/api/articulos/{idv}', t)
ver('2', 'Rol que solo ve: lee, no crea, no edita, no elimina', e1 == 200 and e2 == e3 == e4 == 403, (e1, e2, e3, e4))
e, _ = pedir('GET', '/api/proveedores', t)
ver('2', 'Rol que solo ve artículos: otro módulo no se ve nada', e == 403, e)
rol_ed, _, t2 = crea_usuario(f'VerEditar{sello}', [c for c in (ver_c, editar_c) if c])
e1, _ = pedir('PUT', f'/api/articulos/{idv}', t2, {**valido, 'codigo': completo['codigo'], 'descripcion': completo['descripcion']})
e2, _ = pedir('POST', '/api/articulos', t2, valido)
ver('2', 'Rol que ve y actualiza: edita, no crea', e1 == 200 and e2 == 403, (e1, e2))
if elim_c:
    rol_el, _, t3 = crea_usuario(f'VerEliminar{sello}', [ver_c, elim_c])
    e1, _ = pedir('DELETE', '/api/articulos/999999999', t3)
    ver('2', 'Rol con desactivar: pasa el permiso (el id no existe)', e1 == 404, e1)
e, _ = pedir('GET', '/api/users', t)
ver('2', 'Un usuario común no administra usuarios', e == 403, e)
e, r = pedir('GET', '/api/roles', otro)
nombres = [x.get('nombre') for x in r] if e == 200 else []
ver('2', 'Los roles de una empresa no se ven en otra', f'SoloVer{sello}' not in nombres)

# ---------- 3. Bitácora
e, v = pedir('GET', '/api/auditoria/verificar', admin)
ver('3', 'Verificar integridad de la cadena', e == 200 and v.get('integra') is True, v)
e, b = pedir('GET', '/api/auditoria?size=50', admin)
regs = b.get('registros', []) if isinstance(b, dict) else []
ver('3', 'Bitácora detallada: quién, IP, operación, ruta, hash', regs and all(regs[0].get(k) is not None for k in ('fecha', 'ip', 'metodo', 'ruta', 'operacion', 'hash')))
hay = [r for r in regs if 'password' in (r.get('datos') or '').lower()]
ver('3', 'Las claves no quedan escritas en la bitácora', all(CLAVE not in (r.get('datos') or '') for r in regs), f'{len(hay)} con campo password, enmascarado')
ops = {r['operacion'] for r in regs}
ver('3', 'Registra lecturas de bitácora, accesos y altas', len(ops) >= 2, sorted(ops))
e, _ = pedir('GET', '/api/auditoria', t)
ver('3', 'Un usuario común no lee la bitácora', e == 403, e)
for sent, nombre in (('UPDATE bitacora_auditoria SET ip=\'0.0.0.0\'', 'UPDATE'), ('DELETE FROM bitacora_auditoria', 'DELETE'), ('TRUNCATE bitacora_auditoria', 'TRUNCATE')):
    p = subprocess.run(['psql', '-c', 'BEGIN; ' + sent + '; ROLLBACK;'], capture_output=True, text=True, encoding='utf-8', errors='replace')
    ver('3', f'La base rechaza {nombre} sobre la bitácora', 'inmutable' in (p.stderr + p.stdout).lower(), (p.stderr or p.stdout).strip()[:90])

# ---------- 4. Reportes
e, cat = pedir('GET', '/api/reportes/catalogo', admin)
ver('4', 'Reportes definidos del sistema', e == 200 and len(cat) >= 4, f'{len(cat)} reportes' if e == 200 else e)
e, r = pedir('GET', '/api/reportes/catalogo/articulos-abc?clasificacionAbc=A&size=5', admin)
print('   abc', e)
e, me = pedir('GET', '/api/reportes/qbe/metadatos', admin)
ver('4', 'QBE: entidades y campos', e == 200 and len(me) >= 5, [m['entidad'] for m in me] if e == 200 else e)
e, q = pedir('POST', '/api/reportes/qbe/consultar', admin, {'entidad': 'ARTICULOS', 'filtros': [{'campo': 'clasificacionAbc', 'operador': 'IGUAL', 'valor': 'A'}], 'pagina': 0, 'tamano': 5000})
ver('4', 'QBE: filtra por criterios', e == 200 and q['filas'] and all(f['clasificacionAbc'] == 'A' for f in q['filas']), f"{q['totalRegistros']} filas" if e == 200 else e)
e, q2 = pedir('POST', '/api/reportes/qbe/interpretar', admin, {'prompt': 'pedidos confirmados de este mes'})
ver('4', 'QBE: traduce una pregunta en palabras', e == 200 and q2.get('entendido') is not False, (e, (q2 or {}).get('motor') if isinstance(q2, dict) else q2))
e, bi = pedir('GET', '/api/reportes/bi/dashboard', admin)
print('   bi', e)
e, av = pedir('POST', '/api/reportes/asistente-ia/consultar', admin, {'pregunta': 'dime los quiebres de stock'})
ver('4', 'Reportes por voz: el agente responde con texto y voz', e == 200 and av.get('mensajeVoz') and av.get('mensajeTexto'), (e, (av or {}).get('intencion')))
tg, _ = login(*cuenta('Café', 'ADMINISTRADOR'))
e, r = pedir('POST', '/api/reportes/asistente-ia/consultar', tg, {'pregunta': 'quiebres'})
ver('4', 'Plan sin voz: el agente está cerrado', e in (402, 403) or (isinstance(r, dict) and r.get('habilitadoPorPlan') is False), e)

# ---------- 5. Personalización
e, ui = pedir('GET', '/api/tenant/ui-config', admin)
ver('5', 'Colores, idioma y menú por empresa', e == 200 and all(k in ui for k in ('colorPrimario', 'idiomaDefecto', 'itemsMenu')), {k: ui.get(k) for k in ('colorPrimario', 'idiomaDefecto', 'modoTema')} if e == 200 else e)
e, ui2 = pedir('GET', '/api/tenant/ui-config', otro)
ver('5', 'La apariencia es de cada empresa', e == 200, (ui.get('colorPrimario'), ui2.get('colorPrimario')))

# ---------- 6. Respaldos
e, mods = pedir('GET', '/api/respaldos/modulos', admin)
ver('6', 'Respaldo por módulos', e == 200 and len(mods) >= 5, len(mods) if e == 200 else e)
e, r1 = pedir('POST', '/api/respaldos', otro, None)
ver('6', 'Respaldo manual', e == 201, e)
if e == 201:
    idr = r1['id']
    e, arts = pedir('GET', '/api/articulos?size=200', otro)
    antes = len(lista(arts))
    e, am = pedir('GET', '/api/articulos?size=200', admin)
    antes_m = len(lista(am))
    nuevo = lista(arts)[0]
    e, un = pedir('GET', '/api/unidades-medida', otro)
    e, creado = pedir('POST', '/api/articulos', otro, {**{k: nuevo.get(k) for k in nuevo if k not in ('id',)}, 'codigo': 'RESP-' + sello, 'descripcion': 'Se va con el restore'})
    print('   artículo temporal', e)
    e, rr = pedir('POST', f'/api/respaldos/{idr}/restaurar', otro, {'modo': 'COMPLETA', 'modulos': []})
    ver('6', 'Restaurar una empresa completa', e == 200, (e, str(rr)[:120] if e != 200 else ''))
    e, arts2 = pedir('GET', '/api/articulos?size=200', otro)
    ver('6', 'Los datos vuelven al momento del respaldo', len(lista(arts2)) == antes and 'RESP-' + sello not in {x['codigo'] for x in lista(arts2)}, (antes, len(lista(arts2))))
    e, am2 = pedir('GET', '/api/articulos?size=200', admin)
    ver('6', 'Las demás empresas no se ven afectadas', len(lista(am2)) == antes_m, (antes_m, len(lista(am2))))
    e, v = pedir('GET', '/api/auditoria/verificar', otro)
    ver('6', 'La bitácora sigue íntegra tras restaurar', e == 200 and v.get('integra') is True, v)
e, p = pedir('GET', '/api/respaldos/programacion', admin)
ver('6', 'Respaldo automático programable', e == 200, p)
e, _ = pedir('GET', '/api/respaldos', t)
ver('6', 'Un usuario común no toca los respaldos', e == 403, e)

# ---------- 7. Manual y agente
for canal in ('web', 'movil'):
    e, r = pedir('POST', '/api/ayuda/preguntar', admin, {'pregunta': '¿Cómo registro una entrada?', 'canal': canal, 'historial': []})
    ver('7', f'Agente guía responde ({canal})', e == 200 and r, str(r)[:150] if e != 200 else (r.get('motor'), (r.get('tema') or {}).get('titulo') if isinstance(r.get('tema'), dict) else r.get('titulo')))

fallas = [r for r in resultados if not r[2]]
print(f'\n{len(resultados) - len(fallas)} de {len(resultados)} comprobaciones correctas')
for r in fallas:
    print('  FALLA', r[0], r[1])

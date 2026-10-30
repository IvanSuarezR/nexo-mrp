"""Prueba E2E de API de los modulos del Sprint 1 y 2 de NexoMRP contra un backend en ejecucion.

Uso: python scripts/e2e-sprint2.py http://localhost:8080 .env.verify.local

El archivo de entorno (ignorado por git, `*.local`) debe definir NEXO_ADMIN_EMAIL y
NEXO_ADMIN_PASSWORD; con SUPER_ADMIN_EMAIL y SUPER_ADMIN_PASSWORD verifica ademas la consola y los
reportes de la plataforma. Crea datos de prueba con un sufijo aleatorio, asi que debe ejecutarse contra
una base desechable, nunca contra produccion. No imprime credenciales; cada verificacion se reporta
como OK/FALLA. Ver docs/sprint-2/verificacion-2026-10-28.md.
"""
import datetime as dt
import json
import secrets
import string
import sys
import urllib.error
import urllib.parse
import urllib.request

BASE = sys.argv[1].rstrip('/')
ENV = dict(l.strip().split('=', 1) for l in open(sys.argv[2], encoding='utf8') if '=' in l)
RES = []
SUF = secrets.token_hex(3).upper()


def call(method, path, body=None, token=None, raw=False, headers=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    if data is not None:
        req.add_header('Content-Type', 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    for k, v in (headers or {}).items():
        req.add_header(k, v)
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            payload = r.read()
            ctype = r.headers.get('Content-Type', '')
            if raw:
                return r.status, payload, ctype
            return r.status, (json.loads(payload) if payload and 'json' in ctype else payload.decode('utf8', 'replace')), ctype
    except urllib.error.HTTPError as e:
        payload = e.read()
        try:
            payload = json.loads(payload)
        except Exception:
            payload = payload.decode('utf8', 'replace')[:300]
        return e.code, payload, ''


def check(modulo, nombre, cond, detalle=''):
    RES.append((modulo, nombre, bool(cond), detalle))
    print(('OK   ' if cond else 'FALLA') + f' [{modulo}] {nombre}' + (f' -> {detalle}' if detalle and not cond else ''))
    return cond


def items(p):
    if isinstance(p, dict):
        for k in ('content', 'items', 'data', 'filas'):
            if isinstance(p.get(k), list):
                return p[k]
    return p if isinstance(p, list) else []


def main():
    hoy = dt.date.today()
    # ---------- HU-01 Autenticacion ----------
    s, b, _ = call('POST', '/api/auth/login', {'email': ENV['NEXO_ADMIN_EMAIL'], 'password': ENV['NEXO_ADMIN_PASSWORD']})
    if not check('HU-01 Auth', 'login admin', s == 200 and isinstance(b, dict) and b.get('accessToken'), f'{s} {b}'):
        return
    T = b['accessToken']
    s, b, _ = call('POST', '/api/auth/login', {'email': ENV['NEXO_ADMIN_EMAIL'], 'password': 'incorrecta-123'})
    check('HU-01 Auth', 'login con clave errada rechazado', s in (400, 401), s)
    s, me, _ = call('GET', '/api/auth/me', token=T)
    check('HU-01 Auth', 'GET /me', s == 200 and 'password' not in json.dumps(me).lower(), s)
    s, _, _ = call('GET', '/api/articulos')
    check('HU-01 Auth', 'API protegida sin token -> 401', s == 401, s)

    # ---------- HU-02/03 Usuarios y roles ----------
    s, roles, _ = call('GET', '/api/roles', token=T)
    check('HU-03 Roles', 'listar roles', s == 200 and len(items(roles)) >= 5, s)
    s, perms, _ = call('GET', '/api/roles/permisos', token=T)
    modulos = {p.get('modulo') for p in items(perms)} if s == 200 else set()
    check('HU-03 Roles', 'permisos Sprint 2 sembrados (PEDIDOS, MPS, PROVEEDORES, MRP)',
          {'PEDIDOS', 'MPS', 'PROVEEDORES'} <= modulos and any(m and 'MRP' in m for m in modulos), sorted(m for m in modulos if m))
    rol_alm = next((r['id'] for r in items(roles) if r.get('nombre') == 'ALMACENERO'), None)
    clave = 'Tt' + ''.join(secrets.choice(string.ascii_letters + string.digits) for _ in range(12)) + '7!'
    email_u = f'almacenero.{SUF.lower()}@prueba.local'
    s, u, _ = call('POST', '/api/users', {'nombre': 'Ana', 'apellido': 'Prueba', 'email': email_u, 'telefono': '70000000',
                                          'password': clave, 'passwordConfirmation': clave, 'rolIds': [rol_alm]}, token=T)
    check('HU-02 Usuarios', 'crear usuario ALMACENERO', s in (200, 201), f'{s} {u}')
    check('HU-02 Usuarios', 'respuesta sin password/hash', 'hash' not in json.dumps(u).lower() and clave not in json.dumps(u), '')
    s, lst, _ = call('GET', '/api/users', token=T)
    check('HU-02 Usuarios', 'listar usuarios', s == 200 and any(x.get('email') == email_u for x in items(lst)), s)
    s, b, _ = call('POST', '/api/auth/login', {'email': email_u, 'password': clave})
    TU = b.get('accessToken') if s == 200 and isinstance(b, dict) else None
    check('HU-02 Usuarios', 'login usuario regular', TU, f'{s}')

    # ---------- HU-04 Configuracion ----------
    s, cfg, _ = call('GET', '/api/configuracion', token=T)
    check('HU-04 Config', 'GET configuracion', s == 200, s)
    s, unidades, _ = call('GET', '/api/unidades-medida', token=T)
    check('HU-04 Config', 'GET unidades de medida', s == 200 and items(unidades), s)
    unidad = items(unidades)[0]['id']
    s, cal, _ = call('GET', '/api/configuracion/calendario', token=T)
    check('HU-04 Config', 'GET calendario', s == 200, s)

    # ---------- HU-05/06/13 Articulos ----------
    def art(cod, desc, tipo, origen, lead, consumo):
        s, a, _ = call('POST', '/api/articulos', {'idUnidad': unidad, 'codigo': cod + SUF, 'descripcion': desc, 'tipo': tipo,
                                                  'origen': origen, 'leadTime': lead, 'consumoAnual': consumo}, token=T)
        check('HU-05 Articulos', f'crear {cod}', s in (200, 201), f'{s} {a}')
        return a.get('id') if isinstance(a, dict) else None

    pt = art('PT-', 'Silla de prueba E2E', 'PRODUCTO_TERMINADO', 'FABRICADO', 1, 5000)
    ca = art('CA-', 'Pata metalica E2E', 'COMPONENTE', 'COMPRADO', 2, 20000)
    cb = art('CB-', 'Asiento E2E', 'COMPONENTE', 'COMPRADO', 1, 800)
    s, b, _ = call('GET', f'/api/articulos?search=PT-{SUF}', token=T)
    check('HU-05 Articulos', 'listar/buscar articulos', s == 200, s)
    s, b, _ = call('POST', '/api/articulos/calcular-abc', token=T)
    check('HU-06 ABC', 'calcular ABC', s in (200, 204), f'{s} {b}')
    s, b, _ = call('PUT', f'/api/articulos/{ca}/parametros-planificacion',
                   {'stockSeguridad': 5, 'puntoReorden': 10, 'loteMinimo': 25, 'loteMultiplo': 1, 'politicaLote': 'CANTIDAD_FIJA',
                    'periodosPoq': None}, token=T)
    check('HU-13 Parametros', 'PUT parametros (CANTIDAD_FIJA)', s == 200, f'{s} {b}')
    s, b, _ = call('PUT', f'/api/articulos/{cb}/parametros-planificacion',
                   {'stockSeguridad': 0, 'puntoReorden': 0, 'loteMinimo': 1, 'loteMultiplo': 1, 'politicaLote': 'POQ', 'periodosPoq': 2}, token=T)
    check('HU-20 Lotes', 'PUT parametros (POQ)', s == 200, f'{s} {b}')
    s, b, _ = call('GET', f'/api/articulos/{ca}/parametros-planificacion', token=T)
    check('HU-13 Parametros', 'GET parametros', s == 200, s)

    # ---------- HU-07/08 BOM ----------
    s, bom, _ = call('POST', '/api/boms', {'idArticulo': pt, 'fecha': str(hoy), 'estado': 'ACTIVO', 'componentes': [
        {'idComponente': ca, 'cantidad': 4, 'merma': 0}, {'idComponente': cb, 'cantidad': 1, 'merma': 0}]}, token=T)
    check('HU-07 BOM', 'crear BOM activo', s in (200, 201), f'{s} {bom}')
    s, b, _ = call('GET', f'/api/articulos/{pt}/explosion', token=T)
    check('HU-08 Explosion', 'explosion PT', s == 200 and 'CA-' in json.dumps(b), s)
    s, b, _ = call('GET', f'/api/articulos/{ca}/implosion', token=T)
    check('HU-08 Explosion', 'implosion componente', s == 200 and 'PT-' in json.dumps(b), s)

    # ---------- HU-10/11/12 Inventario ----------
    s, alm, _ = call('POST', '/api/almacenes', {'nombre': 'Almacen E2E ' + SUF}, token=T)
    check('HU-10 Almacenes', 'crear almacen', s in (200, 201), f'{s} {alm}')
    alm_id = alm.get('id') if isinstance(alm, dict) else None
    s, ub, _ = call('POST', f'/api/almacenes/{alm_id}/ubicaciones', {'nombre': 'A-01'}, token=T)
    check('HU-10 Almacenes', 'crear ubicacion', s in (200, 201), f'{s} {ub}')
    ub_id = ub.get('id') if isinstance(ub, dict) else None
    s, b, _ = call('POST', '/api/movimientos', {'idArticulo': ca, 'idAlmacen': alm_id, 'idUbicacion': ub_id, 'tipo': 'ENTRADA',
                                               'cantidad': 30, 'motivo': 'Inventario inicial E2E'}, token=T)
    check('HU-11 Movimientos', 'ENTRADA', s in (200, 201), f'{s} {b}')
    s, b, _ = call('POST', '/api/movimientos', {'idArticulo': ca, 'idAlmacen': alm_id, 'idUbicacion': ub_id, 'tipo': 'SALIDA',
                                               'cantidad': 999, 'motivo': 'Salida mayor al stock'}, token=T)
    check('HU-11 Movimientos', 'SALIDA sin stock rechazada', s in (400, 409, 422), f'{s}')
    s, b, _ = call('POST', '/api/movimientos', {'idArticulo': ca, 'idAlmacen': alm_id, 'idUbicacion': ub_id, 'tipo': 'SALIDA',
                                               'cantidad': 6, 'motivo': 'Consumo E2E'}, token=T)
    check('HU-11 Movimientos', 'SALIDA valida', s in (200, 201), f'{s} {b}')
    s, b, _ = call('GET', f'/api/saldos?articuloId={ca}', token=T)
    check('HU-12 Saldos', 'GET saldos', s == 200 and '24' in json.dumps(b), f'{s} {str(b)[:200]}')
    s, b, _ = call('GET', f'/api/movimientos?articuloId={ca}', token=T)
    check('HU-12 Kardex', 'GET movimientos (kardex)', s == 200 and len(items(b)) >= 2, f'{s}')

    # ---------- HU-25 Proveedores ----------
    s, prov, _ = call('POST', '/api/proveedores', {'razonSocial': 'Metales E2E ' + SUF, 'contacto': 'Juan', 'telefono': '3330000',
                                                  'email': 'ventas@metales-e2e.local'}, token=T)
    check('HU-25 Proveedores', 'crear proveedor', s in (200, 201), f'{s} {prov}')
    pid = prov.get('id') if isinstance(prov, dict) else None
    s, b, _ = call('POST', '/api/proveedores', {'razonSocial': 'Metales E2E ' + SUF}, token=T)
    check('HU-25 Proveedores', 'razon social duplicada -> 409', s == 409, s)
    s, ap, _ = call('POST', f'/api/proveedores/{pid}/articulos', {'idArticulo': ca, 'precioUnitario': 12.5, 'tiempoEntregaDias': 7,
                                                                 'esPredeterminado': True}, token=T)
    check('HU-25 Proveedores', 'asociar articulo', s in (200, 201), f'{s} {ap}')
    ap_id = ap.get('id') if isinstance(ap, dict) else None
    s, b, _ = call('PUT', f'/api/proveedores/{pid}/articulos/{ap_id}', {'precioUnitario': 11, 'tiempoEntregaDias': 5, 'esPredeterminado': True}, token=T)
    check('HU-25 Proveedores', 'editar asociacion', s == 200, f'{s} {b}')
    s, b, _ = call('GET', f'/api/proveedores/{pid}/articulos', token=T)
    check('HU-25 Proveedores', 'listar articulos del proveedor', s == 200 and items(b), s)
    s, b, _ = call('DELETE', f'/api/proveedores/{pid}', token=T)
    check('HU-25 Proveedores', 'baja logica', s in (200, 204), s)
    s, b, _ = call('PUT', f'/api/proveedores/{pid}/activar', token=T)
    check('HU-25 Proveedores', 'reactivar', s in (200, 204), f'{s} {b}')
    s, b, _ = call('GET', '/api/proveedores', token=T)
    check('HU-25 Proveedores', 'listar', s == 200 and items(b), s)

    # ---------- HU-16 Pedidos ----------
    fc = hoy + dt.timedelta(days=14)
    s, ped, _ = call('POST', '/api/pedidos-clientes', {'cliente': 'Cliente E2E', 'fechaComprometida': str(fc),
                                                       'lineas': [{'idArticulo': pt, 'cantidad': 40}]}, token=T)
    check('HU-16 Pedidos', 'crear pedido (CONFIRMADO)', s in (200, 201) and ped.get('estado') == 'CONFIRMADO', f'{s} {ped}')
    ped_id = ped.get('id') if isinstance(ped, dict) else None
    s, b, _ = call('POST', '/api/pedidos-clientes', {'cliente': 'X', 'fechaComprometida': str(hoy - dt.timedelta(days=3)),
                                                    'lineas': [{'idArticulo': pt, 'cantidad': 1}]}, token=T)
    check('HU-16 Pedidos', 'fecha pasada rechazada', s in (400, 409, 422), s)
    s, b, _ = call('PUT', f'/api/pedidos-clientes/{ped_id}', {'cliente': 'Cliente E2E SRL', 'fechaComprometida': str(fc),
                                                             'lineas': [{'idArticulo': pt, 'cantidad': 50}]}, token=T)
    check('HU-16 Pedidos', 'editar pedido', s == 200, f'{s} {b}')
    s, b, _ = call('GET', '/api/pedidos-clientes', token=T)
    check('HU-16 Pedidos', 'listar pedidos', s == 200 and items(b), s)
    s, p2, _ = call('POST', '/api/pedidos-clientes', {'cliente': 'Cliente a cancelar', 'fechaComprometida': str(fc),
                                                      'lineas': [{'idArticulo': pt, 'cantidad': 5}]}, token=T)
    s, b, _ = call('DELETE', f"/api/pedidos-clientes/{p2.get('id')}", token=T)
    s2, b2, _ = call('GET', f"/api/pedidos-clientes/{p2.get('id')}", token=T)
    check('HU-16 Pedidos', 'cancelacion logica', s in (200, 204) and b2.get('estado') == 'CANCELADO', f'{s} {s2} {b2}')
    # Producto con lead time de 30 dias y pedido a 9 dias: su liberacion queda vencida (HU-22)
    px = art('PX-', 'Producto urgente E2E', 'PRODUCTO_TERMINADO', 'FABRICADO', 30, 100)
    s, b, _ = call('POST', '/api/pedidos-clientes', {'cliente': 'Cliente urgente', 'fechaComprometida': str(hoy + dt.timedelta(days=9)),
                                                    'lineas': [{'idArticulo': px, 'cantidad': 10}]}, token=T)
    check('HU-16 Pedidos', 'pedido urgente', s in (200, 201), f'{s} {b}')

    # ---------- HU-17/18 MPS y ATP ----------
    iso = (hoy + dt.timedelta(days=21)).isocalendar()
    s, mps, _ = call('POST', '/api/mps', {'idArticulo': pt, 'anio': iso[0], 'semanaPeriodo': iso[1], 'cantidadPronosticada': 30,
                                          'cantidadPedidosFirmes': 0}, token=T)
    check('HU-17 MPS', 'crear fila MPS (pronostico)', s in (200, 201), f'{s} {mps}')
    s, cons, _ = call('POST', '/api/mps/consolidar', {'desde': str(hoy), 'hasta': str(hoy + dt.timedelta(days=60))}, token=T)
    check('HU-17 MPS', 'consolidar pedidos firmes', s == 200 and cons.get('filas', 0) >= 1, f'{s} {cons}')
    s, b, _ = call('GET', f'/api/mps?idArticulo={pt}', token=T)
    firmes = sum(float(x.get('cantidadPedidosFirmes') or 0) for x in items(b))
    check('HU-17 MPS', 'MPS refleja pedido firme (50)', s == 200 and abs(firmes - 50) < 1e-6, f'{s} firmes={firmes}')
    s, atp, _ = call('GET', f'/api/mps/atp?idArticulo={pt}', token=T)
    check('HU-18 ATP', 'GET ATP', s == 200 and atp, f'{s} {str(atp)[:200]}')

    # ---------- HU-19..23/37 MRP ----------
    s, corr, _ = call('POST', '/api/mrp/ejecutar', {'codigo': 'E2E-' + SUF, 'tipo': 'REGENERATIVO', 'observaciones': 'Prueba E2E'}, token=T)
    check('HU-19 MRP', 'ejecutar corrida', s in (200, 201) and corr.get('id'), f'{s} {corr}')
    cid = corr.get('id') if isinstance(corr, dict) else None
    s, b, _ = call('GET', '/api/mrp/corridas', token=T)
    check('HU-19 MRP', 'listar corridas', s == 200 and items(b), s)
    s, b, _ = call('GET', f'/api/mrp/corridas/{cid}', token=T)
    check('HU-19 MRP', 'detalle corrida', s == 200, s)
    check('HU-19 MRP', 'detalle informa articulos procesados', isinstance(b, dict) and b.get('totalArticulosProcesados', 0) > 0, str(b)[:200])
    s, mat, _ = call('GET', f'/api/mrp/corridas/{cid}/matriz?articuloId={ca}', token=T)
    check('HU-37 Matriz', 'matriz MRP del componente', s == 200 and mat, f'{s} {str(mat)[:200]}')
    claves = [(m.get('anio'), m.get('periodoSemana')) for m in items(mat)]
    check('HU-37 Matriz', 'periodos en orden cronologico (anio, semana)', claves == sorted(claves), str(claves))
    s, ords, _ = call('GET', f'/api/mrp/corridas/{cid}/ordenes', token=T)
    lst_o = items(ords)
    check('HU-21 Ordenes', 'ordenes planificadas generadas', s == 200 and len(lst_o) >= 2, f'{s} n={len(lst_o)}')
    check('HU-21 Ordenes', 'desfase lead time (liberacion <= necesidad)',
          all(str(o.get('fechaLiberacion') or o.get('fechaInicio') or '') <= str(o.get('fechaNecesidad') or o.get('fechaRecepcion') or o.get('fechaEntrega') or '9')
              for o in lst_o) and lst_o, str(lst_o[:1])[:300])
    s, exc, _ = call('GET', f'/api/mrp/corridas/{cid}/excepciones', token=T)
    check('HU-22 Excepciones', 'excepcion LEAD_TIME_VENCIDO del producto urgente', s == 200 and 'PX-' in json.dumps(exc), f'{s} {str(exc)[:200]}')
    s, nts, _ = call('GET', '/api/notificaciones?tipo=EXCEPCION_MRP', token=T)
    check('HU-42 Notificaciones', 'excepcion MRP notificada al administrador', s == 200 and len(items(nts)) >= len(items(exc)) > 0,
          f'{s} notif={len(items(nts))} exc={len(items(exc))}')
    s, peg, _ = call('GET', f'/api/mrp/corridas/{cid}/pegging', token=T)
    check('HU-23 Pegging', 'pegging hacia pedido', s == 200 and any(p.get('pedidoOrigenId') == ped_id for p in items(peg)), f'{s} {str(peg)[:250]}')

    # ---------- HU-38/40 Reportes ----------
    s, b, _ = call('GET', f'/api/reportes/inventario-proyectado?corridaId={cid}', token=T)
    check('HU-38 Reportes', 'inventario proyectado', s == 200, s)
    s, b, _ = call('GET', f'/api/reportes/faltantes-criticos?corridaId={cid}', token=T)
    check('HU-38 Reportes', 'faltantes criticos', s == 200, s)
    malas = [f.get('codigo') for f in items(b) if f.get('codigo', '').startswith(('PT-', 'PX-')) and f.get('tipoAccionRecomendada') != 'PRODUCCION']
    check('HU-38 Reportes', 'fabricados recomiendan PRODUCCION', s == 200 and not malas, str(malas))
    s, x, ct = call('GET', f'/api/reportes/inventario-proyectado/export?corridaId={cid}&formato=xlsx', token=T, raw=True)
    check('HU-40 Export', 'Excel valido (PK zip)', s == 200 and x[:2] == b'PK', f'{s} {ct}')
    s, x, ct = call('GET', f'/api/reportes/faltantes-criticos/export?corridaId={cid}&formato=pdf', token=T, raw=True)
    check('HU-40 Export', 'PDF valido (%PDF)', s == 200 and x[:4] == b'%PDF', f'{s} {ct}')
    s, x, ct = call('GET', f'/api/reportes/inventario-proyectado/export?corridaId={cid}&formato=pdf', token=T, raw=True)
    check('HU-40 Export', 'PDF inventario proyectado', s == 200 and x[:4] == b'%PDF', f'{s} {ct}')

    # ---------- HU-42 Notificaciones ----------
    s, b, _ = call('GET', '/api/notificaciones', token=T)
    check('HU-42 Notificaciones', 'listar', s == 200, f'{s} {str(b)[:200]}')
    s, b, _ = call('GET', '/api/notificaciones/resumen', token=T)
    check('HU-42 Notificaciones', 'resumen', s == 200, s)
    s, pref, _ = call('GET', '/api/notificaciones/preferencias', token=T)
    check('HU-42 Notificaciones', 'GET preferencias', s == 200, s)
    s, b, _ = call('PATCH', '/api/notificaciones/leer-todas', token=T)
    check('HU-42 Notificaciones', 'marcar todas leidas', s in (200, 204), s)

    # ---------- Permisos y tenant ----------
    if TU:
        s, b, _ = call('GET', '/api/users', token=TU)
        check('HU-03 Permisos', 'ALMACENERO no accede a /api/users', s == 403, s)
        s, b, _ = call('POST', '/api/proveedores', {'razonSocial': 'No permitido ' + SUF}, token=TU)
        check('HU-03 Permisos', 'ALMACENERO no crea proveedores', s == 403, s)
        s, b, _ = call('POST', '/api/mrp/ejecutar', {'codigo': 'X' + SUF}, token=TU)
        check('HU-03 Permisos', 'ALMACENERO no ejecuta MRP', s == 403, s)
        s, b, _ = call('GET', '/api/saldos', token=TU)
        check('HU-03 Permisos', 'ALMACENERO consulta saldos', s == 200, s)
    s, b, _ = call('GET', '/api/articulos', token=T, headers={'X-Tenant-Id': '999'})
    check('Multi-tenant', 'X-Tenant-Id ignorado para usuarios de empresa (sigue viendo la suya)',
          s == 200 and 'PT-' + SUF in json.dumps(b), f'{s}')

    # ---------- HU-48/49: segunda empresa registrada por el flujo SaaS ----------
    s, planes, _ = call('GET', '/api/saas/planes')
    gratis = next((p['id'] for p in items(planes) if p.get('nombre', '').upper() == 'GRATIS'), None)
    clave2 = 'Rg' + ''.join(secrets.choice(string.ascii_letters + string.digits) for _ in range(12)) + '5!'
    nit = str(secrets.randbelow(10**9) + 10**9)
    s, reg, _ = call('POST', '/api/saas/registro', {
        'nit': nit, 'razonSocial': 'Industrias E2E ' + SUF, 'tipoRubro': 'MANUFACTURA', 'planId': gratis,
        'adminNombre': 'Admin', 'adminApellido': 'Dos', 'adminEmail': f'admin.{SUF.lower()}@empresa2.local',
        'adminPassword': clave2, 'adminTelefono': '70000001', 'ciudad': 'Tarija',
        'correoEmpresa': f'contacto.{SUF.lower()}@empresa2.local', 'telefonoEmpresa': '4 6612345'})
    T2 = reg.get('accessToken') if s in (200, 201) and isinstance(reg, dict) else None
    check('HU-48 SaaS', 'registro de empresa nueva (plan GRATIS)', T2, f'{s} {str(reg)[:200]}')
    if T2:
        s, b, _ = call('GET', '/api/articulos', token=T2)
        check('Multi-tenant', 'empresa 2 no ve articulos de la empresa 1', s == 200 and 'PT-' + SUF not in json.dumps(b), f'{s}')
        s, b, _ = call('GET', f'/api/articulos/{pt}', token=T2)
        check('Multi-tenant', 'empresa 2 no obtiene un articulo ajeno por id', s in (403, 404), f'{s} {str(b)[:120]}')
        s, b, _ = call('GET', '/api/articulos', token=T2, headers={'X-Tenant-Id': '1'})
        check('Multi-tenant', 'empresa 2 no cambia de empresa con X-Tenant-Id', 'PT-' + SUF not in json.dumps(b), f'{s}')
        s, b, _ = call('GET', '/api/users', token=T2)
        correos = json.dumps(b)
        check('HU-49 Niveles', 'admin de empresa 2 solo ve sus usuarios', s == 200 and email_u not in correos, f'{s}')
        s, b, _ = call('GET', '/api/mrp/corridas', token=T2)
        check('Multi-tenant', 'empresa 2 no ve corridas MRP ajenas', s in (200, 403) and 'E2E-' + SUF not in json.dumps(b), f'{s}')

    # ---------- HU-48/51: consola y reportes de la plataforma (Super Admin) ----------
    if 'SUPER_ADMIN_EMAIL' in ENV:
        s, b, _ = call('POST', '/api/auth/login',
                       {'email': ENV['SUPER_ADMIN_EMAIL'], 'password': ENV['SUPER_ADMIN_PASSWORD']})
        TS = b.get('accessToken') if s == 200 and isinstance(b, dict) else None
        if check('HU-49 Niveles', 'login Super Admin', TS, f'{s}'):
            razon2 = 'Industrias E2E ' + SUF
            s, b, _ = call('GET', '/api/saas/superadmin/tenants', token=TS)
            emp = next((t for t in items(b) if t.get('razonSocial') == razon2), {})
            check('HU-48 SaaS', 'el registro guarda ciudad y contacto de la empresa',
                  emp.get('ciudad') == 'Tarija' and emp.get('correoContacto') == f'contacto.{SUF.lower()}@empresa2.local',
                  f'{s} {emp}')
            q = urllib.parse.urlencode({'texto': razon2})
            s, b, _ = call('GET', '/api/saas/superadmin/reporte?' + q, token=TS)
            check('HU-51 Reportes', 'reporte de la plataforma con filtro',
                  s == 200 and b.get('empresas') == 1 and b.get('porPlan', [{}])[0].get('clave') == 'GRATIS',
                  f'{s} {str(b)[:200]}')
            s, b, ct = call('GET', '/api/saas/superadmin/reporte/export?formato=xlsx&' + q, token=TS, raw=True)
            check('HU-51 Reportes', 'reporte de la plataforma en Excel', s == 200 and isinstance(b, bytes) and b[:2] == b'PK', f'{s} {ct}')
            s, b, ct = call('GET', '/api/saas/superadmin/reporte/export?formato=pdf&' + q, token=TS, raw=True)
            check('HU-51 Reportes', 'reporte de la plataforma en PDF', s == 200 and isinstance(b, bytes) and b[:5] == b'%PDF-', f'{s} {ct}')
            s, b, _ = call('GET', '/api/articulos', token=TS)
            check('HU-49 Niveles', 'el Super Admin no ve datos operativos de las empresas', s == 403, s)
    s, b, _ = call('GET', '/api/saas/superadmin/reporte', token=T)
    check('HU-51 Reportes', 'el Admin de empresa no accede al reporte de la plataforma', s == 403, s)

    ok = sum(1 for r in RES if r[2])
    print(f'\nRESUMEN: {ok}/{len(RES)} verificaciones OK')


if __name__ == '__main__':
    main()

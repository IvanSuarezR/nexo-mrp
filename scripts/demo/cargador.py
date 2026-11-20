"""Carga una empresa por la API, cada tarea con la cuenta de quien la haría en la fábrica.

Se puede repetir: antes de crear algo pregunta si ya existe. Lo que la API no permite (fechas pasadas y
estados de pedidos) se ajusta después con demo/sql.py.
"""
import datetime as dt
import json

from .cliente import ErrorApi
from .emblema import emblema_png
from .historial import CORTE, FERIADOS
from .modelo import CLAVE_EJEMPLO

NOMBRES_FERIADOS = {(1, 1): 'Año Nuevo', (1, 22): 'Día del Estado Plurinacional', (2, 16): 'Carnaval', (2, 17): 'Carnaval',
                    (4, 3): 'Viernes Santo', (5, 1): 'Día del Trabajo', (6, 4): 'Corpus Christi', (6, 22): 'Año Nuevo Andino',
                    (8, 6): 'Día de la Independencia', (9, 24): 'Aniversario de Santa Cruz', (11, 2): 'Día de los Difuntos',
                    (12, 25): 'Navidad'}
TIPOS_ALERTA = ('STOCK_BAJO', 'EXCEPCION_MRP')
DIAS_CON_ALERTAS = 21
MAX_ORDENES_LIBERADAS = 40


def credenciales(persona):
    return persona['email'], CLAVE_EJEMPLO


class Carga:
    def __init__(self, servidor, empresa, historia, avisar=print):
        self.s = servidor
        self.e = empresa
        self.h = historia
        self.avisar = avisar
        self.equipo = {p['clave']: p for p in empresa['equipo']}
        self.unidades = {}
        self.almacenes = {}
        self.ubicaciones = {}
        self.articulos = {}
        self.negados = 0
        self.avisos = []

    # --- Sesiones -----------------------------------------------------------------------------------
    def sesion(self, clave):
        return self.s.sesion(*credenciales(self.equipo[clave]))

    @property
    def admin(self):
        return self.sesion('admin')

    def _actor(self, tarea):
        return self.sesion(self.e.get('actores', {}).get(tarea, 'admin'))

    def llamar(self, tarea, metodo, ruta, cuerpo=None, permitir=()):
        """Lo hace quien corresponde a la tarea; si su rol no alcanza, el Admin (y se anota para revisarlo)."""
        actor = self._actor(tarea)
        try:
            return actor.llamar(metodo, ruta, cuerpo, permitir)
        except ErrorApi as error:
            if error.estado != 403 or actor is self.admin:
                raise
            self.negados += 1
            self.avisos.append(f'{tarea}: {metodo} {ruta} requirió al Admin')
            return self.admin.llamar(metodo, ruta, cuerpo, permitir)

    # --- Equipo -------------------------------------------------------------------------------------
    def cargar_equipo(self):
        admin = self.admin
        permisos = {p['authority'].removeprefix('PERMISO_'): p['id'] for p in admin.listar('/api/roles/permisos')}
        roles = {r['nombre']: r['id'] for r in admin.listar('/api/roles')}
        for nombre, lista_permisos in self.e.get('roles_propios', {}).items():
            if nombre not in roles:
                roles[nombre] = admin.llamar('POST', '/api/roles', {'nombre': nombre, 'permisoIds': [permisos[p] for p in lista_permisos]})['id']
        usuarios = {u['email'].lower(): u for u in admin.listar('/api/users')}
        for persona in self.e['equipo']:
            email, clave = credenciales(persona)
            existente = usuarios.get(email.lower())
            if existente is None:
                cuerpo = {'nombre': persona['nombre'], 'apellido': persona['apellido'], 'email': email,
                          'telefono': persona['telefono'], 'password': clave, 'passwordConfirmation': clave,
                          'rolIds': [roles[persona['rol']]]}
                existente = admin.llamar('POST', '/api/users', cuerpo)
            if existente.get('telefono') != persona['telefono'] or existente.get('activo') != persona['activo']:
                admin.llamar('PUT', f"/api/users/{existente['id']}", {
                    'nombre': persona['nombre'], 'apellido': persona['apellido'], 'email': email, 'telefono': persona['telefono'],
                    'activo': persona['activo']})

    # --- Catálogo -----------------------------------------------------------------------------------
    def cargar_unidades(self):
        registradas = self.admin.listar('/api/unidades-medida')
        por_simbolo = {u['simbolo'].lower(): u['id'] for u in registradas}
        por_nombre = {u['nombre'].lower(): u['id'] for u in registradas}
        for nombre, simbolo in self.e['unidades']:
            self.unidades[simbolo] = (por_simbolo.get(simbolo.lower()) or por_nombre.get(nombre.lower())
                                      or self.admin.llamar('POST', '/api/unidades-medida', {'nombre': nombre, 'simbolo': simbolo})['id'])

    def cargar_almacenes(self):
        activos = {a['nombre']: a for a in self.admin.listar('/api/almacenes')}
        for nombre, ubicaciones in self.e['almacenes'].items():
            if nombre not in activos:
                activos[nombre] = self.llamar('almacenes', 'POST', '/api/almacenes', {'nombre': nombre})
            identificador = activos[nombre]['id']
            self.almacenes[nombre] = identificador
            actuales = {u['nombre']: u['id'] for u in self.admin.listar(f'/api/almacenes/{identificador}/ubicaciones')}
            for ubicacion in ubicaciones:
                if ubicacion not in actuales and activos[nombre].get('activo', True):
                    actuales[ubicacion] = self.llamar('almacenes', 'POST', f'/api/almacenes/{identificador}/ubicaciones',
                                                      {'nombre': ubicacion})['id']
                if ubicacion in actuales:
                    self.ubicaciones[(nombre, ubicacion)] = actuales[ubicacion]
        for nombre in self.e.get('almacenes_cerrados', []):
            if activos[nombre].get('activo', True):
                self.llamar('almacenes', 'PUT', f'/api/almacenes/{self.almacenes[nombre]}', {'nombre': nombre, 'activo': False})

    def cargar_articulos(self):
        actuales = {a['codigo']: a for a in self.admin.listar('/api/articulos')}
        for codigo, articulo in self.e['articulos'].items():
            consumo = self.h['consumo'].get(codigo, 0)
            cuerpo = {'codigo': codigo, 'descripcion': articulo['descripcion'], 'tipo': articulo['tipo'],
                      'origen': articulo['origen'], 'idUnidad': self.unidades[articulo['unidad']],
                      'leadTime': articulo['plazo'], 'consumoAnual': consumo}
            if codigo not in actuales:
                actuales[codigo] = self.llamar('catalogo', 'POST', '/api/articulos', cuerpo)
            elif float(actuales[codigo].get('consumoAnual') or 0) != float(consumo) and actuales[codigo].get('activo'):
                self.llamar('catalogo', 'PUT', f"/api/articulos/{actuales[codigo]['id']}", {**cuerpo, 'activo': True})
            self.articulos[codigo] = actuales[codigo]['id']
        self.activos_al_iniciar = {c: a.get('activo', True) for c, a in actuales.items()}

    def cargar_boms(self):
        con_bom = {b['idArticulo'] for b in self.admin.listar('/api/boms')}
        for padre, bom in self.e['boms'].items():
            if self.articulos[padre] in con_bom:
                continue
            self.llamar('bom', 'POST', '/api/boms', {
                'idArticulo': self.articulos[padre], 'fecha': bom['fecha'], 'estado': bom['estado'],
                'componentes': [{'idComponente': self.articulos[c], 'cantidad': q, 'merma': m} for c, q, m in bom['lineas']]})

    def dar_de_baja_articulos(self):
        for codigo, articulo in self.e['articulos'].items():
            if not articulo['activo'] and self.activos_al_iniciar.get(codigo, True):
                self.llamar('catalogo', 'DELETE', f'/api/articulos/{self.articulos[codigo]}')

    def cargar_parametros(self):
        for codigo, parametro in self.h['parametros'].items():
            ruta = f'/api/articulos/{self.articulos[codigo]}/parametros-planificacion'
            actual = self.admin.llamar('GET', ruta, permitir=(404,)) or {}
            if any(float(actual.get(k) or 0) != float(parametro[k]) for k in ('stockSeguridad', 'puntoReorden', 'loteMinimo', 'loteMultiplo')) \
                    or actual.get('politicaLote') != parametro['politicaLote']:
                self.llamar('parametros', 'PUT', ruta, parametro)

    # --- Compras y ventas ---------------------------------------------------------------------------
    def cargar_proveedores(self):
        if 'proveedores' not in self.e['modulos']:
            return
        actuales = {p['razonSocial']: p for p in self.admin.listar('/api/proveedores')}
        for razon, contacto, telefono, correo, plazo, activo, suministros in self.e['proveedores']:
            cuerpo = {'razonSocial': razon, 'contacto': contacto, 'telefono': telefono, 'email': correo, 'leadTimeDias': plazo}
            if razon not in actuales:
                actuales[razon] = self.llamar('proveedores', 'POST', '/api/proveedores', cuerpo)
            identificador = actuales[razon]['id']
            if not actuales[razon].get('activo', True):
                continue
            asociados = {a['idArticulo']: a for a in self.admin.listar(f'/api/proveedores/{identificador}/articulos')}
            for codigo, precio, dias, predeterminado in suministros:
                articulo = self.articulos[codigo]
                if articulo not in asociados:
                    self.llamar('proveedores', 'POST', f'/api/proveedores/{identificador}/articulos', {
                        'idArticulo': articulo, 'precioUnitario': precio, 'tiempoEntregaDias': dias, 'esPredeterminado': predeterminado})
                elif float(asociados[articulo].get('precioUnitario') or 0) != float(precio):
                    self.llamar('proveedores', 'PUT', f"/api/proveedores/{identificador}/articulos/{asociados[articulo]['id']}", {
                        'precioUnitario': precio, 'tiempoEntregaDias': dias, 'esPredeterminado': predeterminado})
            if not activo:
                self.llamar('proveedores', 'DELETE', f'/api/proveedores/{identificador}')

    def cargar_pedidos(self):
        if 'pedidos' not in self.e['modulos']:
            return
        existentes = {p.get('codigoPedido') for p in self.admin.listar('/api/pedidos-clientes')}
        minimo = dt.date.today() + dt.timedelta(days=1)  # la API exige fecha futura; sql.py pone la real
        for pedido in self.h['pedidos']:
            if pedido['codigo'] in existentes:
                continue
            self.llamar('pedidos', 'POST', '/api/pedidos-clientes', {
                'codigoPedido': pedido['codigo'], 'cliente': pedido['cliente'],
                'fechaComprometida': max(pedido['comprometida'], minimo).isoformat(),
                'lineas': [{'idArticulo': self.articulos[c], 'cantidad': q} for c, q in pedido['lineas']]})

    # --- Inventario ---------------------------------------------------------------------------------
    def _alertas(self, activas, tipos=TIPOS_ALERTA):
        """Las alertas solo avisan a Administradores y Planificadores: se apagan mientras se carga la historia."""
        for persona in self.e['equipo']:
            if persona['rol'] in ('ADMINISTRADOR', 'PLANIFICADOR'):
                self.sesion(persona['clave']).llamar('PUT', '/api/notificaciones/preferencias', {
                    'preferencias': [{'tipo': t, 'habilitada': activas} for t in tipos]})

    def _registrados(self):
        """Claves de lo que ya está en el Kardex: artículo, almacén y motivo."""
        registrados = set()
        renombrados = dict(self.e.get('renombres', {}).get('motivos', []))
        for identificador in self.almacenes.values():
            for fila in self.admin.listar(f'/api/movimientos?almacenId={identificador}'):
                registrados.add((fila['idArticulo'], fila['idAlmacen'], renombrados.get(fila['motivo'], fila['motivo'])))
        return registrados

    def _clave(self, movimiento):
        return self.articulos[movimiento['articulo']], self.almacenes[movimiento['almacen']], movimiento['motivo']

    def _enviar_movimiento(self, movimiento):
        almacen = self.almacenes[movimiento['almacen']]
        cuerpo = {'idArticulo': self.articulos[movimiento['articulo']], 'idAlmacen': almacen, 'tipo': movimiento['tipo'],
                  'cantidad': movimiento['cantidad'], 'motivo': movimiento['motivo']}
        ubicacion = self.ubicaciones.get((movimiento['almacen'], movimiento.get('ubicacion')))
        if ubicacion:
            cuerpo['idUbicacion'] = ubicacion
        self.sesion(movimiento['actor']).llamar('POST', '/api/movimientos', cuerpo)

    def cargar_movimientos(self):
        registrados = self._registrados()
        faltan = [m for m in self.h['movimientos'] if self._clave(m) not in registrados]
        if not faltan:
            return 0
        desde_alertas = dt.datetime.combine(CORTE - dt.timedelta(days=DIAS_CON_ALERTAS), dt.time())
        self._alertas(False, ('STOCK_BAJO',))
        alertas_activas = False
        rechazados = 0
        try:
            for movimiento in faltan:
                if not alertas_activas and movimiento['fecha'] >= desde_alertas:
                    self._alertas(True, ('STOCK_BAJO',))
                    alertas_activas = True
                try:
                    self._enviar_movimiento(movimiento)
                except ErrorApi as error:
                    if error.estado != 409:
                        raise
                    rechazados += 1
                    self.avisos.append(f"Movimiento rechazado ({movimiento['articulo']}): {str(error.detalle)[:120]}")
        finally:
            if not alertas_activas:
                self._alertas(True, ('STOCK_BAJO',))
        if rechazados:
            self.avisar(f'  {rechazados} movimientos rechazados por stock (hay datos ajenos a la historia).')
        return len(faltan)

    def cargar_movimientos_de_hoy(self):
        """Los últimos movimientos conservan la fecha real de la carga: el Kardex termina en hoy."""
        if not self.e.get('movimientos_hoy'):
            return
        registrados = self._registrados()
        for movimiento in self.e['movimientos_hoy']:
            if self._clave(movimiento) in registrados:
                continue
            try:
                self._enviar_movimiento(movimiento)
            except ErrorApi as error:
                if error.estado != 409:
                    raise

    # --- Planificación (después de ajustar fechas y estados de los pedidos) ----------------------------
    def cargar_plan(self):
        if 'mps' not in self.e['modulos']:
            return
        existentes = set()
        for anio in sorted({f['anio'] for f in self.h['plan']}):
            for fila in self.admin.listar(f'/api/mps?anio={anio}'):
                existentes.add((fila['idArticulo'], fila['anio'], fila['semanaPeriodo']))
        for fila in self.h['plan']:
            articulo = self.articulos[fila['articulo']]
            if (articulo, fila['anio'], fila['semana']) in existentes:
                continue
            self.llamar('plan', 'POST', '/api/mps', {
                'idArticulo': articulo, 'anio': fila['anio'], 'semanaPeriodo': fila['semana'],
                'cantidadPronosticada': fila['pronostico'], 'cantidadPedidosFirmes': fila['firmes'],
                'cantidadMpsFinal': fila['final'], 'disponibleParaPrometer': fila['atp']}, permitir=(409,))

    def correr_mrp(self):
        if 'mrp' not in self.e['modulos']:
            return []
        corridas = {c['codigo']: c for c in self.admin.listar('/api/mrp/corridas')}
        pendientes = [c for c in self.e.get('corridas', []) if c[1] not in corridas]
        if not pendientes:
            return []
        hoy = dt.date.today()
        self.llamar('plan', 'POST', '/api/mps/consolidar', {'desde': hoy.isoformat(), 'hasta': (hoy + dt.timedelta(weeks=12)).isoformat()})
        resultado = []
        for tipo, codigo, observaciones in pendientes:
            # Las excepciones de una simulación no deben llegar como alertas: solo las de la corrida oficial.
            if tipo == 'SIMULACION':
                self._alertas(False, ('EXCEPCION_MRP',))
            try:
                corrida = self.llamar('mrp', 'POST', '/api/mrp/ejecutar', {'codigo': codigo, 'tipo': tipo, 'observaciones': observaciones})
            finally:
                if tipo == 'SIMULACION':
                    self._alertas(True, ('EXCEPCION_MRP',))
            resultado.append(f"{codigo}: {corrida.get('totalOrdenesGeneradas')} órdenes")
        return resultado

    def liberar_ordenes(self):
        """Lo que ya debía empezar queda liberado: el plan se ejecutó, no solo se calculó."""
        if 'mrp' not in self.e['modulos']:
            return 0
        oficiales = [c for c in self.admin.listar('/api/mrp/corridas') if c['tipo'] == 'OFICIAL']
        if not oficiales:
            return 0
        ultima = max(oficiales, key=lambda c: c['id'])
        limite = (dt.date.today() + dt.timedelta(days=7)).isoformat()
        ordenes = self.admin.listar(f"/api/mrp/corridas/{ultima['id']}/ordenes")
        por_liberar = [o for o in ordenes if o['estado'] == 'PLANIFICADA' and o['fechaLiberacion'] <= limite]
        for orden in por_liberar[:MAX_ORDENES_LIBERADAS]:
            self.llamar('mrp', 'PATCH', f"/api/mrp/ordenes/{orden['id']}/estado", {'estado': 'LIBERADA'})
        return min(len(por_liberar), MAX_ORDENES_LIBERADAS)

    # --- Sprint 3: compras, producción, lotes, inventario físico, versiones de BOM e IA ------------------
    def _intentar(self, tarea, metodo, ruta, cuerpo=None):
        """Un paso del Sprint 3 que el plan o el stock pueden impedir: se anota y la carga sigue."""
        try:
            return self.llamar(tarea, metodo, ruta, cuerpo)
        except ErrorApi as error:
            if error.estado not in (400, 402, 403, 404, 409):
                raise
            self.avisos.append(f'{tarea}: {metodo} {ruta} → {error.estado}')
            return None

    def _almacen(self, *pistas):
        for pista in pistas:
            for nombre, ident in self.almacenes.items():
                if pista.lower() in nombre.lower():
                    return ident
        return next(iter(self.almacenes.values()), None)

    def cargar_sprint3(self):
        """Una compra en cada estado, órdenes de producción, un lote por vencer, una toma abierta y una versión en borrador.

        Idempotente: si la empresa ya tiene órdenes de compra, no vuelve a cargar nada de esto.
        """
        resumen = []
        modulos = self.e['modulos']
        if 'proveedores' in modulos and 'mrp' in modulos and not self._intentar('compras', 'GET', '/api/compras/ordenes'):
            resumen.append(self._compras_demo())
        if 'mrp' in modulos:
            resumen.append(self._produccion_demo())
        resumen.append(self._lote_demo())
        resumen.append(self._toma_demo())
        resumen.append(self._version_demo())
        if 'reportes' in modulos:
            self._intentar('parametros', 'POST', '/api/ia/parametros/calcular')
            self._intentar('mrp', 'POST', '/api/ia/anomalias/detectar')
        return [r for r in resumen if r]

    def _compras_demo(self):
        candidatas = self._intentar('compras', 'GET', '/api/compras/candidatas-mrp') or []
        por_proveedor = {}
        for c in candidatas:
            if c.get('proveedorId'):
                por_proveedor.setdefault(c['proveedorId'], []).append(c['ordenPlanificadaId'])
        elegidas = [ids[:3] for ids in list(por_proveedor.values())[:4]]
        if not elegidas:
            return None
        conversion = self._intentar('compras', 'POST', '/api/compras/ordenes/desde-mrp',
                                    {'ordenesPlanificadas': [i for ids in elegidas for i in ids]}) or {}
        ordenes = conversion.get('creadas', [])
        # La primera llega en parte, la segunda espera la mercadería, la tercera espera la aprobación; la cuarta, borrador.
        for posicion, orden in enumerate(ordenes[:3]):
            self._intentar('compras', 'POST', f"/api/compras/ordenes/{orden['id']}/enviar")
            if posicion < 2:
                self._intentar('admin', 'POST', f"/api/compras/ordenes/{orden['id']}/aprobar")
        if ordenes:
            detalle = self._intentar('almacenes', 'GET', f"/api/compras/ordenes/{ordenes[0]['id']}") or {}
            lineas = [l for l in detalle.get('orden', {}).get('lineas', []) if l['cantidadPendiente'] > 0]
            vence = (dt.date.today() + dt.timedelta(days=180)).isoformat()
            if lineas:
                self._intentar('almacenes', 'POST', f"/api/compras/ordenes/{ordenes[0]['id']}/recepciones", {
                    'almacenId': self._almacen('materia', 'herraje'),
                    'observaciones': 'Llegó la primera parte; el resto, la próxima semana',
                    'lineas': [{'lineaId': l['id'], 'cantidad': round(l['cantidadPendiente'] / 2, 4) or l['cantidadPendiente'],
                                'lote': f"L-{dt.date.today():%y%m}-{i + 1}" if l.get('controlaLote') else None,
                                'fechaVencimiento': vence if l.get('controlaLote') else None}
                               for i, l in enumerate(lineas)]})
        return f'{len(ordenes)} órdenes de compra'

    def _produccion_demo(self):
        if self._intentar('bom', 'GET', '/api/produccion/ordenes'):
            return None
        candidatas = [c for c in (self._intentar('bom', 'GET', '/api/produccion/candidatas-mrp') or []) if c.get('tieneEstructura')]
        if not candidatas:
            return None
        destino = self._almacen('terminado', 'producto')
        conversion = self._intentar('bom', 'POST', '/api/produccion/ordenes/desde-mrp', {
            'ordenesPlanificadas': [c['ordenPlanificadaId'] for c in candidatas[:4]], 'almacenComponentesId': None,
            'almacenDestinoId': destino}) or {}
        creadas = conversion.get('creadas', [])
        liberadas = 0
        for orden in creadas[:2]:
            if self._intentar('bom', 'POST', f"/api/produccion/ordenes/{orden['id']}/liberar"):
                liberadas += 1
        return f'{len(creadas)} órdenes de producción ({liberadas} liberadas)'

    def _lote_demo(self):
        """Un material con lote (el barniz, si existe) y una entrada que vence en 25 días: aparece en "por vencer"."""
        articulos = self.admin.listar('/api/articulos')
        barniz = next((a for a in articulos if 'barniz' in a['descripcion'].lower() and a['activo']), None)
        if not barniz or barniz.get('controlaLote'):
            return None
        cuerpo = {k: barniz.get(k) for k in ('idUnidad', 'codigo', 'descripcion', 'tipo', 'origen', 'leadTime', 'activo', 'consumoAnual')}
        cuerpo['controlaLote'] = True
        self._intentar('catalogo', 'PUT', f"/api/articulos/{barniz['id']}", cuerpo)
        self._intentar('almacenes', 'POST', '/api/movimientos', {
            'idArticulo': barniz['id'], 'idAlmacen': self._almacen('materia'), 'tipo': 'ENTRADA', 'cantidad': 12,
            'motivo': 'Compra de barniz con lote', 'lote': f"B-{dt.date.today():%y%m}-01",
            'fechaVencimiento': (dt.date.today() + dt.timedelta(days=25)).isoformat()})
        return f"lote de {barniz['codigo']} por vencer"

    def _toma_demo(self):
        if self._intentar('almacenes', 'GET', '/api/inventario-fisico'):
            return None
        toma = self._intentar('almacenes', 'POST', '/api/inventario-fisico', {
            'almacenId': self._almacen('herraje', 'materia'), 'observaciones': 'Conteo de fin de mes'})
        if not toma:
            return None
        lineas = toma.get('lineas', [])[:6]
        conteos = [{'lineaId': l['id'], 'cantidadContada': max(0, float(l['cantidadSistema']) - (1 if i == 0 else 0))}
                   for i, l in enumerate(lineas)]
        if conteos:
            self._intentar('almacenes', 'PUT', f"/api/inventario-fisico/{toma['id']}/conteos", conteos)
        return f"toma {toma['codigo']} abierta para aprobar"

    def _version_demo(self):
        boms = self.admin.listar('/api/boms')
        if any((b.get('version') or 1) > 1 for b in boms):
            return None
        activa = next((b for b in boms if b.get('estado') == 'ACTIVO'), None)
        if not activa:
            return None
        nueva = self._intentar('bom', 'POST', f"/api/boms/{activa['id']}/versiones", {'nota': 'Cambio de proveedor de la madera'})
        return 'versión 2 en borrador' if nueva else None

    # --- Reportes y apariencia ------------------------------------------------------------------------
    def cargar_consultas(self):
        if 'reportes' not in self.e['modulos'] or not self.e.get('consultas'):
            return
        existentes = {c['nombre'] for c in self.admin.listar('/api/reportes/qbe/consultas-guardadas')}
        for nombre, descripcion, entidad, filtros in self.e['consultas']:
            if nombre in existentes:
                continue
            configuracion = {'entidad': entidad, 'filtros': [{'campo': c, 'operador': o, 'valor': v, 'valorHasta': None} for c, o, v in filtros]}
            self.llamar('consultas', 'POST', '/api/reportes/qbe/consultas-guardadas', {
                'nombre': nombre, 'descripcion': descripcion, 'entidad': entidad, 'configuracionJson': json.dumps(configuracion, ensure_ascii=False)})

    def personalizar(self):
        quien = self.sesion(self.e.get('personalizacion_por', 'admin'))
        actual = self.admin.llamar('GET', '/api/tenant/ui-config')
        primario, secundario, acento = self.e['colores']
        if actual.get('colorPrimario', '').upper() != primario.upper():
            quien.llamar('PUT', '/api/tenant/ui-config', {
                'colorPrimario': primario, 'colorSecundario': secundario, 'colorAcento': acento,
                'modoTema': actual.get('modoTema', 'CLARO'), 'idiomaDefecto': actual.get('idiomaDefecto', 'es'),
                'posicionMenu': actual.get('posicionMenu', 'LATERAL'), 'menuColapsado': bool(actual.get('menuColapsado')),
                'itemsMenu': actual.get('itemsMenu') or {}})
        if not actual.get('logoDisponible'):
            forma, uno, dos = self.e['emblema']
            quien.subir('/api/tenant/ui-config/logo', 'emblema.png', 'image/png', emblema_png(forma, uno, dos))
        for clave in self.e.get('tema_oscuro', []):
            self.sesion(clave).llamar('PUT', '/api/auth/me/preferencias', {'tema': 'OSCURO'})

    def cargar_calendario(self):
        actuales = {c['fecha']: c for c in self.admin.listar('/api/configuracion/calendario')}
        for fecha in sorted(FERIADOS):
            motivo = NOMBRES_FERIADOS.get((fecha.month, fecha.day))
            if not motivo:
                continue
            fila = actuales.get(fecha.isoformat())
            if fila is None:
                self.admin.llamar('POST', '/api/configuracion/calendario', {'fecha': fecha.isoformat(), 'esLaborable': False,
                                                                            'motivoNoLaborable': motivo}, permitir=(409,))
            elif fila.get('esLaborable'):
                self.admin.llamar('PUT', f"/api/configuracion/calendario/{fila['id']}", {'esLaborable': False, 'motivoNoLaborable': motivo})

    def cargar_respaldos(self):
        """Devuelve un aviso si el respaldo falla: en la nube sirve para saber si los buckets existen."""
        ajustes = self.e.get('respaldos')
        if not ajustes:
            return
        try:
            if ajustes.get('programacion'):
                self.admin.llamar('PUT', '/api/respaldos/programacion', ajustes['programacion'])
            if not self.admin.listar('/api/respaldos'):
                respaldo = self.admin.llamar('POST', '/api/respaldos', {'modulos': []})
                self.avisar(f"  Respaldo manual: {respaldo.get('registros')} registros, {respaldo.get('tamanoBytes')} bytes.")
        except ErrorApi as error:
            self.avisos.append(f'Respaldo no disponible: HTTP {error.estado} {str(error.detalle)[:160]}')

    def leer_notificaciones(self):
        """Un planificador al día y los demás con alertas pendientes, como en cualquier equipo."""
        for clave in self.e.get('leen_todo', []):
            self.sesion(clave).llamar('PATCH', '/api/notificaciones/leer-todas')

    # --- Fases ---------------------------------------------------------------------------------------
    def cargar_base(self):
        """Todo lo que no depende de las fechas: se corre antes de ajustarlas por SQL."""
        self.cargar_equipo()
        self.cargar_unidades()
        self.cargar_almacenes()
        self.cargar_articulos()
        self.cargar_boms()
        self.cargar_parametros()
        self.cargar_proveedores()
        # Después de los proveedores: la clase ABC se calcula con sus precios
        self.llamar('parametros', 'POST', '/api/articulos/calcular-abc')
        self.cargar_pedidos()
        total = self.cargar_movimientos()
        self.dar_de_baja_articulos()
        self.cargar_calendario()
        return total

    def cargar_final(self):
        """Lo que usa las fechas reales: plan maestro, MRP, reportes y apariencia."""
        self.cargar_plan()
        corridas = self.correr_mrp()
        self.cargar_consultas()
        self.personalizar()
        self.cargar_movimientos_de_hoy()
        self.leer_notificaciones()
        self.cargar_respaldos()
        return corridas


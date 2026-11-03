"""Genera la historia de una empresa: pedidos y movimientos de inventario coherentes entre sí.

Simula la fábrica día a día con las reglas del negocio: cada pedido completado se despacha en su fecha
comprometida, lo despachado se fabricó antes (consumiendo los materiales de su BOM) y lo consumido se
compró al proveedor predeterminado cuando el stock llegó al punto de reorden. Así el Kardex, los pedidos y
los reportes cuentan la misma historia y ningún saldo queda negativo. Todo sale de una semilla fija: la
misma empresa genera siempre lo mismo y una segunda carga no duplica nada.
"""
import collections
import datetime as dt
import math
import random

# El "hoy" de la historia: lo anterior ya pasó y lo posterior todavía se puede comprometer.
CORTE = dt.date(2026, 11, 3)

FERIADOS = {dt.date(2026, 1, 1), dt.date(2026, 1, 22), dt.date(2026, 2, 16), dt.date(2026, 2, 17),
            dt.date(2026, 4, 3), dt.date(2026, 5, 1), dt.date(2026, 6, 4), dt.date(2026, 6, 22),
            dt.date(2026, 8, 6), dt.date(2026, 9, 24), dt.date(2026, 11, 2), dt.date(2026, 12, 25),
            dt.date(2027, 1, 1)}

ENTERAS = {'und', 'par', 'jgo'}
SALIDAS = {'SALIDA', 'AJUSTE_NEGATIVO'}
MESES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto', 'septiembre', 'octubre',
         'noviembre', 'diciembre']


class Azar:
    """Solo usa random(), cuya secuencia Python mantiene entre versiones."""

    def __init__(self, semilla):
        self._r = random.Random(semilla)

    def real(self):
        return self._r.random()

    def si(self, probabilidad):
        return self._r.random() < probabilidad

    def entre(self, minimo, maximo):
        return minimo + int(self._r.random() * (maximo - minimo + 1))

    def uno(self, opciones):
        return opciones[int(self._r.random() * len(opciones))]

    def por_peso(self, opciones, peso):
        total = sum(peso(o) for o in opciones)
        punto = self._r.random() * total
        for opcion in opciones:
            punto -= peso(opcion)
            if punto <= 0:
                return opcion
        return opciones[-1]


def es_habil(dia, dias_laborales=6):
    return dia.weekday() < dias_laborales and dia not in FERIADOS


def siguiente_habil(dia):
    while not es_habil(dia):
        dia += dt.timedelta(days=1)
    return dia


def anterior_habil(dia):
    dia -= dt.timedelta(days=1)
    while not es_habil(dia):
        dia -= dt.timedelta(days=1)
    return dia


def dias_habiles(desde, hasta):
    dia = desde
    while dia <= hasta:
        if es_habil(dia):
            yield dia
        dia += dt.timedelta(days=1)


def bonito(valor):
    """Redondea hacia arriba a 1, 2 o 5 por potencia de diez: los lotes reales son números redondos."""
    if valor <= 1:
        return 1
    potencia = 10 ** math.floor(math.log10(valor))
    for factor in (1, 2, 5, 10):
        if valor <= factor * potencia:
            return factor * potencia
    return 10 * potencia


def cifras(valor, significativas=3):
    if valor <= 0:
        return 0
    potencia = 10 ** (math.floor(math.log10(valor)) - significativas + 1)
    resultado = math.ceil(valor / potencia) * potencia
    return round(resultado, 2) if resultado < 1000 else int(resultado)


def lineas_bom(empresa, articulo):
    """Líneas del BOM activo; un fantasma no tiene stock propio y se reemplaza por sus componentes."""
    bom = empresa['boms'].get(articulo)
    if not bom or bom['estado'] != 'ACTIVO':
        return []
    agrupadas = collections.OrderedDict()
    for componente, cantidad, merma in bom['lineas']:
        if empresa['articulos'][componente]['origen'] == 'FANTASMA':
            for sub, subcantidad, submerma in lineas_bom(empresa, componente):
                previa = agrupadas.get(sub, (0, submerma))
                agrupadas[sub] = (previa[0] + cantidad * subcantidad, submerma)
        else:
            previa = agrupadas.get(componente, (0, merma))
            agrupadas[componente] = (previa[0] + cantidad, merma)
    return [(c, q, m) for c, (q, m) in agrupadas.items()]


def generar_pedidos(empresa, azar):
    if not empresa.get('clientes') or not empresa.get('pedidos'):
        return []
    desde = empresa['desde']
    dias = list(dias_habiles(desde, CORTE))
    recientes = [d for d in dias if d >= CORTE - dt.timedelta(days=35)]
    cantidad_recientes = empresa['pedidos'] // 4  # la cartera por entregar pesa más que un reparto parejo
    fechas = sorted([dias[int(azar.real() * len(dias))] for _ in range(empresa['pedidos'] - cantidad_recientes)]
                    + [recientes[int(azar.real() * len(recientes))] for _ in range(cantidad_recientes)])
    fechas[-3:] = [CORTE] * 3  # lo que entró hoy: alimenta la demanda del mes en el tablero
    pedidos = []
    for numero, emision in enumerate(fechas, 1):
        grupo = azar.por_peso(empresa['clientes'], lambda g: g['peso'])
        lineas = collections.OrderedDict()
        for producto, minimo, maximo, probabilidad in grupo['mezcla']:
            if azar.si(probabilidad) and len(lineas) < 4:
                cantidad = azar.entre(minimo, maximo)
                lineas[producto] = cantidad - cantidad % 5 if cantidad >= 20 else cantidad
        if not lineas:
            producto, minimo, maximo, _ = grupo['mezcla'][0]
            lineas[producto] = azar.entre(minimo, maximo)
        plazo = azar.entre(24, 68) if emision >= CORTE - dt.timedelta(days=35) and azar.si(.7) else azar.entre(12, 35)
        comprometida = siguiente_habil(emision + dt.timedelta(days=plazo))
        if comprometida < CORTE - dt.timedelta(days=4):
            estado = 'CANCELADO' if azar.si(.08) else 'COMPLETADO'
        elif comprometida <= CORTE + dt.timedelta(days=9):
            estado = 'EN_PRODUCCION'
        else:
            estado = 'BORRADOR' if azar.si(.15) else 'CONFIRMADO'
        pedidos.append({'codigo': f"{empresa['prefijo_pedido']}-2026-{numero:04d}", 'cliente': azar.uno(grupo['nombres']),
                        'emision': emision, 'comprometida': comprometida, 'estado': estado,
                        'lineas': list(lineas.items())})
    # Dos entregas atrasadas: ya pasó la fecha y siguen en producción
    atrasables = [p for p in pedidos if p['estado'] == 'COMPLETADO' and p['comprometida'] >= CORTE - dt.timedelta(days=18)]
    for pedido in atrasables[:2]:
        pedido['estado'] = 'EN_PRODUCCION'
    return pedidos


def generar_ventas(empresa, azar):
    """Ventas directas (sin pedido): la única demanda en los planes que no incluyen pedidos."""
    ventas = []
    por_semana = empresa.get('ventas_semana', 0)
    if not por_semana:
        return ventas
    productos = [c for c, a in empresa['articulos'].items() if a['tipo'] == 'PRODUCTO_TERMINADO' and a['activo']
                 and c in empresa['boms'] and empresa['boms'][c]['estado'] == 'ACTIVO']
    for dia in dias_habiles(empresa['desde'], CORTE - dt.timedelta(days=1)):
        if azar.si(por_semana / 6):
            producto = azar.uno(productos)
            ventas.append({'dia': dia, 'producto': producto, 'cantidad': azar.entre(*empresa.get('venta_rango', (1, 6)))})
    return ventas


def consumo_anual(empresa, pedidos, ventas):
    """Consumo anual de cada artículo: lo vendido llevado a un año, explotado por los BOM activos."""
    semanas = (CORTE - empresa['desde']).days / 7
    vendido = collections.Counter()
    for pedido in pedidos:
        if pedido['estado'] != 'CANCELADO':
            for producto, cantidad in pedido['lineas']:
                vendido[producto] += cantidad
    for venta in ventas:
        vendido[venta['producto']] += venta['cantidad']
    total = collections.Counter()

    def explotar(articulo, cantidad):
        total[articulo] += cantidad
        for componente, por_unidad, merma in (empresa['boms'].get(articulo) or {'lineas': [], 'estado': ''})['lineas']:
            if empresa['boms'][articulo]['estado'] == 'ACTIVO':
                explotar(componente, cantidad * por_unidad * (1 + merma / 100))

    for codigo, articulo in empresa['articulos'].items():
        if articulo['tipo'] == 'PRODUCTO_TERMINADO' and articulo['activo']:
            explotar(codigo, max(vendido[codigo] * 52 / semanas, articulo.get('consumo_minimo') or 12))
    for codigo, articulo in empresa['articulos'].items():
        if articulo.get('consumo_minimo') and total[codigo] < articulo['consumo_minimo']:
            total[codigo] = articulo['consumo_minimo']
    return {codigo: (int(cifras(total[codigo])) if articulo['unidad'] in ENTERAS else cifras(total[codigo]))
            for codigo, articulo in empresa['articulos'].items() if total[codigo] > 0}


def parametros_planificacion(empresa, consumo):
    """Stock de seguridad, punto de reorden y política de lote deducidos del consumo y del plazo."""
    parametros = {}
    for codigo, articulo in empresa['articulos'].items():
        if not articulo['activo'] or articulo['origen'] == 'FANTASMA' or not consumo.get(codigo):
            continue
        semanal = consumo[codigo] / 52
        entera = articulo['unidad'] in ENTERAS
        if articulo['tipo'] == 'PRODUCTO_TERMINADO':
            seguridad, cobertura, politica, periodos = semanal, 1.5, 'LOTE_A_LOTE', None
        elif articulo['origen'] == 'FABRICADO':
            seguridad, cobertura, politica, periodos = semanal * .5, 2, 'LOTE_A_LOTE', None
        elif articulo.get('consumible'):
            seguridad, cobertura, politica, periodos = semanal * 2, 7, 'POQ', 2 + len(codigo) % 3
        else:
            seguridad, cobertura, politica, periodos = semanal, 5, 'CANTIDAD_FIJA', None
        seguridad = max(cifras(seguridad, 2), 1 if entera else .5)
        reorden = cifras(seguridad + semanal * max(articulo['plazo'] / 7, 1), 2)
        lote = bonito(max(semanal * cobertura, 1))
        multiplo = max(bonito(lote / 5), 1) if politica == 'CANTIDAD_FIJA' else 1
        parametros[codigo] = {'stockSeguridad': seguridad, 'puntoReorden': reorden, 'loteMinimo': lote,
                              'loteMultiplo': multiplo, 'politicaLote': politica, 'periodosPoq': periodos}
    return parametros


class Simulador:
    def __init__(self, empresa, azar, pedidos, ventas, consumo, parametros):
        self.e = empresa
        self.a = empresa['articulos']
        self.z = azar
        self.pedidos = pedidos
        self.ventas = ventas
        self.consumo = consumo
        self.parametros = parametros
        self.ultimo_dia = anterior_habil(CORTE)
        self.stock = collections.Counter()  # (artículo, almacén) -> centésimas
        self.movimientos = []
        self.reloj = {}
        self.pendientes = collections.Counter()  # consumibles usados que se descargan cada quincena
        self.en_camino = {}  # artículo -> día de llegada de la compra
        self.programado = collections.Counter()
        self.agenda_lotes = collections.defaultdict(list)
        self.numero_lote = empresa.get('primer_lote', 100)
        self.factura_compra = empresa.get('primera_factura', 4600)
        self.nota_entrega = empresa.get('primera_nota', 240)
        self.factura_venta = empresa.get('primera_venta', 1000)
        self.guia = empresa.get('primera_guia', 400)
        self.proveedor = {codigo: razon for razon, _, _, _, _, _, suministros in empresa.get('proveedores', [])
                          for codigo, _, _, predeterminado in suministros if predeterminado}
        self.bajos = empresa.get('quiebres', {})
        self.inicio_quiebre = CORTE - dt.timedelta(days=empresa.get('dias_quiebre', 24))

    # --- Registro de movimientos --------------------------------------------------------------------
    def _hora(self, dia):
        minuto = self.reloj.get(dia, 7 * 60 + 25 + self.z.entre(0, 25))
        minuto += self.z.entre(3, 14) if minuto < 18 * 60 else 1
        self.reloj[dia] = minuto
        return dt.datetime.combine(dia, dt.time()) + dt.timedelta(minutes=minuto)

    def _registrar(self, cuando, articulo, almacen, tipo, centesimas, motivo, ubicacion=None):
        clave = (articulo, almacen)
        self.stock[clave] += -centesimas if tipo in SALIDAS else centesimas
        if self.stock[clave] < 0:
            raise ValueError(f'Saldo negativo: {articulo} en {almacen} el {cuando} ({motivo})')
        self.movimientos.append({'fecha': cuando, 'articulo': articulo, 'almacen': almacen, 'tipo': tipo,
                                 'cantidad': centesimas / 100, 'motivo': motivo,
                                 'ubicacion': ubicacion or self.a[articulo].get('ubicacion'),
                                 'actor': self.e['almaceneros'].get(almacen, self.e['almacenero_general'])})

    def _centesimas(self, articulo, cantidad):
        if self.a[articulo]['unidad'] in ENTERAS:
            return math.ceil(cantidad - 1e-9) * 100
        return max(math.ceil(cantidad * 100 - 1e-6), 1)

    def _mov(self, dia, articulo, tipo, cantidad, motivo, almacen=None):
        self._registrar(self._hora(dia), articulo, almacen or self.a[articulo]['almacen'], tipo,
                        self._centesimas(articulo, cantidad), motivo)

    def _disponible(self, articulo, almacen=None):
        return self.stock[(articulo, almacen or self.a[articulo]['almacen'])] / 100

    # --- Compras ------------------------------------------------------------------------------------
    def _lote_compra(self, articulo, necesario=0):
        parametro = self.parametros.get(articulo)
        lote = parametro['loteMinimo'] if parametro else 10
        return max(lote, lote * math.ceil(necesario / lote)) if lote else necesario

    def _comprar(self, dia, articulo, cantidad):
        self.factura_compra += self.z.entre(1, 9)
        proveedor = self.proveedor.get(articulo)
        origen = f'Compra a {proveedor}' if proveedor else 'Compra en el mercado local'
        self._mov(dia, articulo, 'ENTRADA', cantidad, f'{origen}, factura {self.factura_compra}')

    def _en_quiebre(self, dia, articulo):
        return articulo in self.bajos and dia >= self.inicio_quiebre

    def _asegurar_material(self, dia, articulo, requerido):
        if self._disponible(articulo) >= requerido or self._en_quiebre(dia, articulo):
            return
        cuando = anterior_habil(dia) if dia > self.e['desde'] else dia
        self._comprar(cuando, articulo, self._lote_compra(articulo, requerido - self._disponible(articulo)))
        self.en_camino.pop(articulo, None)

    def _reponer(self, dia):
        for codigo, articulo in self.a.items():
            if articulo['origen'] != 'COMPRADO' or not articulo['activo'] or codigo not in self.parametros:
                continue
            if codigo in self.en_camino or self._en_quiebre(dia, codigo):
                continue
            if self._disponible(codigo) <= self.parametros[codigo]['puntoReorden']:
                llegada = siguiente_habil(dia + dt.timedelta(days=max(articulo['plazo'], 1)))
                self.en_camino[codigo] = llegada

    def _recibir(self, dia):
        for codigo, llegada in list(self.en_camino.items()):
            if llegada <= dia:
                del self.en_camino[codigo]
                if not self._en_quiebre(dia, codigo):
                    self._comprar(dia, codigo, self._lote_compra(codigo))

    # --- Producción ---------------------------------------------------------------------------------
    def _consumir(self, dia, articulo, requerido, motivo):
        almacen = self.a[articulo]['almacen']
        centesimas = self._centesimas(articulo, requerido)
        if self._en_quiebre(dia, articulo):
            centesimas = min(centesimas, self.stock[(articulo, almacen)])
            if self.a[articulo]['unidad'] in ENTERAS:
                centesimas -= centesimas % 100
        if centesimas > 0:
            self._registrar(self._hora(dia), articulo, almacen, 'SALIDA', centesimas, motivo)

    def _fabricar(self, dia, articulo, cantidad, terminar=True):
        self.numero_lote += 1
        lote = f"L-{dia:%y%m}-{self.numero_lote:04d}"
        motivo = f"Consumo del lote {lote} de {self.a[articulo]['descripcion'].lower()}"
        for componente, por_unidad, merma in lineas_bom(self.e, articulo):
            requerido = cantidad * por_unidad * (1 + merma / 100)
            if self.a[componente].get('consumible'):
                self.pendientes[componente] += requerido
                continue
            if self.a[componente]['origen'] == 'FABRICADO':
                if self._disponible(componente) < requerido:
                    parametro = self.parametros.get(componente, {})
                    lote_sub = parametro.get('loteMinimo', 10)
                    faltante = requerido - self._disponible(componente)
                    self._fabricar(dia, componente, lote_sub * math.ceil(faltante / lote_sub))
            else:
                self._asegurar_material(dia, componente, requerido)
            self._consumir(dia, componente, requerido, motivo)
        if terminar:
            self._mov(dia, articulo, 'ENTRADA', cantidad, f'Ingreso de producción, lote {lote}')

    def _descargar_consumibles(self, dia):
        etiqueta = f'{dia:%d/%m/%Y}'
        for codigo, cantidad in list(self.pendientes.items()):
            if self.a[codigo]['unidad'] in ENTERAS and cantidad < 1:
                continue
            self._asegurar_material(dia, codigo, cantidad)
            self._consumir(dia, codigo, cantidad, f'Consumo de insumos de taller, quincena al {etiqueta}')
            del self.pendientes[codigo]

    def _planificar(self, dia):
        """Cada semana programa lotes para lo que se entrega en dos semanas y para el stock objetivo."""
        limite = dia + dt.timedelta(days=14)
        por_entregar = collections.Counter()
        for pedido in self.pedidos:
            if pedido['estado'] in ('COMPLETADO', 'EN_PRODUCCION') and dia <= pedido['comprometida'] <= limite:
                for producto, cantidad in pedido['lineas']:
                    por_entregar[producto] += cantidad
        for codigo, articulo in self.a.items():
            if articulo['tipo'] != 'PRODUCTO_TERMINADO' or not lineas_bom(self.e, codigo) or codigo not in self.parametros:
                continue
            objetivo = self.parametros[codigo]['stockSeguridad'] * self.e.get('objetivo_semanas', 1)
            falta = por_entregar[codigo] + objetivo - self._disponible(codigo) - self.programado[codigo]
            if falta <= 0:
                continue
            lote = self.parametros[codigo]['loteMinimo']
            cantidad = lote * math.ceil(falta / lote)
            cuando = siguiente_habil(dia + dt.timedelta(days=self.z.entre(0, 3)))
            if cuando <= self.ultimo_dia:
                self.agenda_lotes[cuando].append((codigo, cantidad))
                self.programado[codigo] += cantidad

    def _lotes_del_dia(self, dia):
        for producto, cantidad in self.agenda_lotes.pop(dia, []):
            terminar = dia < self.ultimo_dia - dt.timedelta(days=2) or self.z.si(.4)
            self._fabricar(dia, producto, cantidad, terminar)
            self.programado[producto] -= cantidad

    # --- Salidas de producto ------------------------------------------------------------------------
    def _despachar(self, dia):
        for pedido in self.pedidos:
            if pedido['estado'] == 'COMPLETADO' and pedido['comprometida'] == dia:
                self.nota_entrega += 1
                for producto, cantidad in pedido['lineas']:
                    if self._disponible(producto) < cantidad:
                        faltante = cantidad - self._disponible(producto)
                        lote = self.parametros[producto]['loteMinimo']
                        self._fabricar(dia, producto, lote * math.ceil(faltante / lote))
                    self._mov(dia, producto, 'SALIDA', cantidad,
                              f"Despacho a {pedido['cliente']}, pedido {pedido['codigo']}, nota de entrega {self.nota_entrega:04d}")

    def _vender(self, dia):
        for venta in self.ventas:
            if venta['dia'] != dia:
                continue
            producto = venta['producto']
            if self._disponible(producto) < venta['cantidad']:
                faltante = venta['cantidad'] - self._disponible(producto)
                lote = self.parametros[producto]['loteMinimo'] if producto in self.parametros else 10
                self._fabricar(dia, producto, lote * math.ceil(faltante / lote))
            self.factura_venta += 1
            self._mov(dia, producto, 'SALIDA', venta['cantidad'], f'Venta directa en fábrica, factura {self.factura_venta}')

    def _traspasos(self, dia):
        """Mueve producto al showroom y al depósito externo, y vende en el showroom."""
        showroom, deposito = self.e.get('showroom'), self.e.get('deposito')
        origen = self.e.get('almacen_pt')
        if showroom and dia.weekday() == 0 and dia.isocalendar()[1] % 3 == 0:
            for _ in range(3):
                producto = self.z.uno(self.e['exhibicion'])
                cantidad = self.z.entre(1, 3)
                if self._disponible(producto) >= cantidad:
                    self.guia += 1
                    self._mov(dia, producto, 'SALIDA', cantidad, f'Traspaso a {showroom}, guía {self.guia:04d}')
                    self._mov(dia, producto, 'ENTRADA', cantidad, f'Traspaso desde {origen}, guía {self.guia:04d}', showroom)
        if showroom and self.z.si(.22):
            en_sala = [p for p in self.e['exhibicion'] if self._disponible(p, showroom) >= 1]
            if en_sala:
                self.factura_venta += 1
                self._mov(dia, self.z.uno(en_sala), 'SALIDA', 1, f'Venta en showroom, factura {self.factura_venta}', showroom)
        if deposito and dia.weekday() == 2 and dia.day <= 7:
            for producto in self.e.get('voluminosos', []):
                if self._disponible(producto) >= 8:
                    self.guia += 1
                    self._mov(dia, producto, 'SALIDA', 3, f'Traspaso a {deposito}, guía {self.guia:04d}')
                    self._mov(dia, producto, 'ENTRADA', 3, f'Traspaso desde {origen}, guía {self.guia:04d}', deposito)

    def _ajustes(self, dia):
        """Inventario físico a fin de mes, mermas y devoluciones de clientes."""
        siguiente = siguiente_habil(dia + dt.timedelta(days=1))
        if siguiente.month == dia.month:
            return
        mes = MESES[dia.month - 1]
        candidatos = [c for c, a in self.a.items() if self._disponible(c) >= 5 and a['activo']]
        for _ in range(self.e.get('ajustes_mes', 3)):
            if not candidatos:
                break
            articulo = self.z.uno(candidatos)
            candidatos.remove(articulo)
            cantidad = max(1, round(self._disponible(articulo) * self.z.entre(1, 3) / 100))
            if self.z.si(.65):
                razon = self.z.uno(['faltante al contar', 'envase dañado', 'golpe en el traslado', 'humedad en el depósito'])
                self._mov(dia, articulo, 'AJUSTE_NEGATIVO', cantidad, f'Ajuste por inventario físico de {mes}: {razon}')
            else:
                razon = self.z.uno(['piezas sin registrar', 'sobrante al contar', 'devuelto de producción'])
                self._mov(dia, articulo, 'AJUSTE_POSITIVO', cantidad, f'Ajuste por inventario físico de {mes}: {razon}')
        fabricados = [c for c, a in self.a.items() if a['tipo'] == 'PRODUCTO_TERMINADO' and self._disponible(c) >= 3]
        if fabricados and self.z.si(.7):
            self._mov(dia, self.z.uno(fabricados), 'SALIDA', 1, f'Baja por defecto de calidad detectado en {mes}')

    def _devoluciones(self, dia):
        for pedido in self.pedidos:
            if pedido['estado'] == 'COMPLETADO' and pedido.get('devuelve') == dia:
                producto, cantidad = pedido['lineas'][0]
                razon = self.z.uno(['golpe en el tablero', 'error de color', 'pieza con defecto'])
                self._mov(dia, producto, 'ENTRADA', max(1, min(cantidad, 2)),
                          f"Devolución de {pedido['cliente']}, pedido {pedido['codigo']}: {razon}")

    # --- Corrida ------------------------------------------------------------------------------------
    def _inventario_inicial(self):
        inicio = self.e['desde']
        previos = {(m['articulo'], m['almacen']) for m in self.e.get('previos', [])}
        for movimiento in self.e.get('previos', []):
            self._registrar(movimiento['fecha'], movimiento['articulo'], movimiento['almacen'], movimiento['tipo'],
                            round(movimiento['cantidad'] * 100), movimiento['motivo'])
        for codigo, articulo in self.a.items():
            if not articulo['activo'] or articulo['origen'] == 'FANTASMA' or (codigo, articulo['almacen']) in previos:
                continue
            semanal = self.consumo.get(codigo, 0) / 52
            if semanal <= 0:
                continue
            semanas = 2 if articulo['origen'] == 'FABRICADO' else self.z.entre(4, 6)
            cantidad = cifras(max(semanal * semanas, 1), 2)
            self._registrar(dt.datetime.combine(inicio, dt.time(7, 5)) + dt.timedelta(minutes=self.z.entre(0, 50)), codigo,
                            articulo['almacen'], 'ENTRADA', self._centesimas(codigo, cantidad), 'Inventario inicial')

    def correr(self):
        self._inventario_inicial()
        for pedido in self.pedidos:
            if pedido['estado'] == 'COMPLETADO' and self.z.si(self.e.get('devoluciones', .06)):
                pedido['devuelve'] = siguiente_habil(pedido['comprometida'] + dt.timedelta(days=self.z.entre(3, 9)))
        semana = None
        for dia in dias_habiles(self.e['desde'], self.ultimo_dia):
            if dia.isocalendar()[1] != semana:
                semana = dia.isocalendar()[1]
                self._planificar(dia)
                if semana % 2 == 0 and dia > self.e['desde']:
                    self._descargar_consumibles(dia)
            if dia.weekday() in (0, 3):
                self._reponer(dia)
            self._recibir(dia)
            self._lotes_del_dia(dia)
            self._despachar(dia)
            self._vender(dia)
            self._traspasos(dia)
            self._devoluciones(dia)
            self._ajustes(dia)
        self._descargar_consumibles(self.ultimo_dia)
        self._cerrar_quiebres()
        return sorted(self.movimientos, key=lambda m: m['fecha'])

    def _cerrar_quiebres(self):
        """Deja los artículos elegidos bajo el punto de reorden o en cero: de ahí salen las alertas."""
        dia = self.ultimo_dia
        for codigo, nivel in self.bajos.items():
            if codigo not in self.parametros or not self.a[codigo]['activo']:
                continue
            parametro = self.parametros[codigo]
            objetivo = 0 if nivel == 'cero' else parametro['stockSeguridad'] * (.5 if nivel == 'critico' else 1.2)
            disponible = self._disponible(codigo)
            if disponible > objetivo:
                self._consumir(dia, codigo, disponible - objetivo, f'Consumo de cierre de semana en taller, {dia:%d/%m/%Y}')


def verificar(movimientos):
    """Ningún saldo negativo en orden cronológico y un motivo único por artículo y almacén."""
    saldos = collections.Counter()
    claves = set()
    for movimiento in movimientos:
        clave = (movimiento['articulo'], movimiento['almacen'], movimiento['motivo'])
        if clave in claves:
            raise ValueError(f'Movimiento repetido: {clave}')
        claves.add(clave)
        centesimas = round(movimiento['cantidad'] * 100)
        saldos[clave[:2]] += -centesimas if movimiento['tipo'] in SALIDAS else centesimas
        if saldos[clave[:2]] < 0:
            raise ValueError(f'Saldo negativo en orden cronológico: {clave} el {movimiento["fecha"]}')
    return {clave: valor / 100 for clave, valor in saldos.items()}


def plan_maestro(empresa, pedidos, consumo):
    """Doce semanas hacia atrás y doce hacia adelante por producto, con el pronóstico y los pedidos firmes."""
    azar = Azar(int(empresa['nit']) + 7)
    lunes = CORTE - dt.timedelta(days=CORTE.weekday())
    firmes = collections.Counter()
    for pedido in pedidos:
        if pedido['estado'] not in ('CANCELADO', 'BORRADOR'):
            anio, semana, _ = pedido['comprometida'].isocalendar()
            for producto, cantidad in pedido['lineas']:
                firmes[(producto, anio, semana)] += cantidad
    filas = []
    productos = [c for c, a in empresa['articulos'].items() if a['tipo'] == 'PRODUCTO_TERMINADO' and a['activo']
                 and lineas_bom(empresa, c)]
    for producto in productos:
        base = max(consumo.get(producto, 0) / 52, 1)
        for desplazamiento in range(-12, 13):
            anio, semana, _ = (lunes + dt.timedelta(weeks=desplazamiento)).isocalendar()
            estacion = 1 + .18 * math.sin(semana / 52 * 2 * math.pi) + (azar.real() - .5) * .2
            pronostico = max(round(base * estacion), 1)
            firme = firmes[(producto, anio, semana)]
            final = max(pronostico, firme)
            filas.append({'articulo': producto, 'anio': anio, 'semana': semana, 'pronostico': pronostico, 'firmes': firme,
                          'final': final, 'atp': max(final - firme, 0)})
    return filas


def generar(empresa):
    azar = Azar(int(empresa['nit']))
    pedidos = generar_pedidos(empresa, azar)
    ventas = generar_ventas(empresa, azar)
    consumo = consumo_anual(empresa, pedidos, ventas)
    parametros = parametros_planificacion(empresa, consumo)
    simulador = Simulador(empresa, azar, pedidos, ventas, consumo, parametros)
    movimientos = simulador.correr()
    saldos = verificar(movimientos)
    return {'pedidos': pedidos, 'movimientos': movimientos, 'consumo': consumo, 'parametros': parametros,
            'saldos': saldos, 'plan': plan_maestro(empresa, pedidos, consumo)}

"""Análisis sobre los DataFrames de `reportes`. Son funciones puras: no tocan la red, se pueden probar con tablas a mano."""
import pandas as pd

DIAS_ANIO = 365
# Con menos historia que esto, llevar la rotación a un año inventaría una cifra que los datos no sostienen.
DIAS_MINIMOS_PARA_ANUALIZAR = 30
DIAS_RIESGO = 7
DECIMALES_SALDO = 6  # Evita que un 1e-16 de la suma de decimales parezca un saldo real.

SIGNO_MOVIMIENTO = {'Entrada': 1, 'Ajuste positivo': 1, 'Salida': -1, 'Ajuste negativo': -1}
ORDEN_SITUACION = ['Atrasado', 'En riesgo', 'A tiempo', 'Completado', 'Cancelado']


def _porcentaje(parte, total):
    return (parte / total * 100).round(1) if total else parte * 0.0


def resumen_abc(catalogo):
    """Por clase: artículos, valor del inventario y su peso. `sin_costo` cuenta los artículos que no se pudieron valorar."""
    tabla = catalogo.groupby('clase_abc').agg(
        articulos=('codigo', 'count'),
        valor=('valor_total', 'sum'),
        sin_costo=('costo_unitario', lambda costos: int(costos.isna().sum())),
    ).reindex(['A', 'B', 'C'], fill_value=0)
    tabla['valor'] = tabla['valor'].astype(float)
    tabla['pct_articulos'] = _porcentaje(tabla['articulos'], tabla['articulos'].sum())
    tabla['pct_valor'] = _porcentaje(tabla['valor'], tabla['valor'].sum())
    return tabla[['articulos', 'pct_articulos', 'valor', 'pct_valor', 'sin_costo']]


def pareto_inventario(catalogo):
    """Artículos que retienen valor, de mayor a menor, con su porcentaje acumulado."""
    tabla = catalogo.loc[catalogo['valor_total'] > 0, ['codigo', 'descripcion', 'clase_abc', 'stock_actual', 'valor_total']]
    tabla = tabla.sort_values(['valor_total', 'codigo'], ascending=[False, True]).reset_index(drop=True)
    tabla['pct_acumulado'] = _porcentaje(tabla['valor_total'].cumsum(), tabla['valor_total'].sum())
    return tabla


def _saldos_diarios(movimientos, saldo_inicial, inicio, fin):
    """Una fila por día del período y una columna por artículo, con el saldo al cierre de ese día."""
    netos = movimientos.pivot_table(index='dia', columns='codigo', values='neto', aggfunc='sum')
    netos = netos.reindex(index=pd.date_range(inicio, fin), columns=saldo_inicial.index).fillna(0.0)
    return (netos.cumsum() + saldo_inicial).round(DECIMALES_SALDO)


def rotacion(kardex, catalogo, desde=None, hasta=None):
    """Rotación por artículo en un período, en unidades: salidas / inventario promedio.

    El inventario promedio es la media de los saldos al cierre de cada día del período. Los saldos no se guardan por
    fecha, así que se reconstruyen hacia atrás desde la existencia actual con los movimientos del Kárdex. Solo las
    salidas cuentan como consumo: los ajustes corrigen el saldo pero no son demanda. Sin fechas, el período va del primer
    al último movimiento. `rotacion_anual` queda vacía si el período tiene menos de 30 días.
    """
    columnas = ['codigo', 'descripcion', 'clase_abc', 'stock_actual']
    desconocidos = set(kardex['tipo'].dropna()) - set(SIGNO_MOVIMIENTO)
    if desconocidos:
        raise ValueError(f'Tipos de movimiento sin signo definido: {sorted(desconocidos)}')

    movimientos = kardex.assign(
        dia=kardex['fecha'].dt.normalize(),
        neto=kardex['cantidad'] * kardex['tipo'].map(SIGNO_MOVIMIENTO),
        salida=kardex['cantidad'].where(kardex['tipo'] == 'Salida', 0.0),
    )
    inicio = pd.Timestamp(desde) if desde else movimientos['dia'].min()
    fin = pd.Timestamp(hasta) if hasta else movimientos['dia'].max()
    dias = (fin - inicio).days + 1 if pd.notna(inicio) and pd.notna(fin) else 0

    en_periodo = movimientos[movimientos['dia'].between(inicio, fin)] if dias else movimientos.iloc[0:0]
    posteriores = movimientos[movimientos['dia'] > fin] if dias else movimientos.iloc[0:0]

    tabla = catalogo[columnas].set_index('codigo')
    tabla['salidas'] = en_periodo.groupby('codigo')['salida'].sum().reindex(tabla.index, fill_value=0.0)
    neto_periodo = en_periodo.groupby('codigo')['neto'].sum().reindex(tabla.index, fill_value=0.0)
    neto_posterior = posteriores.groupby('codigo')['neto'].sum().reindex(tabla.index, fill_value=0.0)

    tabla['inventario_final'] = (tabla['stock_actual'] - neto_posterior).round(DECIMALES_SALDO)
    tabla['inventario_inicial'] = (tabla['inventario_final'] - neto_periodo).round(DECIMALES_SALDO)
    if dias:
        saldos = _saldos_diarios(en_periodo, tabla['inventario_inicial'], inicio, fin)
        promedio = saldos.mean().round(DECIMALES_SALDO)
        minimo = saldos.min().clip(upper=tabla['inventario_inicial'])
    else:
        promedio = minimo = tabla['inventario_final']
    # Un saldo negativo indica historia incompleta: se deja sin rotación antes que dar una cifra inflada.
    historia_valida = (promedio > 0) & (minimo >= 0)
    tabla['inventario_promedio'] = promedio
    tabla['rotacion'] = (tabla['salidas'] / promedio).where(historia_valida).round(2)
    tabla['rotacion_anual'] = (tabla['rotacion'] * DIAS_ANIO / dias).round(2) if dias >= DIAS_MINIMOS_PARA_ANUALIZAR else float('nan')
    consumo_diario = tabla['salidas'] / dias if dias else tabla['salidas'] * float('nan')
    tabla['dias_cobertura'] = (tabla['inventario_final'] / consumo_diario).where(consumo_diario > 0).round(1)

    tabla = tabla.drop(columns='stock_actual').reset_index().sort_values(['rotacion', 'codigo'], ascending=[False, True],
                                                                        na_position='last').reset_index(drop=True)
    tabla.attrs.update(dias=dias, desde=inicio, hasta=fin)
    return tabla


def resumen_faltantes(faltantes):
    """Por clase ABC: artículos con faltante, unidades faltantes y la fecha estimada del primer quiebre."""
    return faltantes.groupby('clase_abc').agg(
        articulos=('codigo', 'count'),
        cantidad_faltante=('cantidad_faltante', 'sum'),
        primer_quiebre=('fecha_estimada', 'min'),
    )


def situacion_pedidos(pedidos, hoy=None):
    """Agrega `situacion` a cada pedido, con la misma regla del tablero de la web (ver /catalogo/analitica/pedidos-servicio).

    Atrasado si la fecha comprometida ya pasó, En riesgo si vence en 7 días o menos y A tiempo si no; los completados y
    cancelados quedan aparte.
    """
    hoy = pd.Timestamp(hoy).normalize() if hoy is not None else pd.Timestamp.now().normalize()
    compromiso = pedidos['fecha_comprometida'].dt.normalize()
    situacion = pd.Series('A tiempo', index=pedidos.index, dtype='object')
    situacion[compromiso <= hoy + pd.Timedelta(days=DIAS_RIESGO)] = 'En riesgo'
    situacion[compromiso < hoy] = 'Atrasado'
    situacion[pedidos['estado'] == 'Completado'] = 'Completado'
    situacion[pedidos['estado'] == 'Cancelado'] = 'Cancelado'
    return pedidos.assign(situacion=situacion)


def cartera_pedidos(pedidos, hoy=None):
    """Por situación: pedidos y unidades."""
    tabla = situacion_pedidos(pedidos, hoy).groupby('situacion').agg(
        pedidos=('codigo', 'count'), unidades=('cantidad_total', 'sum'),
    ).reindex(ORDEN_SITUACION, fill_value=0)
    tabla['unidades'] = tabla['unidades'].astype(float)
    return tabla


def cartera_por_cliente(pedidos, hoy=None):
    """Pedidos abiertos (ni completados ni cancelados) por cliente, de más a menos unidades."""
    abiertos = situacion_pedidos(pedidos, hoy)
    abiertos = abiertos[~abiertos['situacion'].isin(['Completado', 'Cancelado'])]
    tabla = abiertos.groupby('cliente').agg(
        pedidos=('codigo', 'count'),
        unidades=('cantidad_total', 'sum'),
        atrasados=('situacion', lambda s: int((s == 'Atrasado').sum())),
        proximo_compromiso=('fecha_comprometida', 'min'),
    )
    return tabla.sort_values('unidades', ascending=False)


def ordenes_por_semana(ordenes, fecha='fecha_liberacion'):
    """Órdenes y unidades por semana ISO y tipo, sin las canceladas. La semana se indica por su lunes.

    Por defecto agrupa por la fecha de liberación (cuándo hay que actuar); usa fecha='fecha_requerida' para ver cuándo
    se necesita el material. Las unidades suman artículos distintos: sirven como volumen, no como una cantidad física.
    """
    vigentes = ordenes[ordenes['estado'] != 'CANCELADA']
    semana = vigentes[fecha].dt.normalize() - pd.to_timedelta(vigentes[fecha].dt.day_of_week, unit='D')
    tabla = vigentes.assign(semana=semana).pivot_table(
        index='semana', columns='tipo', values='cantidad', aggfunc=['count', 'sum'], fill_value=0,
    )
    columnas = [('count', 'COMPRA', 'ordenes_compra'), ('count', 'PRODUCCION', 'ordenes_produccion'),
                ('sum', 'COMPRA', 'cantidad_compra'), ('sum', 'PRODUCCION', 'cantidad_produccion')]
    salida = pd.DataFrame(index=tabla.index)
    for medida, tipo, nombre in columnas:
        salida[nombre] = tabla[(medida, tipo)] if (medida, tipo) in tabla.columns else 0
    return salida

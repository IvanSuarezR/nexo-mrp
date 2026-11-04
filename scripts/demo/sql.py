"""Lo que la API no permite y una historia creíble necesita: fechas pasadas y estados de los pedidos.

La API fecha todo con el día de la carga y crea los pedidos como confirmados, a propósito. Estos scripts corren
una sola transacción por empresa, limitada a su NIT, y solo cambian las fechas y estados de la demostración. No
tocan saldos (el disparador de stock actúa al insertar) ni la bitácora, que es inmutable.
"""
import datetime as dt
import subprocess

from .historial import CORTE


def texto(valor):
    return "'" + str(valor).replace("'", "''") + "'"


def _empresa(nit):
    return f'(SELECT id_empresa FROM empresa WHERE nit = {texto(nit)})'


def _momento(fecha_hora):
    return f'{fecha_hora:%Y-%m-%d %H:%M:%S}-04'


def sql_renombres(empresa):
    """Cambia nombres ya cargados antes de seguir: los motivos identifican a cada movimiento."""
    renombres = empresa.get('renombres')
    if not renombres:
        return ''
    id_empresa = _empresa(empresa['nit'])
    partes = ['BEGIN;']
    for anterior, nuevo in renombres.get('clientes', []):
        partes.append(f'UPDATE pedido_cliente SET cliente = {texto(nuevo)} WHERE cliente = {texto(anterior)} AND id_empresa = {id_empresa};')
    for cliente, codigo in renombres.get('codigos', []):
        partes.append(f"UPDATE pedido_cliente SET codigo_pedido = {texto(codigo)} WHERE cliente = {texto(cliente)} "
                      f"AND codigo_pedido ~ '^PED-[0-9]+-[0-9]{{10,}}$' AND id_empresa = {id_empresa};")
    for anterior, nuevo in renombres.get('motivos', []):
        partes.append(f'UPDATE movimiento_inventario SET motivo = {texto(nuevo)} WHERE motivo = {texto(anterior)} AND id_empresa = {id_empresa};')
    partes.append('COMMIT;')
    return '\n'.join(partes) + '\n'


def sql_historia(empresa, historia):
    """Fechas de pedidos, movimientos y alertas de stock (se corre antes de planificar)."""
    id_empresa = _empresa(empresa['nit'])
    partes = ['BEGIN;']
    if historia['pedidos']:
        filas = ',\n'.join(f"({texto(p['codigo'])}, DATE {texto(p['emision'])}, DATE {texto(p['comprometida'])}, {texto(p['estado'])})"
                           for p in historia['pedidos'])
        partes.append(f"""UPDATE pedido_cliente p
   SET fecha_emision = v.emision, fecha_comprometida = v.comprometida, estado = v.estado
  FROM (VALUES {filas}) AS v(codigo, emision, comprometida, estado)
 WHERE p.codigo_pedido = v.codigo AND p.id_empresa = {id_empresa};""")
    if historia['movimientos']:
        filas = ',\n'.join(f"({texto(m['articulo'])}, {texto(m['almacen'])}, {texto(m['motivo'])}, TIMESTAMPTZ {texto(_momento(m['fecha']))})"
                           for m in historia['movimientos'])
        partes.append(f"""UPDATE movimiento_inventario m
   SET fecha = f.fecha
  FROM (SELECT a.id_articulo, x.id_almacen, v.motivo, v.fecha
          FROM (VALUES {filas}) AS v(articulo, almacen, motivo, fecha)
          JOIN articulo a ON a.codigo = v.articulo AND a.id_empresa = {id_empresa}
          JOIN almacen x ON x.nombre = v.almacen AND x.id_empresa = {id_empresa}) AS f
 WHERE m.id_articulo = f.id_articulo AND m.id_almacen = f.id_almacen AND m.motivo = f.motivo
   AND m.id_empresa = {id_empresa};""")
        limite = CORTE - dt.timedelta(days=empresa.get('dias_sin_leer', 6))
        partes.append(f"""-- Cada alerta de stock con la fecha de su movimiento; las viejas ya están leídas.
UPDATE notificacion n
   SET creada_en = m.fecha,
       leida = m.fecha < DATE {texto(limite)},
       leida_en = CASE WHEN m.fecha < DATE {texto(limite)} THEN m.fecha + INTERVAL '5 hours' END
  FROM movimiento_inventario m
 WHERE n.referencia_evento = 'MOVIMIENTO_INVENTARIO:' || m.id_movimiento
   AND m.id_empresa = {id_empresa};""")
    partes.append('COMMIT;')
    return '\n'.join(partes) + '\n'


def sql_cuenta(empresa):
    """Fechas de la cuenta: alta, vigencia del plan, equipo y auditoría (se corre al final de todo)."""
    vigencia = empresa.get('vigencia')
    if not vigencia:
        return ''
    id_empresa = _empresa(empresa['nit'])
    registro = vigencia['registro']
    partes = ['BEGIN;',
              f"UPDATE empresa SET creado_en = TIMESTAMPTZ {texto(registro + ' 10:15:00-04')} WHERE nit = {texto(empresa['nit'])};",
              f"""UPDATE usuario u SET creado_en = TIMESTAMPTZ {texto(registro + ' 10:20:00-04')} + o.n * INTERVAL '3 days 2 hours'
  FROM (SELECT id_usuario, row_number() OVER (ORDER BY id_usuario) - 1 AS n FROM usuario WHERE id_empresa = {id_empresa}) o
 WHERE u.id_usuario = o.id_usuario;"""]
    partes.append(f"UPDATE articulo SET creado_en = TIMESTAMPTZ {texto(registro + ' 15:40:00-04')} + INTERVAL '2 days' WHERE id_empresa = {id_empresa};")
    if vigencia.get('inicio'):
        fin = f"DATE {texto(vigencia['fin'])}" if vigencia.get('fin') else 'NULL'
        partes.append(f"""UPDATE suscripcion_empresa SET fecha_inicio = DATE {texto(vigencia['inicio'])}, fecha_fin = {fin}
 WHERE id_empresa = {id_empresa};""")
    if vigencia.get('solicitud'):
        partes.append(f"""UPDATE solicitud_upgrade SET fecha_solicitud = TIMESTAMPTZ {texto(vigencia['solicitud'] + ' 11:05:00-04')},
       fecha_resolucion = CASE WHEN fecha_resolucion IS NULL THEN NULL
                               ELSE TIMESTAMPTZ {texto(vigencia['solicitud'] + ' 11:05:00-04')} + INTERVAL '26 hours' END
 WHERE id_empresa = {id_empresa};""")
    # El pago de alta va con la vigencia; lo que resuelve una mejora de plan, con su solicitud
    base = texto((vigencia.get('inicio') or registro) + ' 09:30:00-04')
    resolucion = texto((vigencia.get('solicitud') or vigencia.get('inicio') or registro) + ' 09:30:00-04')
    partes.append(f"""UPDATE saas_pago_auditoria a
   SET fecha_utc = CASE WHEN a.accion LIKE '%UPGRADE' THEN TIMESTAMPTZ {resolucion} + INTERVAL '26 hours'
                        ELSE TIMESTAMPTZ {base} + o.n * INTERVAL '26 hours' END
  FROM (SELECT id_auditoria, row_number() OVER (ORDER BY id_auditoria) - 1 AS n FROM saas_pago_auditoria WHERE id_empresa = {id_empresa}) o
 WHERE a.id_auditoria = o.id_auditoria;""")
    partes.append('COMMIT;')
    return '\n'.join(partes) + '\n'


def ejecutar(script):
    """Corre el script con psql; la conexión sale de las variables PG* del entorno."""
    resultado = subprocess.run(['psql', '-q', '-v', 'ON_ERROR_STOP=1', '-f', '-'], input=script.encode('utf-8'),
                               capture_output=True, check=False)
    if resultado.returncode != 0:
        raise RuntimeError(resultado.stderr.decode('utf-8', 'replace')[-800:])

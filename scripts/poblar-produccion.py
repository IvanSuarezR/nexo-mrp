"""Prepara la demostración de NexoMRP en un servidor desplegado (lo corre GitHub Actions).

Carga empresas ficticias con seis meses de historia coherente, una por cada combinación de plan y estado de la
suscripción: artículos, BOM, almacenes, proveedores, pedidos, Kardex, plan maestro, MRP, reportes guardados, colores
y logos, además de equipos con correo y teléfono. Muebles Chiquitanos es la fábrica principal (plan Avanzado). Ver
scripts/demo/.

Va por fases: (1) registra y aprueba las empresas, (2) carga por la API todo lo que no depende de las fechas, (3) con
psql pone las fechas y estados que la API no permite, (4) planifica con esas fechas, (5) deja a cada empresa en su
estado final y (6) ajusta las fechas de las cuentas. Sin las variables PG* se omiten las fases de SQL y todo queda con
la fecha de la carga. Se puede correr varias veces: lo que ya existe no se duplica. Las credenciales salen del entorno
y nunca se imprimen:

  SUPER_ADMIN_EMAIL / SUPER_ADMIN_PASSWORD
  DEMO_ADMIN_EMAIL / DEMO_ADMIN_PASSWORD               Admin de Muebles Chiquitanos; su clave la usan las cuentas nuevas
  DEMO_QR_ADMIN_EMAIL / DEMO_QR_ADMIN_PASSWORD         Admin de la empresa con el pago por verificar
  DEMO_ALMACENERO_*, DEMO_PLANIFICADOR_*, DEMO_COMPRADOR_*, DEMO_JEFE_PRODUCCION_* (EMAIL y PASSWORD)

Uso: python scripts/poblar-produccion.py https://nexomrp-backend-xxxx.run.app
     (en GitHub: Actions › Datos de demostración › Run workflow)
"""
import os
import sys
import time

from demo import sql
from demo.cargador import Carga, credenciales
from demo.cliente import ErrorApi, Servidor
from demo.datos_empresas import OPERATIVAS, SIN_DATOS
from demo.datos_muebles import MUEBLES
from demo.historial import generar

BASE = sys.argv[1] if len(sys.argv) > 1 else 'http://localhost:8080'
ENV = os.environ
CUENTAS = ('DEMO_ADMIN', 'DEMO_QR_ADMIN', 'DEMO_ALMACENERO', 'DEMO_PLANIFICADOR', 'DEMO_COMPRADOR', 'DEMO_JEFE_PRODUCCION')
OBLIGATORIAS = ['SUPER_ADMIN_EMAIL', 'SUPER_ADMIN_PASSWORD'] + [f'{c}_{campo}' for c in CUENTAS for campo in ('EMAIL', 'PASSWORD')]
CON_DATOS = [MUEBLES] + OPERATIVAS
TODAS = CON_DATOS + SIN_DATOS
RUTA_TENANTS = '/api/saas/superadmin/tenants'

inicio = time.time()


def contar(texto):
    print(f'[{int(time.time() - inicio):>4}s] {texto}', flush=True)


def admin_de(empresa):
    if empresa.get('equipo'):
        return credenciales(next(p for p in empresa['equipo'] if p['clave'] == 'admin'), ENV)
    if empresa.get('variable_admin'):
        return ENV[f"{empresa['variable_admin']}_EMAIL"], ENV[f"{empresa['variable_admin']}_PASSWORD"]
    return empresa['admin_email'], ENV['DEMO_ADMIN_PASSWORD']


def empresas_registradas(super_admin):
    return {e['nit']: e for e in super_admin.listar(RUTA_TENANTS)}


def registrar(servidor, empresa, planes):
    email, clave = admin_de(empresa)
    plan = next(p['id'] for p in planes if p['nombre'].upper() == empresa['plan'])
    servidor.pausar_inicio_de_sesion()  # el registro comparte el límite de frecuencia del inicio de sesión
    estado, cuerpo = servidor.pedir('POST', '/api/saas/registro', {**empresa['registro'], 'planId': plan, 'adminEmail': email,
                                                                   'adminPassword': clave})
    if estado not in (200, 201):
        raise ErrorApi('POST', '/api/saas/registro', estado, cuerpo)
    contar(f"Registrada: {empresa['razon']} (plan {empresa['plan'].capitalize()}).")


def resolver_pago(super_admin, empresa, fila):
    """Aprueba o rechaza el pago de registro según el estado en que debe terminar la empresa."""
    if fila['estadoSuscripcion'] != 'PENDIENTE_VERIFICACION' or empresa['estado_final'] == 'PENDIENTE_VERIFICACION':
        return
    ruta = f"{RUTA_TENANTS}/{fila['idEmpresa']}"
    if empresa['estado_final'] == 'CANCELADA':
        super_admin.llamar('PATCH', f'{ruta}/rechazar-pago', {'motivo': empresa['motivo_rechazo']})
    else:
        super_admin.llamar('PATCH', f'{ruta}/aprobar-pago')


def tramitar_mejora(super_admin, servidor, empresa, fila, planes):
    """Deja una mejora de plan por verificar o rechazada, para que la consola tenga algo que atender."""
    solicitud = empresa.get('solicitud')
    if not solicitud:
        return
    ruta = f"{RUTA_TENANTS}/{fila['idEmpresa']}"
    if super_admin.llamar('GET', ruta).get('solicitudes'):
        return
    plan = next(p['id'] for p in planes if p['nombre'].upper() == solicitud['plan'])
    servidor.sesion(*admin_de(empresa)).llamar('POST', '/api/saas/upgrade', {
        'nuevoPlanId': plan, 'periodicidad': solicitud['periodicidad'], 'metodoPago': solicitud['metodo'],
        'comprobantePago': solicitud['comprobante']})
    if solicitud['resultado'] == 'RECHAZADA':
        super_admin.llamar('PATCH', f'{ruta}/rechazar-pago', {'motivo': solicitud['motivo']})


def ajustar_vigencia(super_admin, empresa, fila, planes):
    """Cambia de mensual a anual desde la consola: queda en el historial de la suscripción."""
    vigencia = empresa.get('vigencia', {})
    if not vigencia.get('periodicidad') or fila.get('periodicidad') == vigencia['periodicidad']:
        return
    plan = next(p['id'] for p in planes if p['nombre'].upper() == empresa['plan'])
    super_admin.llamar('PUT', f"{RUTA_TENANTS}/{fila['idEmpresa']}/suscripcion", {
        'planId': plan, 'periodicidad': vigencia['periodicidad'], 'fechaFin': vigencia['fin'], 'motivo': vigencia['motivo']})


def cerrar(super_admin, empresa, fila):
    objetivo = empresa['estado_final']
    if objetivo in ('SUSPENDIDA', 'VENCIDA') and fila['estadoSuscripcion'] != objetivo:
        super_admin.llamar('PATCH', f"{RUTA_TENANTS}/{fila['idEmpresa']}/estado", {'nuevoEstado': objetivo, 'motivo': empresa['razon_estado']})


def main():
    faltan = [nombre for nombre in OBLIGATORIAS if not ENV.get(nombre)]
    if faltan:
        raise SystemExit('Faltan variables: ' + ', '.join(faltan))
    con_sql = bool(ENV.get('PGDATABASE'))
    if not con_sql:
        contar('AVISO: sin variables PG*. Se omite el ajuste de fechas y estados: todo queda con la fecha de hoy.')

    servidor = Servidor(BASE)
    servidor.esperar()
    _, planes = servidor.pedir('GET', '/api/saas/planes')
    super_admin = servidor.sesion(ENV['SUPER_ADMIN_EMAIL'], ENV['SUPER_ADMIN_PASSWORD'])

    # 1. Empresas: cada una registrada y con su pago resuelto
    filas = empresas_registradas(super_admin)
    for empresa in TODAS:
        if empresa['nit'] not in filas:
            registrar(servidor, empresa, planes)
    filas = empresas_registradas(super_admin)
    for empresa in TODAS:
        resolver_pago(super_admin, empresa, filas[empresa['nit']])
    filas = empresas_registradas(super_admin)

    # 2. Datos por la API (las empresas ya suspendidas o vencidas de una corrida anterior no pueden operar)
    if con_sql:
        for empresa in CON_DATOS:
            guion = sql.sql_renombres(empresa)
            if guion:
                sql.ejecutar(guion)
    cargas = []
    for empresa in CON_DATOS:
        if filas[empresa['nit']]['estadoSuscripcion'] != 'ACTIVA':
            contar(f"{empresa['razon']}: ya está {filas[empresa['nit']]['estadoSuscripcion']}, no se vuelve a cargar.")
            continue
        historia = generar(empresa)
        carga = Carga(servidor, empresa, historia, ENV, contar)
        nuevos = carga.cargar_base()
        cargas.append(carga)
        contar(f"{empresa['razon']}: {len(empresa['articulos'])} artículos, {len(historia['pedidos'])} pedidos, "
               f"{len(historia['movimientos'])} movimientos ({nuevos} nuevos).")

    # 3. Fechas y estados que la API no permite
    if con_sql:
        for carga in cargas:
            sql.ejecutar(sql.sql_historia(carga.e, carga.h))
        contar('Fechas de pedidos y movimientos ajustadas.')

    # 4. Plan maestro, MRP, reportes, apariencia y respaldos, ya con las fechas reales
    for carga in cargas:
        corridas = carga.cargar_final()
        contar(f"{carga.e['razon']}: lista" + (f" ({'; '.join(corridas)})." if corridas else '.'))

    # 5. Cada empresa en su estado final
    filas = empresas_registradas(super_admin)
    for empresa in CON_DATOS:
        fila = filas[empresa['nit']]
        if fila['estadoSuscripcion'] == 'ACTIVA':
            tramitar_mejora(super_admin, servidor, empresa, fila, planes)
            ajustar_vigencia(super_admin, empresa, fila, planes)
        cerrar(super_admin, empresa, fila)

    # 6. Fechas de las cuentas: alta, vigencia del plan, equipo y auditoría
    if con_sql:
        for empresa in TODAS:
            guion = sql.sql_cuenta(empresa)
            if guion:
                sql.ejecutar(guion)
        contar('Fechas de las cuentas ajustadas.')

    # Comprobaciones finales
    avisos = [aviso for carga in cargas for aviso in carga.avisos]
    for aviso in sorted(set(avisos))[:40]:
        contar(f'AVISO: {aviso}')
    verificar(servidor, super_admin)
    contar(f'Terminado: {servidor.llamadas} llamadas a la API.')


def verificar(servidor, super_admin):
    """Cada cuenta entra y cada empresa muestra sus datos y su estado."""
    fallidas = 0
    for empresa in CON_DATOS:
        for persona in empresa['equipo']:
            if persona['activo'] and not servidor.sesion(*credenciales(persona, ENV)).puede_entrar():
                fallidas += 1
                contar(f"No pudo iniciar sesión: {persona['nombre']} {persona['apellido']} ({empresa['razon']}).")
    filas = empresas_registradas(super_admin)
    for empresa in TODAS:
        fila = filas[empresa['nit']]
        contar(f"{empresa['razon']}: plan {fila.get('planActual')}, {fila.get('estadoSuscripcion')}, vence {fila.get('fechaVencimiento')}, "
               f"{fila.get('totalUsuarios')} usuarios, {fila.get('totalArticulos')} artículos.")
    admin = servidor.sesion(*admin_de(MUEBLES))
    conteos = []
    for nombre, ruta in [('artículos', '/api/articulos'), ('almacenes', '/api/almacenes'), ('BOM', '/api/boms'),
                         ('proveedores', '/api/proveedores'), ('pedidos', '/api/pedidos-clientes'), ('saldos', '/api/saldos'),
                         ('filas del plan maestro', '/api/mps?anio=2026'), ('corridas MRP', '/api/mrp/corridas'),
                         ('usuarios', '/api/users'), ('consultas guardadas', '/api/reportes/qbe/consultas-guardadas')]:
        conteos.append(f'{len(admin.listar(ruta))} {nombre}')
    contar('Muebles Chiquitanos: ' + ', '.join(conteos) + '.')
    if fallidas:
        raise SystemExit(f'{fallidas} cuentas no pudieron iniciar sesión.')


if __name__ == '__main__':
    main()

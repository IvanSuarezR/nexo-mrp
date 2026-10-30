"""Prepara la demostración de NexoMRP en un servidor desplegado (lo corre GitHub Actions).

1. Si la empresa de demostración no existe, la registra (plan Avanzado, pago por QR) y el Super Admin
   aprueba el pago. Si ya existe con el pago pendiente, lo aprueba.
2. Registra una segunda empresa (plan Intermedio, pago por QR) y la deja con el pago por verificar,
   para que la consola del Super Admin tenga algo que atender.
3. Carga la fábrica de muebles con scripts/demo-presentacion.py: artículos, BOM, inventario,
   proveedores, pedidos, plan maestro, MRP y un usuario por rol.
4. Comprueba que cada cuenta inicia sesión y muestra cuántos datos quedaron.

Se puede correr varias veces: lo que ya existe no se duplica. Las credenciales salen de las variables
de entorno y nunca se imprimen:

  SUPER_ADMIN_EMAIL / SUPER_ADMIN_PASSWORD
  DEMO_ADMIN_EMAIL / DEMO_ADMIN_PASSWORD               Admin de la empresa de demostración
  DEMO_QR_ADMIN_EMAIL / DEMO_QR_ADMIN_PASSWORD         Admin de la empresa con el pago por verificar
  DEMO_ALMACENERO_*, DEMO_PLANIFICADOR_*, DEMO_COMPRADOR_*, DEMO_JEFE_PRODUCCION_* (EMAIL y PASSWORD)

Uso: python scripts/poblar-produccion.py https://nexomrp-backend-xxxx.run.app
     (en GitHub: Actions › Datos de demostración › Run workflow, con los secrets DEMO_* cargados)
"""
import json
import os
import subprocess
import sys
import time
import urllib.error
import urllib.request

BASE = sys.argv[1].rstrip('/') if len(sys.argv) > 1 else 'http://localhost:8080'
ENV = os.environ
CARPETA = os.path.dirname(os.path.abspath(__file__))

EMPRESA_DEMO = {
    'nit': '3025471018', 'razonSocial': 'Muebles Chiquitanos S.R.L.', 'tipoRubro': 'MANUFACTURA',
    'plan': 'AVANZADO', 'periodicidad': 'MENSUAL', 'metodoPago': 'QR', 'comprobantePago': 'QRMCH3025471',
    'adminNombre': 'Rosa', 'adminApellido': 'Justiniano', 'adminTelefono': '+591 71634521',
    'ciudad': 'Santa Cruz de la Sierra', 'correoEmpresa': 'contacto@muebleschiquitanos.test',
    'telefonoEmpresa': '+591 3 3367120', 'diasLaborales': 6, 'turnosTrabajo': 1, 'horizonteSemanas': 12,
    'tipoManufactura': 'POR_LOTES',
}
EMPRESA_PENDIENTE = {
    'nit': '1029384756', 'razonSocial': 'Panificadora La Espiga S.R.L.', 'tipoRubro': 'MANUFACTURA',
    'plan': 'INTERMEDIO', 'periodicidad': 'MENSUAL', 'metodoPago': 'QR', 'comprobantePago': 'QRLES1029384',
    'adminNombre': 'Jorge', 'adminApellido': 'Céspedes', 'adminTelefono': '+591 72291840',
    'ciudad': 'Cochabamba', 'correoEmpresa': 'ventas@laespiga.test', 'telefonoEmpresa': '+591 4 4251877',
    'diasLaborales': 6, 'turnosTrabajo': 2, 'horizonteSemanas': 8, 'tipoManufactura': 'POR_LOTES',
}
CUENTAS = [('Admin', 'DEMO_ADMIN'), ('Almacenero', 'DEMO_ALMACENERO'), ('Planificador', 'DEMO_PLANIFICADOR'),
           ('Comprador', 'DEMO_COMPRADOR'), ('Jefe de producción', 'DEMO_JEFE_PRODUCCION')]
OBLIGATORIAS = ['SUPER_ADMIN_EMAIL', 'SUPER_ADMIN_PASSWORD', 'DEMO_QR_ADMIN_EMAIL', 'DEMO_QR_ADMIN_PASSWORD'] + [
    f'{prefijo}_{campo}' for _, prefijo in CUENTAS for campo in ('EMAIL', 'PASSWORD')]


def llamar(metodo, ruta, cuerpo=None, token=None):
    """Devuelve (estado HTTP, cuerpo); no lanza por errores HTTP."""
    datos = json.dumps(cuerpo).encode() if cuerpo is not None else None
    peticion = urllib.request.Request(BASE + ruta, data=datos, method=metodo)
    peticion.add_header('Content-Type', 'application/json')
    if token:
        peticion.add_header('Authorization', 'Bearer ' + token)
    try:
        with urllib.request.urlopen(peticion, timeout=120) as respuesta:
            texto = respuesta.read()
            return respuesta.status, json.loads(texto) if texto else None
    except urllib.error.HTTPError as error:
        texto = error.read()[:300].decode('utf-8', 'replace')
        return error.code, texto


def exigir(estado, cuerpo, que):
    if estado not in (200, 201, 204):
        raise SystemExit(f'No se pudo {que}: HTTP {estado} {cuerpo}')
    return cuerpo


def lista(respuesta):
    if isinstance(respuesta, dict):
        for clave in ('content', 'items', 'datos'):
            if isinstance(respuesta.get(clave), list):
                return respuesta[clave]
    return respuesta if isinstance(respuesta, list) else []


def iniciar_sesion(prefijo):
    estado, cuerpo = llamar('POST', '/api/auth/login',
                            {'email': ENV[f'{prefijo}_EMAIL'], 'password': ENV[f'{prefijo}_PASSWORD']})
    return (cuerpo or {}).get('accessToken') if estado == 200 and isinstance(cuerpo, dict) else None, estado


def esperar_servidor():
    """Cloud Run puede estar apagado (mínimo 0 instancias): reintenta hasta que responda."""
    for _ in range(20):
        estado, _ = llamar('GET', '/actuator/health')
        if estado == 200:
            return
        time.sleep(6)
    raise SystemExit('El backend no respondió a /actuator/health.')


def registrar(datos, prefijo, planes):
    plan = next((p['id'] for p in planes if p.get('nombre', '').upper() == datos['plan']), None)
    if plan is None:
        raise SystemExit(f"No existe el plan {datos['plan']}.")
    cuerpo = {clave: valor for clave, valor in datos.items() if clave != 'plan'}
    cuerpo.update(planId=plan, adminEmail=ENV[f'{prefijo}_EMAIL'], adminPassword=ENV[f'{prefijo}_PASSWORD'])
    exigir(*llamar('POST', '/api/saas/registro', cuerpo), f"registrar {datos['razonSocial']}")
    print(f"Empresa registrada: {datos['razonSocial']} (plan {datos['plan'].capitalize()}, pago por QR).")


def empresa(token_sa, datos):
    estado, cuerpo = llamar('GET', '/api/saas/superadmin/tenants', token=token_sa)
    empresas = lista(exigir(estado, cuerpo, 'listar las empresas'))
    return next((e for e in empresas if e.get('nit') == datos['nit'] or e.get('razonSocial') == datos['razonSocial']),
                None)


faltan = [nombre for nombre in OBLIGATORIAS if not ENV.get(nombre)]
if faltan:
    raise SystemExit('Faltan variables: ' + ', '.join(faltan))

esperar_servidor()
planes = lista(exigir(*llamar('GET', '/api/saas/planes'), 'leer los planes'))
token_sa, estado = iniciar_sesion('SUPER_ADMIN')
if not token_sa:
    raise SystemExit(f'El Super Admin no pudo iniciar sesión (HTTP {estado}).')

# 1 y 2. Empresas: la de demostración queda activa; la segunda, con el pago por verificar
for datos, prefijo in [(EMPRESA_DEMO, 'DEMO_ADMIN'), (EMPRESA_PENDIENTE, 'DEMO_QR_ADMIN')]:
    if empresa(token_sa, datos) is None:
        registrar(datos, prefijo, planes)
    else:
        print(f"La empresa {datos['razonSocial']} ya existía.")

demo = empresa(token_sa, EMPRESA_DEMO)
if demo and demo.get('estadoSuscripcion') != 'ACTIVA':
    exigir(*llamar('PATCH', f"/api/saas/superadmin/tenants/{demo['idEmpresa']}/aprobar-pago", token=token_sa),
           'aprobar el pago de la empresa de demostración')
    print(f"Pago aprobado: {EMPRESA_DEMO['razonSocial']} queda activa.")

# 3. Datos de la fábrica de muebles y un usuario por rol
resultado = subprocess.run([sys.executable, os.path.join(CARPETA, 'demo-presentacion.py'), BASE, '-'], check=False)
if resultado.returncode != 0:
    raise SystemExit('La carga de datos de demostración falló.')

# 4. Comprobaciones: cada cuenta inicia sesión y los módulos tienen datos
for nombre, prefijo in CUENTAS + [('Admin de la empresa pendiente', 'DEMO_QR_ADMIN')]:
    token, estado = iniciar_sesion(prefijo)
    print(f"Inicio de sesión {'correcto' if token else f'con error (HTTP {estado})'}: {nombre}.")
    if not token:
        raise SystemExit(1)
token_admin, _ = iniciar_sesion('DEMO_ADMIN')
conteos = []
for nombre, ruta in [('artículos', '/api/articulos'), ('almacenes', '/api/almacenes'), ('BOM', '/api/boms'),
                     ('proveedores', '/api/proveedores'), ('pedidos', '/api/pedidos-clientes'),
                     ('saldos', '/api/saldos'), ('corridas MRP', '/api/mrp/corridas'), ('usuarios', '/api/users')]:
    estado, cuerpo = llamar('GET', ruta, token=token_admin)
    conteos.append(f'{len(lista(cuerpo))} {nombre}' if estado == 200 else f'{nombre}: HTTP {estado}')
print('Empresa de demostración: ' + ', '.join(conteos) + '.')
for datos in (EMPRESA_DEMO, EMPRESA_PENDIENTE):
    fila = empresa(token_sa, datos) or {}
    print(f"{datos['razonSocial']}: plan {fila.get('planActual')}, suscripción {fila.get('estadoSuscripcion')}.")

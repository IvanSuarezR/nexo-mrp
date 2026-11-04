"""Atajos para describir una empresa de demostración en tablas cortas (ver datos_muebles.py)."""

# Clave pública de TODAS las cuentas de las empresas de ejemplo, a pedido del equipo, para presentar y probar:
# son empresas ficticias, sin datos reales. La del Super Admin no: esa sigue en los secretos del despliegue.
CLAVE_EJEMPLO = '12345678'

# Merma habitual por tipo de material (%): la madera y la tela se recortan, los líquidos se pierden al aplicar.
MERMAS = {'madera': 3, 'tela': 5, 'liquido': 5, 'tornillo': 2, 'espuma': 2}


def articulo(codigo, descripcion, tipo, origen, unidad, plazo, almacen, ubicacion=None, consumible=False, activo=True,
             consumo_minimo=None, merma=0):
    return codigo, {'codigo': codigo, 'descripcion': descripcion, 'tipo': tipo, 'origen': origen, 'unidad': unidad,
                    'plazo': plazo, 'almacen': almacen, 'ubicacion': ubicacion, 'consumible': consumible,
                    'activo': activo, 'consumo_minimo': consumo_minimo, 'merma': merma}


def producto(codigo, descripcion, plazo, almacen, ubicacion=None, unidad='und', **extra):
    return articulo(codigo, descripcion, 'PRODUCTO_TERMINADO', 'FABRICADO', unidad, plazo, almacen, ubicacion, **extra)


def subensamble(codigo, descripcion, plazo, almacen, ubicacion=None, unidad='und', **extra):
    return articulo(codigo, descripcion, 'SUBENSAMBLE', 'FABRICADO', unidad, plazo, almacen, ubicacion, **extra)


def fantasma(codigo, descripcion, almacen, unidad='jgo'):
    return articulo(codigo, descripcion, 'SUBENSAMBLE', 'FANTASMA', unidad, 0, almacen)


def componente(codigo, descripcion, unidad, plazo, almacen, ubicacion=None, **extra):
    return articulo(codigo, descripcion, 'COMPONENTE', 'COMPRADO', unidad, plazo, almacen, ubicacion, **extra)


def materia(codigo, descripcion, unidad, plazo, almacen, ubicacion=None, **extra):
    return articulo(codigo, descripcion, 'MATERIA_PRIMA', 'COMPRADO', unidad, plazo, almacen, ubicacion, **extra)


def boms(articulos, tabla, fecha, estados=None):
    """Convierte {padre: [(componente, cantidad), ...]} agregando la merma que trae cada material."""
    estados = estados or {}
    resultado = {}
    for padre, lineas in tabla.items():
        completas = [(linea[0], linea[1], linea[2] if len(linea) > 2 else articulos[linea[0]]['merma']) for linea in lineas]
        resultado[padre] = {'estado': estados.get(padre, 'ACTIVO'), 'fecha': fecha, 'lineas': completas}
    return resultado


def correo(persona_o_nombre, dominio):
    """Correo de una persona: sin tildes ni eñes, como en cualquier casilla real."""
    import unicodedata
    limpio = unicodedata.normalize('NFKD', persona_o_nombre).encode('ascii', 'ignore').decode().lower().replace(' ', '.')
    return f'{limpio}@{dominio}'


def persona(clave, nombre, apellido, telefono, rol, dominio, activo=True):
    """Integrante del equipo: entra con su correo y la clave de ejemplo."""
    return {'clave': clave, 'nombre': nombre, 'apellido': apellido, 'telefono': telefono, 'rol': rol, 'activo': activo,
            'email': correo(f'{nombre} {apellido}', dominio)}

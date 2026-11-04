"""Lista las cuentas de la demostración para el recorrido E2E, con su correo y la clave de ejemplo.

Uso (desde scripts/): python -m demo.cuentas > cuentas.json
"""
import json

from .datos_empresas import OPERATIVAS
from .datos_muebles import MUEBLES
from .modelo import CLAVE_EJEMPLO


def cuentas():
    filas = []
    for empresa in [MUEBLES] + OPERATIVAS:
        for persona in empresa['equipo']:
            filas.append({'empresa': empresa['razon'], 'plan': empresa['plan'], 'estadoEmpresa': empresa['estado_final'],
                          'nombre': f"{persona['nombre']} {persona['apellido']}", 'rol': persona['rol'], 'activo': persona['activo'],
                          'email': persona['email'], 'clave': CLAVE_EJEMPLO})
    return filas


if __name__ == '__main__':
    print(json.dumps(cuentas(), ensure_ascii=False, indent=1))

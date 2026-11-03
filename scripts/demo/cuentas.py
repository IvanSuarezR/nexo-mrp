"""Lista las cuentas de la demostración para el recorrido E2E: correos y el nombre de la variable de cada clave.

Uso (desde scripts/): python -m demo.cuentas > cuentas.json
"""
import json

from .datos_empresas import OPERATIVAS
from .datos_muebles import MUEBLES


def cuentas():
    filas = []
    for empresa in [MUEBLES] + OPERATIVAS:
        for persona in empresa['equipo']:
            variable = persona['variable']
            filas.append({'empresa': empresa['razon'], 'plan': empresa['plan'], 'estadoEmpresa': empresa['estado_final'],
                          'nombre': f"{persona['nombre']} {persona['apellido']}", 'rol': persona['rol'], 'activo': persona['activo'],
                          'email': persona['email'], 'variableEmail': f'{variable}_EMAIL' if variable else None,
                          'variableClave': f'{variable}_PASSWORD' if variable else 'DEMO_ADMIN_PASSWORD'})
    return filas


if __name__ == '__main__':
    print(json.dumps(cuentas(), ensure_ascii=False, indent=1))

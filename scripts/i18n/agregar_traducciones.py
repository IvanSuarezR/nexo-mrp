"""Incorpora traducciones al diccionario de la web (`frontend/public/i18n/textos.en.json`).

Uso: python scripts/i18n/agregar_traducciones.py lote.json [otro.json ...]

Cada archivo es un objeto {"texto en español": "English text"}. Los que llevan {0}, {1}... van a "patrones" (el dato
cambia en la pantalla); los demás, a "textos". El diccionario queda ordenado para que los cambios se lean en git.
"""
import json
import os
import re
import sys

DICCIONARIO = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'frontend',
                                            'public', 'i18n', 'textos.en.json'))


def main():
    actual = json.load(open(DICCIONARIO, encoding='utf-8')) if os.path.exists(DICCIONARIO) else {}
    textos = dict(actual.get('textos', {}))
    patrones = dict(actual.get('patrones', {}))
    for ruta in sys.argv[1:]:
        for origen, destino in json.load(open(ruta, encoding='utf-8')).items():
            marcas_origen = sorted(re.findall(r'\{\d+\}', origen))
            if marcas_origen != sorted(re.findall(r'\{\d+\}', destino)):
                raise SystemExit(f'Las marcas no coinciden: {origen!r} -> {destino!r}')
            (patrones if marcas_origen else textos)[origen] = destino
    salida = {
        'textos': dict(sorted(textos.items(), key=lambda kv: kv[0].lower())),
        'patrones': dict(sorted(patrones.items(), key=lambda kv: kv[0].lower())),
    }
    with open(DICCIONARIO, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(salida, f, ensure_ascii=False, indent=2)
        f.write('\n')
    print(f'{len(textos)} textos y {len(patrones)} patrones en {DICCIONARIO}')


if __name__ == '__main__':
    main()

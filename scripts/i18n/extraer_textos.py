"""Textos de la web que ve la persona, para traducirlos al inglés (requisito 5).

Recorre las plantillas (.html y `template:` de los componentes) y los textos de los .ts que se muestran (avisos,
etiquetas de estados, títulos), y los compara con el diccionario `frontend/public/i18n/textos.en.json`.

Uso:
    python scripts/i18n/extraer_textos.py                    # cobertura por carpeta y total
    python scripts/i18n/extraer_textos.py --faltan           # los textos sin traducir (JSON)
    python scripts/i18n/extraer_textos.py --faltan carpeta   # solo los de features/<carpeta> (o core, layout, shared)

Un texto con interpolaciones ("Encontré {{ n }} artículos") queda como patrón: "Encontré {0} artículos".
"""
import html
import json
import os
import re
import sys
from collections import defaultdict

RAIZ = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'frontend'))
APP = os.path.join(RAIZ, 'src', 'app')
DICCIONARIO = os.path.join(RAIZ, 'public', 'i18n', 'textos.en.json')

ATRIBUTOS = ('placeholder', 'title', 'aria-label', 'ariaLabel', 'header', 'label', 'pTooltip', 'emptyMessage', 'alt',
             'subtitle', 'subtext', 'description', 'etiqueta', 'confirmLabel', 'cancelLabel')
# Textos entre comillas dentro de una interpolación o de un atributo enlazado: {{ x ? 'Guardando…' : 'Guardar' }}.
LITERAL = re.compile(r"'((?:[^'\\]|\\.)*)'")
LETRAS = re.compile(r'[A-Za-zÁÉÍÓÚáéíóúÑñ]')
CLAVES_TS = re.compile(r"\b(?:summary|detail|label|header|titulo|title|mensaje|descripcion|etiqueta|texto|tooltip|"
                       r"placeholder|message|acceptLabel|rejectLabel)\s*:\s*'((?:[^'\\]|\\.)*)'")
MAPA_TS = re.compile(r"^\s*[A-Z_0-9]+\s*:\s*'((?:[^'\\]|\\.)*)'\s*,?\s*$", re.M)
# Separador y marca de interpolación: caracteres de control que no aparecen en las plantillas.
SEPARADOR = chr(1)
MARCA = re.compile(chr(2) + r'(\d+)' + chr(2))


def limpiar(texto):
    # En la pantalla "&#64;" ya es "@" y "&nbsp;" un espacio: el diccionario guarda lo que se ve.
    return re.sub(r'\s+', ' ', html.unescape(texto)).strip()


def es_texto(texto):
    if not texto or not LETRAS.search(texto):
        return False
    if re.fullmatch(r'[a-z0-9_\-./:]+', texto):  # clases, rutas, nombres técnicos
        return False
    if re.fullmatch(r'[A-Z0-9_]+', texto):  # códigos internos
        return False
    if '-' in texto and re.fullmatch(r'[a-z0-9:\-/\[\]#.%! ]+', texto):  # clases de Tailwind
        return False
    if texto.startswith(('pi ', 'pi-', 'http', '@', '#')):
        return False
    if re.fullmatch(r'[A-Z_]+\.[\w.]*', texto):  # claves de ngx-translate (ya traducidas en es.json/en.json)
        return False
    if re.fullmatch(r'\d+px.*|[HhMmsdy:/.\- ]+', texto):  # estilos y formatos de fecha
        return False
    return True


def textos_de_plantilla(html):
    textos = set()
    html = re.sub(r'<!--.*?-->', ' ', html, flags=re.S)
    for nombre in ATRIBUTOS:
        for m in re.finditer(r'(?<![\[\w.-])' + re.escape(nombre) + r'="([^"]*)"', html):
            valor = limpiar(m.group(1))
            if es_texto(valor) and '{{' not in valor:
                textos.add(valor)
    # Atributos enlazados con un texto fijo: [header]="'Nueva orden'"
    for m in re.finditer(r'\[(?:attr\.)?(?:' + '|'.join(re.escape(a) for a in ATRIBUTOS) + r')\]="\'([^\'"]*)\'"', html):
        valor = limpiar(m.group(1))
        if es_texto(valor):
            textos.add(valor)
    # Texto entre etiquetas, sin bloques de control (@if, @for...). Las interpolaciones se apartan antes para que sus
    # llaves no se confundan con las de los bloques; un texto de varias líneas es un solo nodo en la pantalla.
    interpolaciones = []

    def apartar(m):
        interpolaciones.append(m.group(0))
        return chr(2) + str(len(interpolaciones) - 1) + chr(2)

    h = re.sub(r'\{\{.*?\}\}', apartar, html, flags=re.S)
    # Lo que muestra una interpolación o un atributo enlazado ("Guardando…" o "Guardar") también se ve en la pantalla.
    enlazados = interpolaciones + re.findall(r'\[(?:attr\.)?[\w.-]+\]="([^"]*)"', html)
    for expresion in enlazados:
        for m in LITERAL.finditer(expresion):
            valor = limpiar(m.group(1).replace("\\'", "'"))
            if (es_texto(valor) and re.search(r'[a-záéíóúñ]', valor) and not re.search(r'[/{}()=<>]', valor)
                    and (' ' in valor or re.match(r'[A-ZÁÉÍÓÚ¿¡]', valor))):
                textos.add(valor)
    # Una etiqueta termina en el primer > fuera de comillas: [class.x]="a > 0" no la corta.
    h = re.sub(r"""<(?:[^>"']|"[^"]*"|'[^']*')*>""", SEPARADOR, h)
    h = re.sub(r'@(?:if|else if|for|switch|case|defer|let)\s*\((?:[^()]|\((?:[^()]|\([^()]*\))*\))*\)\s*;?\s*\{?',
               SEPARADOR, h)
    h = re.sub(r'@(?:else|empty|default|placeholder|loading)\s*\{', SEPARADOR, h)
    h = h.replace('{', SEPARADOR).replace('}', SEPARADOR)
    for segmento in h.split(SEPARADOR):
        segmento = limpiar(segmento)
        if not es_texto(MARCA.sub('', segmento)):
            continue
        n = [0]

        def marcador(_):
            r = '{%d}' % n[0]
            n[0] += 1
            return r

        textos.add(MARCA.sub(marcador, segmento))
    return textos


def textos_de_ts(codigo):
    textos = set()
    # Textos armados con plantillas de JavaScript: `${n} desactivados` → "{0} desactivados".
    for m in re.finditer(r'`([^`]*)`', codigo):
        crudo = m.group(1)
        if '<' in crudo or '/' in crudo or '\n' in crudo:
            continue
        n = [0]

        def marcador(_):
            r = '{%d}' % n[0]
            n[0] += 1
            return r

        valor = limpiar(re.sub(r'\$\{[^}]*\}', marcador, crudo))
        fijo = re.sub(r'\{\d+\}', '', valor)
        if es_texto(fijo) and re.search(r'[a-záéíóúñ]{3}', fijo) and ' ' in valor:
            textos.add(valor)
    for regex in (CLAVES_TS, MAPA_TS):
        for m in regex.finditer(codigo):
            valor = limpiar(m.group(1).replace("\\'", "'"))
            if es_texto(valor) and re.search(r'[a-záéíóúñ]', valor) and '/' not in valor:
                textos.add(valor)
    return textos


def recolectar():
    por_carpeta = defaultdict(set)
    for raiz, _, archivos in os.walk(APP):
        for nombre in archivos:
            if nombre.endswith('.spec.ts'):
                continue
            ruta = os.path.join(raiz, nombre)
            rel = os.path.relpath(ruta, APP).replace('\\', '/')
            partes = rel.split('/')
            carpeta = partes[1] if partes[0] == 'features' and len(partes) > 2 else partes[0]
            contenido = open(ruta, encoding='utf-8').read()
            if nombre.endswith('.html'):
                por_carpeta[carpeta] |= textos_de_plantilla(contenido)
            elif nombre.endswith('.ts'):
                for m in re.finditer(r'template:\s*`(.*?)`', contenido, flags=re.S):
                    por_carpeta[carpeta] |= textos_de_plantilla(m.group(1))
                por_carpeta[carpeta] |= textos_de_ts(re.sub(r'template:\s*`.*?`', '', contenido, flags=re.S))
    return {c: t for c, t in por_carpeta.items() if t}


def main():
    diccionario = json.load(open(DICCIONARIO, encoding='utf-8')) if os.path.exists(DICCIONARIO) else {}
    traducidos = set(diccionario.get('textos', {})) | set(diccionario.get('patrones', {}))
    por_carpeta = recolectar()
    todos = set().union(*por_carpeta.values())
    if '--faltan' not in sys.argv:
        for carpeta in sorted(por_carpeta):
            textos = por_carpeta[carpeta]
            ok = len(textos & traducidos)
            print(f'{carpeta:28} {ok:5} de {len(textos):5}  ({100 * ok // max(1, len(textos))} %)')
        total_ok = len(todos & traducidos)
        print(f'{"TOTAL":28} {total_ok:5} de {len(todos):5}  ({100 * total_ok // max(1, len(todos))} %)')
        return
    i = sys.argv.index('--faltan')
    filtro = sys.argv[i + 1] if len(sys.argv) > i + 1 else None
    pendientes = sorted((por_carpeta.get(filtro, set()) if filtro else todos) - traducidos)
    print(json.dumps(pendientes, ensure_ascii=False, indent=0))


if __name__ == '__main__':
    main()

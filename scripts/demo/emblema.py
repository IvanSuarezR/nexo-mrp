"""Dibuja emblemas geométricos en PNG con la biblioteca estándar: el "logo" de cada empresa ficticia."""
import struct
import zlib

LADO = 192
MUESTRAS = ((-.25, -.25), (.25, -.25), (-.25, .25), (.25, .25))


def _rombo(x, y):
    distancia = abs(x) + abs(y)
    return 2 if distancia <= .42 else 1 if distancia <= .96 else 0


def _anillo(x, y):
    radio = (x * x + y * y) ** .5
    return 2 if radio <= .34 else 1 if .56 <= radio <= .96 else 0


def _hexagono(x, y):
    dentro = abs(y) <= .84 and abs(x) * .866 + abs(y) * .5 <= .84
    return (2 if abs(y) <= .2 and abs(x) <= .62 else 1) if dentro else 0


def _barras(x, y):
    if -.84 <= x <= -.34 and -.1 <= y <= .86:
        return 1
    if -.25 <= x <= .25 and -.86 <= y <= .86:
        return 2
    if .34 <= x <= .84 and -.46 <= y <= .86:
        return 1
    return 0


def _escudo(x, y):
    if y < -.82 or y > .94 or abs(x) > .78 or (y > .2 and abs(x) > .78 * (.94 - y) / .74):
        return 0
    return 2 if -.5 <= y <= -.1 or abs(x) <= .14 else 1


def _triangulo(x, y):
    if y > .8 or y < -.86 or abs(x) > (y + .86) * .56:
        return 0
    return 2 if y > .22 and abs(x) > (y + .86) * .18 - .02 and y < .52 else 1


def _cuadros(x, y):
    if not (abs(x) <= .86 and abs(y) <= .86) or abs(x) <= .05 or abs(y) <= .05:
        return 0
    return 2 if (x > 0) == (y > 0) else 1


FORMAS = {'rombo': _rombo, 'anillo': _anillo, 'hexagono': _hexagono, 'barras': _barras, 'escudo': _escudo,
          'triangulo': _triangulo, 'cuadros': _cuadros}


def emblema_png(forma, color_uno, color_dos):
    """PNG cuadrado con fondo transparente; los bordes se suavizan muestreando cuatro veces por píxel."""
    dibujar = FORMAS[forma]
    filas = bytearray()
    for fila in range(LADO):
        filas.append(0)
        for columna in range(LADO):
            cuenta = [0, 0, 0]
            for dx, dy in MUESTRAS:
                x = (columna + .5 + dx) / LADO * 2 - 1
                y = (fila + .5 + dy) / LADO * 2 - 1
                cuenta[dibujar(x, y)] += 1
            cubiertas = cuenta[1] + cuenta[2]
            if not cubiertas:
                filas += b'\x00\x00\x00\x00'
                continue
            mezcla = [(color_uno[i] * cuenta[1] + color_dos[i] * cuenta[2]) // cubiertas for i in range(3)]
            filas += bytes(mezcla + [255 * cubiertas // 4])

    def bloque(tipo, datos):
        return struct.pack('>I', len(datos)) + tipo + datos + struct.pack('>I', zlib.crc32(tipo + datos))

    cabecera = struct.pack('>IIBBBBB', LADO, LADO, 8, 6, 0, 0, 0)
    return b'\x89PNG\r\n\x1a\n' + bloque(b'IHDR', cabecera) + bloque(b'IDAT', zlib.compress(bytes(filas), 9)) + bloque(b'IEND', b'')

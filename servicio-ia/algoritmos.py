"""Algoritmos del servicio de IA de NexoMRP (Sprint 3: HU-34, HU-35 y HU-36).

Python puro, sin numpy: las series son cortas (semanas) y así la imagen queda chica y arranca rápido en Cloud Run.
El backend (Java) tiene una copia fiel de estas fórmulas para responder si el servicio no está: si cambias una, cambia
la otra (`backend/.../ia/AlgoritmosLocales.java`) y su prueba.
"""
from __future__ import annotations

import math
from dataclasses import dataclass
from statistics import mean, median, pstdev

# z de la normal estándar para el nivel de servicio de cada clase ABC (A más exigente).
Z_POR_CLASE = {'A': 2.05, 'B': 1.65, 'C': 1.28}
NIVEL_POR_CLASE = {'A': 98, 'B': 95, 'C': 90}


@dataclass
class Pronostico:
    valores: list[float]
    inferior: list[float]
    superior: list[float]
    metodo: str
    alfa: float | None
    beta: float | None
    error_medio: float | None


def _holt(serie: list[float], alfa: float, beta: float) -> tuple[float, float, float]:
    """Suavizado exponencial doble (Holt): devuelve nivel, tendencia y suma de errores al cuadrado a un paso."""
    nivel = serie[0]
    tendencia = serie[1] - serie[0] if len(serie) > 1 else 0.0
    sse = 0.0
    for valor in serie[1:]:
        previsto = nivel + tendencia
        sse += (valor - previsto) ** 2
        nuevo_nivel = alfa * valor + (1 - alfa) * (nivel + tendencia)
        tendencia = beta * (nuevo_nivel - nivel) + (1 - beta) * tendencia
        nivel = nuevo_nivel
    return nivel, tendencia, sse


def pronosticar(historial: list[float], semanas: int) -> Pronostico:
    """HU-34: pronóstico semanal. Con 6 o más semanas usa Holt con alfa y beta elegidos por el menor error; con menos,
    el promedio. Nunca da negativos. La banda es ±1,28 desviaciones del error (80 %)."""
    serie = [max(0.0, float(v)) for v in historial]
    semanas = max(1, min(int(semanas), 26))
    if not serie or sum(serie) == 0:
        ceros = [0.0] * semanas
        return Pronostico(ceros, ceros, ceros, 'SIN_HISTORIA', None, None, None)
    if len(serie) < 6:
        promedio = mean(serie)
        desvio = pstdev(serie) if len(serie) > 1 else promedio * 0.3
        valores = [round(promedio, 4)] * semanas
        return Pronostico(valores, [round(max(0.0, promedio - 1.28 * desvio), 4)] * semanas,
                          [round(promedio + 1.28 * desvio, 4)] * semanas, 'PROMEDIO', None, None, round(desvio, 4))
    mejor = None
    pasos = [i / 10 for i in range(1, 10)]
    for alfa in pasos:
        for beta in pasos:
            nivel, tendencia, sse = _holt(serie, alfa, beta)
            if mejor is None or sse < mejor[0]:
                mejor = (sse, alfa, beta, nivel, tendencia)
    sse, alfa, beta, nivel, tendencia = mejor
    desvio = math.sqrt(sse / max(1, len(serie) - 1))
    valores, inferior, superior = [], [], []
    for h in range(1, semanas + 1):
        punto = max(0.0, nivel + h * tendencia)
        margen = 1.28 * desvio * math.sqrt(h)
        valores.append(round(punto, 4))
        inferior.append(round(max(0.0, punto - margen), 4))
        superior.append(round(punto + margen, 4))
    return Pronostico(valores, inferior, superior, 'HOLT', alfa, beta, round(desvio, 4))


def _decimal(valor: float) -> str:
    """Un decimal con coma, como se lee en Bolivia: 10,5."""
    return f'{valor:.1f}'.replace('.', ',')


@dataclass
class Parametros:
    stock_seguridad: float
    punto_reorden: float
    lote_minimo: float
    demanda_semanal: float
    desvio_semanal: float
    nivel_servicio: int
    motivo: str


def sugerir_parametros(consumo_semanal: list[float], plazo_dias: int, clase_abc: str) -> Parametros | None:
    """HU-35: stock de seguridad = z · σ · √(plazo en semanas); punto de reorden = demanda media · plazo + stock de
    seguridad; lote mínimo = dos semanas de demanda. Sin consumo, no hay sugerencia."""
    serie = [max(0.0, float(v)) for v in consumo_semanal]
    if len(serie) < 4 or sum(serie) == 0:
        return None
    clase = clase_abc if clase_abc in Z_POR_CLASE else 'C'
    z = Z_POR_CLASE[clase]
    demanda = mean(serie)
    desvio = pstdev(serie)
    plazo = max(1.0, plazo_dias / 7.0)
    seguridad = math.ceil(z * desvio * math.sqrt(plazo))
    reorden = math.ceil(demanda * plazo + seguridad)
    lote = max(1, math.ceil(demanda * 2))
    motivo = (f'Consumo de {len(serie)} semanas: {_decimal(demanda)} por semana (desviación {_decimal(desvio)}). '
              f'Clase {clase}: nivel de servicio {NIVEL_POR_CLASE[clase]} %, plazo de {plazo_dias} días.')
    return Parametros(float(seguridad), float(reorden), float(lote), round(demanda, 4), round(desvio, 4),
                      NIVEL_POR_CLASE[clase], motivo)


@dataclass
class Anomalia:
    indice: int
    valor: float
    esperado: float
    puntaje: float
    tipo: str


def detectar_anomalias(serie: list[float], ultimas: int = 4, umbral: float = 3.5) -> list[Anomalia]:
    """HU-36: z robusto con la mediana y la desviación absoluta mediana (MAD) de la serie, sobre las últimas semanas.
    Un valor con |z| > 3,5 es anómalo (Iglewicz y Hoaglin). Con MAD cero, cuenta como anómalo lo que se aleja más del
    50 % de la mediana. Las semanas en cero antes del primer consumo no entran en la cuenta."""
    todos = [float(v) for v in serie]
    # Las semanas en cero antes del primer consumo no cuentan: el artículo todavía no se usaba.
    inicio = next((i for i, v in enumerate(todos) if v > 0), len(todos))
    datos = todos[inicio:]
    if len(datos) < 8:
        return []
    centro = median(datos)
    mad = median([abs(v - centro) for v in datos])
    resultado = []
    for i in range(max(inicio, len(todos) - ultimas), len(todos)):
        valor = todos[i]
        if mad == 0:
            if centro == 0 or abs(valor - centro) <= 0.5 * centro:
                continue
            puntaje = 99.0 if centro == 0 else abs(valor - centro) / centro * 10
        else:
            puntaje = 0.6745 * (valor - centro) / mad
            if abs(puntaje) <= umbral:
                continue
        resultado.append(Anomalia(i, valor, round(centro, 4), round(puntaje, 2), 'ALTO' if valor > centro else 'BAJO'))
    return resultado

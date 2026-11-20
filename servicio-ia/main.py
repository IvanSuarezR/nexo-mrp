"""Servicio de IA de NexoMRP (Sprint 3, HU-34 a HU-36): pronóstico, parámetros sugeridos y anomalías.

No guarda nada ni ve datos de personas: el backend le manda series de números ya agregadas por semana y él responde con
los cálculos. Despliegue: Cloud Run (`nexomrp-ia`, ver `.github/workflows/deploy-gcp.yml`); el backend lo llama con
`ANALITICA_URL`. Sin el servicio, el backend calcula lo mismo en Java.
"""
from __future__ import annotations

from fastapi import FastAPI
from pydantic import BaseModel, Field

import algoritmos

app = FastAPI(title='NexoMRP IA', version='1.0.0', docs_url=None, redoc_url=None)


class SerieEntrada(BaseModel):
    clave: str = Field(max_length=60)
    valores: list[float] = Field(max_length=260)


class PronosticoEntrada(BaseModel):
    series: list[SerieEntrada] = Field(max_length=500)
    semanas: int = Field(default=8, ge=1, le=26)


class ParametrosEntrada(BaseModel):
    clave: str = Field(max_length=60)
    consumo_semanal: list[float] = Field(max_length=260)
    plazo_dias: int = Field(ge=0, le=365)
    clase_abc: str = Field(default='C', max_length=1)


class AnomaliasEntrada(BaseModel):
    series: list[SerieEntrada] = Field(max_length=2000)
    ultimas: int = Field(default=4, ge=1, le=12)


@app.get('/salud')
def salud():
    return {'estado': 'ok', 'servicio': 'nexomrp-ia'}


@app.post('/pronostico')
def pronostico(entrada: PronosticoEntrada):
    respuesta = []
    for serie in entrada.series:
        p = algoritmos.pronosticar(serie.valores, entrada.semanas)
        respuesta.append({'clave': serie.clave, 'valores': p.valores, 'inferior': p.inferior, 'superior': p.superior,
                          'metodo': p.metodo, 'alfa': p.alfa, 'beta': p.beta, 'errorMedio': p.error_medio})
    return {'series': respuesta}


@app.post('/parametros')
def parametros(entradas: list[ParametrosEntrada]):
    respuesta = []
    for e in entradas[:2000]:
        p = algoritmos.sugerir_parametros(e.consumo_semanal, e.plazo_dias, e.clase_abc)
        if p is not None:
            respuesta.append({'clave': e.clave, 'stockSeguridad': p.stock_seguridad, 'puntoReorden': p.punto_reorden,
                              'loteMinimo': p.lote_minimo, 'demandaSemanal': p.demanda_semanal,
                              'desvioSemanal': p.desvio_semanal, 'nivelServicio': p.nivel_servicio, 'motivo': p.motivo})
    return {'sugerencias': respuesta}


@app.post('/anomalias')
def anomalias(entrada: AnomaliasEntrada):
    respuesta = []
    for serie in entrada.series:
        for a in algoritmos.detectar_anomalias(serie.valores, entrada.ultimas):
            respuesta.append({'clave': serie.clave, 'indice': a.indice, 'valor': a.valor, 'esperado': a.esperado,
                              'puntaje': a.puntaje, 'tipo': a.tipo})
    return {'anomalias': respuesta}

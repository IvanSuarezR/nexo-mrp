"""Pruebas del servicio de IA. Las mismas cifras las comprueba `AlgoritmosLocalesTest` en el backend.

Desde `servicio-ia/`: python -m unittest -v
"""
import unittest

import algoritmos


class Pronostico(unittest.TestCase):
    def test_tendencia_creciente_se_proyecta_hacia_arriba(self):
        historial = [10, 12, 14, 16, 18, 20, 22, 24]
        p = algoritmos.pronosticar(historial, 3)
        self.assertEqual(p.metodo, 'HOLT')
        self.assertTrue(p.valores[0] > 24 and p.valores[2] > p.valores[0])
        self.assertTrue(all(i <= v <= s for i, v, s in zip(p.inferior, p.valores, p.superior)))

    def test_pocas_semanas_usan_el_promedio(self):
        p = algoritmos.pronosticar([10, 20, 30], 2)
        self.assertEqual((p.metodo, p.valores), ('PROMEDIO', [20.0, 20.0]))

    def test_sin_historia_da_cero_y_nunca_negativo(self):
        self.assertEqual(algoritmos.pronosticar([], 2).metodo, 'SIN_HISTORIA')
        caida = algoritmos.pronosticar([50, 40, 30, 20, 10, 5, 2, 1], 6)
        self.assertTrue(all(v >= 0 for v in caida.valores + caida.inferior))


class Parametros(unittest.TestCase):
    def test_formula_con_la_clase_abc(self):
        p = algoritmos.sugerir_parametros([10, 12, 8, 10, 14, 6, 10, 10], 14, 'A')
        # media 10, desviación 2,2361, plazo 2 semanas, z 2,05: SS = ceil(2,05 · 2,2361 · √2) = 7; ROP = 20 + 7 = 27.
        self.assertEqual((p.stock_seguridad, p.punto_reorden, p.lote_minimo, p.nivel_servicio), (7.0, 27.0, 20.0, 98))
        self.assertIn('10,0 por semana', p.motivo)

    def test_sin_consumo_no_hay_sugerencia(self):
        self.assertIsNone(algoritmos.sugerir_parametros([0, 0, 0, 0], 7, 'B'))
        self.assertIsNone(algoritmos.sugerir_parametros([5, 5], 7, 'B'))


class Anomalias(unittest.TestCase):
    def test_un_pico_en_las_ultimas_semanas_es_anomalo(self):
        serie = [10, 11, 9, 10, 12, 10, 11, 9, 10, 60]
        hallazgos = algoritmos.detectar_anomalias(serie)
        self.assertEqual(len(hallazgos), 1)
        self.assertEqual((hallazgos[0].indice, hallazgos[0].tipo), (9, 'ALTO'))

    def test_las_semanas_antes_del_primer_consumo_no_cuentan(self):
        serie = [0] * 14 + [10, 11, 10, 11, 10, 11, 10, 11, 10, 11, 10, 60]
        hallazgos = algoritmos.detectar_anomalias(serie)
        self.assertEqual([(a.indice, a.tipo) for a in hallazgos], [(25, 'ALTO')])

    def test_la_variacion_normal_no_es_anomala(self):
        self.assertEqual(algoritmos.detectar_anomalias([10, 11, 9, 10, 12, 10, 11, 9, 10, 12]), [])


if __name__ == '__main__':
    unittest.main()

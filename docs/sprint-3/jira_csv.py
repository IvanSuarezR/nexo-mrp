"""Genera jira-sprint-3.csv: historias del Sprint 3 con sus subtareas, para el importador CSV de Jira.

Uso: python docs/sprint-3/jira_csv.py
El reparto y las tareas son los de README.md; si cambian allí, cámbialos aquí y vuelve a generar.
"""
import csv
import pathlib

SPRINT = 'Sprint 3'
PRIORIDAD = {'Alta': 'High', 'Media': 'Medium', 'Baja': 'Low'}

# (HU, título, descripción, módulo, prioridad, PHU, responsable, tareas)
HISTORIAS = [
    ('HU-30', 'Generación de órdenes de producción',
     'Como jefe de producción, quiero convertir las órdenes planificadas de producción en órdenes de trabajo para iniciar la fabricación.',
     'Modulo-6-Produccion', 'Alta', 5, 'Suarez Rosales Ivan Joel',
     ['Sp3-01 Modelo y migración orden_produccion',
      'Sp3-02 Convertir órdenes planificadas de producción en órdenes de producción',
      'Sp3-03 Pantalla Órdenes de producción']),
    ('HU-31', 'Liberación de órdenes de producción',
     'Como jefe de producción, quiero liberar una orden verificando la disponibilidad de los materiales para no iniciar una fabricación que se detendrá por falta de insumos.',
     'Modulo-6-Produccion', 'Alta', 5, 'Suarez Rosales Ivan Joel',
     ['Sp3-04 Verificar existencias de cada componente según la BOM vigente',
      'Sp3-05 Liberar la orden o mostrar qué falta']),
    ('HU-32', 'Cierre de orden con consumo automático',
     'Como jefe de producción, quiero cerrar una orden de producción descontando automáticamente los materiales consumidos e ingresando el producto terminado al inventario.',
     'Modulo-6-Produccion', 'Alta', 8, 'Suarez Rosales Ivan Joel',
     ['Sp3-06 Salida de componentes y entrada del terminado en una sola transacción',
      'Sp3-07 Cierre parcial y anulación',
      'Sp3-08 Kárdex con el origen del movimiento']),
    ('HU-26', 'Generación de órdenes de compra',
     'Como comprador, quiero convertir las órdenes planificadas de compra en órdenes de compra reales, agrupadas por proveedor, para formalizar la adquisición.',
     'Modulo-5-Compras', 'Alta', 8, 'Martinez Bonilla Daniel Efrain',
     ['Sp3-09 Modelo y migración orden_compra y sus líneas',
      'Sp3-10 Convertir órdenes planificadas agrupadas por proveedor, con su precio',
      'Sp3-11 Pantalla Órdenes de compra',
      'Sp3-12 PDF de la orden de compra']),
    ('HU-28', 'Flujo de aprobación de compras',
     'Como gerente, quiero aprobar o rechazar las órdenes de compra antes de su emisión para controlar el uso de los recursos de la empresa.',
     'Modulo-5-Compras', 'Media', 5, 'Martinez Bonilla Daniel Efrain',
     ['Sp3-13 Estados borrador, por aprobar, aprobada y rechazada, con motivo',
      'Sp3-14 Permiso de aprobador y alerta']),
    ('REQ-5', 'Idioma de la interfaz (requisito 5)',
     'Como usuario, quiero usar el sistema en español o en inglés. Hoy están traducidos unos 104 de 740 textos.',
     'Sprint-Especial', 'Media', 3, 'Martinez Bonilla Daniel Efrain',
     ['Sp3-15 Traducir al inglés los textos que faltan, empezando por los módulos de este sprint']),
    ('HU-27', 'Recepción de órdenes de compra',
     'Como almacenero, quiero registrar la recepción de una orden de compra para que el inventario disponible se actualice automáticamente.',
     'Modulo-5-Compras', 'Alta', 5, 'Huarachi Layme Eva Maribel',
     ['Sp3-16 Recepción total o parcial que crea la entrada al almacén',
      'Sp3-17 Estado de la orden según lo recibido']),
    ('HU-29', 'Evaluación de proveedores',
     'Como comprador, quiero evaluar a los proveedores por su cumplimiento de fechas y cantidades para tomar mejores decisiones de abastecimiento.',
     'Modulo-5-Compras', 'Baja', 3, 'Huarachi Layme Eva Maribel',
     ['Sp3-18 Puntaje por cumplimiento de fecha y cantidad en la ficha del proveedor']),
    ('HU-14', 'Trazabilidad por lotes y vencimientos',
     'Como almacenero, quiero registrar el lote y la fecha de vencimiento de los materiales perecederos para evitar pérdidas por caducidad.',
     'Modulo-2-Inventarios', 'Media', 5, 'Huarachi Layme Eva Maribel',
     ['Sp3-19 Lote y vencimiento en entradas y saldos',
      'Sp3-20 Salida por el lote que vence primero',
      'Sp3-21 Alerta de vencimiento']),
    ('HU-15', 'Inventario físico y conciliación',
     'Como almacenero, quiero ejecutar inventarios físicos y conciliar las diferencias encontradas para asegurar la exactitud del inventario.',
     'Modulo-2-Inventarios', 'Media', 5, 'Huarachi Layme Eva Maribel',
     ['Sp3-22 Toma de inventario por almacén',
      'Sp3-23 Diferencias y ajuste aprobado']),
    ('HU-09', 'Versionado de listas de materiales',
     'Como planificador, quiero versionar las listas de materiales con fechas de vigencia para mantener el histórico de los cambios de ingeniería.',
     'Modulo-1-BOM', 'Media', 5, 'Hidalgo Bruno Rodrigo Alberto',
     ['Sp3-24 Versión de la BOM con fechas de vigencia',
      'Sp3-25 El MRP y la producción usan la versión vigente']),
    ('HU-33', 'Registro de consumo real y mermas',
     'Como operador de planta, quiero registrar el consumo real de materiales de una orden para que el sistema calcule la merma frente al consumo teórico.',
     'Modulo-6-Produccion', 'Media', 5, 'Hidalgo Bruno Rodrigo Alberto',
     ['Sp3-26 Registrar el consumo real de una orden de producción',
      'Sp3-27 Reporte de merma real contra la teórica']),
    ('HU-39', 'Tablero de indicadores (KPIs)',
     'Como gerente, quiero visualizar un tablero con indicadores de rotación de inventario, nivel de servicio y cumplimiento de proveedores para evaluar el desempeño del abastecimiento.',
     'Modulo-9-Reportes', 'Media', 5, 'Hidalgo Bruno Rodrigo Alberto',
     ['Sp3-28 Rotación de inventario, nivel de servicio y cumplimiento de proveedores en el Tablero BI']),
    ('REQ-4', 'Librería de Python para análisis de datos (requisito 4)',
     'Como analista, quiero una librería de Python que lea los reportes del sistema para analizarlos. Está hecha en la rama claude/wonderful-liskov-32697f, sin integrar.',
     'Sprint-Especial', 'Media', 2, 'Hidalgo Bruno Rodrigo Alberto',
     ['Sp3-29 Integrar scripts/analitica/ y que use la última corrida oficial']),
    ('HU-45', 'App móvil: recepción de compras',
     'Como almacenero, quiero confirmar la recepción de una orden de compra desde el celular para actualizar el inventario en el momento de la descarga.',
     'Modulo-12-App-movil', 'Alta', 3, 'Pizarro Limpias Carlos',
     ['Sp3-30 Recibir una orden de compra desde el celular escaneando el artículo']),
    ('HU-46', 'App móvil: notificaciones push',
     'Como planificador, quiero recibir notificaciones push de quiebres de stock y excepciones del MRP para enterarme, aunque no esté en el sistema.',
     'Modulo-12-App-movil', 'Media', 5, 'Pizarro Limpias Carlos',
     ['Sp3-31 Firebase Cloud Messaging en la app y en el backend',
      'Sp3-32 Enviar quiebres y excepciones del MRP']),
    ('HU-35', 'Recomendación de parámetros con IA',
     'Como planificador, quiero recibir recomendaciones automáticas de stock de seguridad y tamaño de lote basadas en el historial de consumo para optimizar el inventario.',
     'Modulo-8-IA', 'Media', 5, 'Pizarro Limpias Carlos',
     ['Sp3-33 Stock de seguridad y lote sugeridos con el historial de consumo, usando el servicio de Python',
      'Sp3-34 Aceptar o descartar la sugerencia']),
    ('HU-24', 'Simulación de escenarios',
     'Como planificador, quiero simular escenarios alternativos de plan maestro sin afectar el plan vigente para evaluar el impacto de un cambio antes de aplicarlo.',
     'Modulo-4-MRP', 'Baja', 5, 'Pizarro Limpias Carlos',
     ['Sp3-35 Comparar una simulación con la corrida oficial: órdenes, faltantes y costo']),
    ('HU-34', 'Pronóstico de demanda con IA',
     'Como jefe de producción, quiero que el sistema pronostique la demanda de cada producto mediante inteligencia artificial para apoyar la elaboración del plan maestro.',
     'Modulo-8-IA', 'Alta', 8, 'Yavita Cardozo Jose Daniel',
     ['Sp3-36 Servicio de Python (FastAPI) desplegado en Cloud Run',
      'Sp3-37 Pronóstico por producto y semana con el historial de pedidos',
      'Sp3-38 Llevar el pronóstico al MPS como propuesta']),
    ('HU-36', 'Detección de anomalías con IA',
     'Como planificador, quiero que el sistema detecte anomalías en los consumos y en los tiempos de entrega de proveedores para actuar antes de que afecten la producción.',
     'Modulo-8-IA', 'Media', 5, 'Yavita Cardozo Jose Daniel',
     ['Sp3-39 Consumos y plazos de proveedores fuera de lo normal, como alerta']),
]

CIERRE = ('Al terminar: pruebas, capítulo del manual, tema del asistente y documento en docs/sprint-3/. '
          'Ver docs/sprint-3/README.md.')

salida = pathlib.Path(__file__).with_name('jira-sprint-3.csv')
with salida.open('w', encoding='utf-8', newline='') as archivo:
    escritor = csv.writer(archivo)
    escritor.writerow(['Issue Id', 'Parent Id', 'Issue Type', 'Summary', 'Description', 'Priority',
                       'Story Points', 'Assignee', 'Sprint', 'Labels'])
    numero = 0
    for hu, titulo, descripcion, modulo, prioridad, puntos, responsable, tareas in HISTORIAS:
        numero += 1
        padre = numero
        escritor.writerow([padre, '', 'Story', f'{hu} {titulo}', f'{descripcion}\n\n{CIERRE}',
                           PRIORIDAD[prioridad], puntos, responsable, SPRINT, modulo])
        for tarea in tareas:
            numero += 1
            escritor.writerow([numero, padre, 'Sub-task', tarea, '', PRIORIDAD[prioridad], '',
                               responsable, '', modulo])
print(f'{salida.name}: {len(HISTORIAS)} historias, {numero - len(HISTORIAS)} subtareas, '
      f'{sum(h[5] for h in HISTORIAS)} PHU')

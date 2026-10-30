# Especificación Técnica y Guía de Integración Frontend: HU-19, HU-20, HU-38 y HU-40

> **Destinatario:** Equipo de Desarrollo Frontend & Backend  
> **Proyecto:** NexoMRP - Sistema de Planificación de Recursos de Manufactura  
> **Módulos:** Módulo 4 (Motor de Cálculo MRP) & Módulo 9 (Reportes, Indicadores y Tableros)  
> **Estado Base de Datos:** Migraciones Flyway `V11` y `V12` aplicadas y validadas con soporte Multi-Tenant (`id_empresa`).

---

## 1. Resumen Ejecutivo del Alcance Asignado

| Historia de Usuario | Módulo Funcional | Prioridad | Propósito Principal |
| :--- | :--- | :--- | :--- |
| **HU-19** | Módulo 4: Motor MRP | **Alta** | Ejecución del cálculo MRP regenerativo multinivel con time-phasing y netting exacto. |
| **HU-20** | Módulo 4: Motor MRP | **Alta** | Políticas de dimensionamiento de lote (`LOTE_A_LOTE`, `CANTIDAD_FIJA` con mínimo/múltiplo, `POQ`). |
| **HU-38** | Módulo 9: Reportes | **Alta** | Consulta preventiva de inventario proyectado semanal y detección de faltantes críticos (quiebres de stock). |
| **HU-40** | Módulo 9: Reportes | **Alta** | Exportación binaria de reportes a hojas de cálculo Excel (`.xlsx`) y documentos PDF (`.pdf`). |

---

## 2. HU-19: Ejecución del Cálculo MRP (Motor Determinista Regenerativo)

### 2.1 Fundamento Teórico y Concepto de Negocio
El **Material Requirements Planning (MRP II / APICS)** es el motor central del sistema. Su objetivo es responder de forma determinista y sin ambigüedades a cuatro preguntas clave:
1. **¿Qué** artículos se necesitan pedir o fabricar?
2. **¿Cuánto** se necesita de cada uno?
3. **¿Cuándo** se deben recibir para no detener la producción?
4. **¿Cuándo** se deben liberar (emitir la orden) considerando el tiempo de entrega (*lead time*)?

Bajo la modalidad **Regenerativa (Regenerative MRP)**, el sistema recalcula desde cero todo el horizonte temporal cada vez que se ejecuta la corrida, tomando el estado actual del inventario físico y la demanda vigente, reemplazando las sugerencias obsoletas.

---

### 2.2 Insumos del Motor de Cálculo
El motor toma automáticamente las siguientes fuentes de datos para el inquilino autenticado (`id_empresa`):

1. **Horizonte de Planificación:** Obtenido de `parametro_sistema` (por defecto **12 semanas**).
2. **Plan Maestro de Producción (MPS):** Tabla `plan_maestro_produccion`, que provee la demanda independiente de productos terminados por semana.
3. **Lista de Materiales Multinivel (BOM):** Tablas `bom` y `bom_detalle`, que definen la estructura arbórea de ensamble, la cantidad requerida de componentes y el porcentaje de **merma** (`merma` %).
4. **Código de Nivel Inferior (`low_level_code`):** En la tabla `articulo`.
   * `0` = Producto Terminado
   * `1` = Subensamble intermedio
   * `2+` = Materia prima o componente base
   * **Regla de oro APICS:** Se procesan los artículos ordenados estrictamente por `low_level_code ASC`. Ningún componente hijo se calcula hasta que todos sus padres hayan cerrado su cálculo y emitido sus liberaciones hacia abajo.
5. **Inventario Físico Actual:** Tabla `stock`, saldo inicial disponible al inicio del periodo 1 ($IP_0$).
6. **Parámetros de Planificación del Artículo:** Tabla `parametro_planificacion` (Stock de Seguridad $SS$, Lead Time $LT$ y Política de Lote).

---

### 2.3 Fórmulas Matemáticas y Algoritmo Paso a Paso

Para cada artículo en orden `low_level_code ASC`, el motor evalúa semana por semana ($t = 1 \dots H$):

#### Paso 1: Necesidad Bruta del Periodo ($NB_t$)
* Para artículos de **Nivel 0** (Producto Terminado): Proviene del MPS:
  $$NB_t = \text{MPS.cantidad\_mps\_final}_t$$
* Para artículos de **Nivel $> 0$** (Componentes/Materias Primas): Se acumula de la explosión de liberaciones de sus artículos padres calculados previamente:
  $$NB_{c, t} = \sum_{\text{padres } p} \left[ LOP_{p, t} \times \text{cant\_bom}_{p \rightarrow c} \times \left(1 + \frac{\text{merma}_{p \rightarrow c}}{100}\right) \right]$$

#### Paso 2: Recepciones Programadas ($RP_t$)
* Cantidades de compras o producciones abiertas comprometidas que llegan en la semana $t$. Por defecto $0.00$ si no hay recepciones confirmadas.

#### Paso 3: Inventario Proyectado Disponible Previo ($Disp_t$)
* Es el saldo que se tiene disponible antes de cubrir la demanda de la semana:
  $$Disp_t = IP_{t-1} + RP_t$$
  *(Para la semana $t = 1$, $IP_{t-1} = IP_0 = \text{stock físico disponible actual}$).*

#### Paso 4: Necesidad Neta ($NN_t$) — Fórmula Oficial
* El déficit se calcula sumando el Stock de Seguridad ($SS$) a la demanda y descontando el inventario disponible:
  $$\text{Déficit}_t = NB_t + SS - Disp_t$$
  $$NN_t = \max(0, \text{Déficit}_t)$$
  * Si $Disp_t \ge NB_t + SS \implies NN_t = 0$ (el inventario disponible cubre la demanda y mantiene el colchón de seguridad intacto).

#### Paso 5: Recepción de Órdenes Planificadas ($ROP_t$ o $Q_t$)
* Si $NN_t > 0$, se genera una orden con cantidad $Q_t$ dimensionada según la política de la **HU-20**.
* Si $NN_t = 0 \implies Q_t = 0$.

#### Paso 6: Balance del Inventario Proyectado Final de la Semana ($IP_t$)
* El stock remanente al final del periodo se actualiza con la orden recibida:
  $$IP_t = Disp_t + Q_t - NB_t = IP_{t-1} + RP_t + Q_t - NB_t$$

#### Paso 7: Desfase Temporal (Lead Time Offsetting) y Liberación de Órdenes ($LOP$)
* Para que la orden llegue en la semana requerida $t$, debe emitirse con anticipación según su tiempo de entrega en días ($LT$):
  $$\text{Fecha Liberación} = \text{Fecha Requerida} - LT \text{ (días)}$$
* La cantidad $Q_t$ se ubica en la semana $t_{lib}$ donde cae la Fecha de Liberación, formando la fila $LOP_{t_{lib}}$.
* Si $\text{Fecha Liberación} < \text{Fecha Actual}$ (requerimiento con tiempo vencido), el sistema marca la orden con advertencia de excepción por retraso de lead time.

---

### 2.4 La Matriz MRP Estándar (Las 6 Filas Semanales)
Para cada artículo, el sistema persiste en `mrp_matriz_periodo` exactamente las 6 métricas estándar:

| Fila Matriz MRP | Descripción Técnica |
| :--- | :--- |
| **1. Necesidades Brutas (NB)** | Demanda total del artículo en la semana (del MPS o por explosión de componentes). |
| **2. Recepciones Programadas (RP)** | Entradas de pedidos previos que ingresarán en esa semana. |
| **3. Inventario Proyectado (IP)** | Balance de existencias estimado al final de la semana ($IP_t$). |
| **4. Necesidades Netas (NN)** | Faltante real que se debe cubrir tras agotar stock disponible y respetar el SS. |
| **5. Recepción Órdenes Planificadas (ROP)** | Cantidad dimensionada que debe ingresar al almacén en esa semana ($Q_t$). |
| **6. Liberación Órdenes Planificadas (LOP)** | Cantidad y momento en que se debe emitir la orden anticipándose por el lead time. |

---

## 3. HU-20: Políticas de Dimensionamiento de Lote

Al detectar una Necesidad Neta ($NN_t > 0$), el motor aplica la política configurada en `parametro_planificacion.politica_lote`:

### 3.1 Política: Lote a Lote (`LOTE_A_LOTE` / Lot-for-Lot)
* **Regla:** Se ordena exactamente lo que se necesita, minimizando costos de almacenamiento.
* **Fórmula:**
  $$Q_t = NN_t$$
* **Uso típico:** Productos terminados de alto valor, artículos perecederos o fabricación bajo pedido (MTO).

### 3.2 Política: Cantidad Fija con Mínimo y Múltiplo (`CANTIDAD_FIJA`)
* **Parámetros configurables:**
  * `lote_minimo` ($L_{min} > 0$): Cantidad mínima aceptada por el proveedor o por la capacidad del lote de producción.
  * `lote_multiplo` ($L_{mult} > 0$): Tamaño del paquete, tarima, bulto o múltiplos de empacado.
* **Fórmulas de dimensionamiento:**
  1. Base con mínimo:
     $$Q_{\text{base}} = \max(NN_t, L_{min})$$
  2. Redondeo superior al múltiplo exacto:
     $$Q_t = \left\lceil \frac{Q_{\text{base}}}{L_{mult}} \right\rceil \times L_{mult}$$
* **Ejemplos prácticos:**
  * Caso A: $NN = 15$, $L_{min} = 50$, $L_{mult} = 25 \implies Q_{\text{base}} = 50 \implies Q_t = 50$. (El exceso de $35$ unidades queda como saldo positivo en $IP_t$).
  * Caso B: $NN = 60$, $L_{min} = 50$, $L_{mult} = 25 \implies Q_{\text{base}} = 60 \implies \lceil 60/25 \rceil \times 25 = 3 \times 25 \implies Q_t = 75$.

### 3.3 Política: Period Order Quantity (`POQ`)
* **Regla:** Consolida las necesidades netas de un número fijo $P$ de periodos consecutivos en una sola orden de liberación.

---

## 4. HU-38: Reporte de Inventario Proyectado y Faltantes Críticos

### 4.1 Inventario Proyectado Semanal
* **Objetivo:** Grilla multidimensional para visualizar la evolución temporal de existencias de todos los artículos para una corrida dada.
* **Datos mostrados por fila:**
  * Código, descripción, unidad de medida, clasificación ABC, stock actual.
  * Valor de $IP_t$ para cada semana ($W_1, W_2, \dots, W_{12}$).
* **Semáforo visual preventivo recomendado para el Frontend:**
  * 🟢 **Verde (Saludable):** $IP_t > SS$
  * 🟡 **Amarillo (Zona de Seguridad):** $0 \le IP_t \le SS$ (se está consumiendo el colchón de seguridad).
  * 🔴 **Rojo (Quiebre / Stockout):** $IP_t < 0$ (déficit desatendido o faltante no cubierto).

### 4.2 Tablero de Faltantes Críticos (Stockout Detection)
* **Objetivo:** Filtrar exclusivamente los artículos que enfrentan peligro inminente de quiebre de stock.
* **Condición de filtrado:** Se detectan periodos donde $IP_t < 0$ o $IP_t < SS$.
* **Campos clave del reporte:**
  * `articuloId`, `codigo`, `descripcion`, `stockActual`, `stockSeguridad`.
  * `semanaQuiebre`: Número de semana del primer quiebre detectado.
  * `fechaEstimadaQuiebre`: Fecha inicio de esa semana.
  * `cantidadFaltante`: Magnitud del déficit ($|IP_t|$ o $SS - IP_t$).
  * `tipoAccion`: `EMITIR_ORDEN_COMPRA` o `EMITIR_ORDEN_PRODUCCION` según el origen del artículo.

---

## 5. HU-40: Exportación de Reportes a Excel (.xlsx) y PDF (.pdf)

### 5.1 Especificación Técnica
* **Librerías Backend:** Apache POI (`poi-ooxml`) para libros Excel y OpenPDF para generación de documentos PDF vectoriales y tabulares.
* **Nombres de archivo estándar:** Formato con timestamp ISO:
  * `Inventario_Proyectado_Corrida_{id}_{timestamp}.xlsx`
  * `Faltantes_Criticos_Corrida_{id}_{timestamp}.pdf`
* **Cabeceras HTTP de respuesta:**
  * `Content-Disposition: attachment; filename="..."`
  * Para Excel: `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`
  * Para PDF: `application/pdf`

---

## 6. Catálogo de Endpoints de la API REST

Todos los endpoints están protegidos con autenticación JWT y roles/permisos granulares. Requieren la cabecera:  
`Authorization: Bearer <token_jwt>`

---

### 6.1 Motor de Cálculo MRP (HU-19 y HU-20)

#### 1. Ejecutar Cálculo MRP Regenerativo
* **Método:** `POST`
* **Ruta:** `/api/mrp/ejecutar`
* **Permiso requerido:** `PERMISO_MRP_EJECUTAR`
* **Body Request (JSON):**
  ```json
  {
    "codigo": "MRP-2026-W42-01",
    "tipo": "OFICIAL",
    "observaciones": "Corrida semanal oficial correspondiente a la semana 42"
  }
  ```
  *(Nota: Si `codigo` viene vacío o nulo, el backend autogenera uno como `MRP-YYYYMMDD-HHMMSS`).*
* **Response 200 OK (JSON):**
  ```json
  {
    "id": 1,
    "empresaId": 1,
    "codigo": "MRP-2026-W42-01",
    "fechaEjecucion": "2026-10-14T05:30:00Z",
    "tipo": "OFICIAL",
    "estado": "COMPLETADA",
    "observaciones": "Corrida semanal oficial correspondiente a la semana 42",
    "totalArticulosProcesados": 12,
    "totalOrdenesGeneradas": 8
  }
  ```

#### 2. Listar Historial de Corridas
* **Método:** `GET`
* **Ruta:** `/api/mrp/corridas`
* **Permiso requerido:** `PERMISO_MRP_CONSULTAR`
* **Response 200 OK (JSON Array):**
  ```json
  [
    {
      "id": 1,
      "empresaId": 1,
      "codigo": "MRP-2026-W42-01",
      "fechaEjecucion": "2026-10-14T05:30:00Z",
      "tipo": "OFICIAL",
      "estado": "COMPLETADA",
      "observaciones": "Corrida semanal oficial"
    }
  ]
  ```

#### 3. Obtener Detalle de una Corrida
* **Método:** `GET`
* **Ruta:** `/api/mrp/corridas/{id}`
* **Permiso requerido:** `PERMISO_MRP_CONSULTAR`

#### 4. Consultar Matriz Semanal de la Corrida (Grilla de 6 Filas)
* **Método:** `GET`
* **Ruta:** `/api/mrp/corridas/{id}/matriz?articuloId=5`
* **Query Params:** `articuloId` (opcional: si se omite, retorna la matriz de todos los artículos).
* **Permiso requerido:** `PERMISO_MRP_CONSULTAR`
* **Response 200 OK (JSON Array):**
  ```json
  [
    {
      "id": 101,
      "corridaId": 1,
      "articuloId": 5,
      "articuloCodigo": "PT-001",
      "articuloDescripcion": "Mesa Industrial de Madera 1.80m",
      "unidadMedida": "PZA",
      "periodoSemana": 42,
      "anio": 2026,
      "necesidadesBrutas": 100.0000,
      "recepcionesProgramadas": 0.0000,
      "inventarioProyectado": 25.0000,
      "necesidadesNetas": 85.0000,
      "recepcionOrdenesPlanificadas": 100.0000,
      "liberacionOrdenes": 100.0000
    }
  ]
  ```

#### 5. Listar Órdenes Planificadas de la Corrida
* **Método:** `GET`
* **Ruta:** `/api/mrp/corridas/{id}/ordenes?tipo=COMPRA`
* **Query Params:** `tipo` (`COMPRA` | `PRODUCCION`), `estado` (`PLANIFICADA` | `LIBERADA` | `CANCELADA`).
* **Permiso requerido:** `PERMISO_MRP_CONSULTAR`
* **Response 200 OK (JSON Array):**
  ```json
  [
    {
      "id": 1,
      "corridaId": 1,
      "articuloId": 12,
      "articuloCodigo": "MP-MAD-01",
      "articuloDescripcion": "Tablón de Roble 2x4 3m",
      "tipoOrden": "COMPRA",
      "cantidad": 250.0000,
      "fechaRequerida": "2026-10-21",
      "fechaLiberacion": "2026-10-14",
      "semanaPeriodo": 43,
      "estado": "PLANIFICADA"
    }
  ]
  ```

---

### 6.2 Reportes y Exportación (HU-38 y HU-40)

#### 6. Consultar Inventario Proyectado Consolidado
* **Método:** `GET`
* **Ruta:** `/api/reportes/inventario-proyectado?corridaId=1`
* **Permiso requerido:** `PERMISO_REPORTES_CONSULTAR`
* **Response 200 OK (JSON):**
  ```json
  {
    "corridaId": 1,
    "codigoCorrida": "MRP-2026-W42-01",
    "fechaEjecucion": "2026-10-14T05:30:00Z",
    "items": [
      {
        "articuloId": 5,
        "codigo": "PT-001",
        "descripcion": "Mesa Industrial de Madera 1.80m",
        "unidad": "PZA",
        "stockActual": 40.0000,
        "stockSeguridad": 15.0000,
        "periodos": [
          { "semana": 42, "inventarioProyectado": 25.0000, "alerta": "NORMAL" },
          { "semana": 43, "inventarioProyectado": 10.0000, "alerta": "SEGURIDAD" },
          { "semana": 44, "inventarioProyectado": -15.0000, "alerta": "QUIEBRE" }
        ]
      }
    ]
  }
  ```

#### 7. Consultar Faltantes Críticos (Quiebres de Stock)
* **Método:** `GET`
* **Ruta:** `/api/reportes/faltantes-criticos?corridaId=1`
* **Permiso requerido:** `PERMISO_REPORTES_CONSULTAR`
* **Response 200 OK (JSON Array):**
  ```json
  [
    {
      "articuloId": 5,
      "codigo": "PT-001",
      "descripcion": "Mesa Industrial de Madera 1.80m",
      "unidad": "PZA",
      "stockActual": 40.0000,
      "stockSeguridad": 15.0000,
      "semanaPrimerQuiebre": 44,
      "fechaEstimada": "2026-10-28",
      "cantidadFaltante": 15.0000,
      "tipoAccionRecomendada": "PRODUCCION"
    }
  ]
  ```

#### 8. Descargar Exportación (Excel o PDF)
* **Método:** `GET`
* **Ruta Inventario Proyectado:** `/api/reportes/inventario-proyectado/export?corridaId=1&formato=xlsx`
* **Ruta Faltantes Críticos:** `/api/reportes/faltantes-criticos/export?corridaId=1&formato=pdf`
* **Query Params:**
  * `corridaId` (requerido): ID de la corrida a exportar.
  * `formato` (requerido): `xlsx` para Microsoft Excel o `pdf` para Adobe PDF.
* **Permiso requerido:** `PERMISO_REPORTES_EXPORTAR`
* **Respuesta:** Stream binario con archivo adjunto descargable.

---

## 7. Guía de Implementación para el Desarrollador Frontend

### 7.1 Arquitectura de Vistas Recomendada

```
/mrp
 ├── /corridas                -> Historial de corridas + Botón "Nueva Ejecución"
 ├── /corridas/:id/matriz     -> Grilla interactiva de la Matriz MRP por artículo
 └── /corridas/:id/ordenes    -> Listado y filtro de Órdenes Planificadas (Compra/Prod)

/reportes
 ├── /inventario-proyectado   -> Matriz temporal de stock con semáforo preventivo + Botón Export
 └── /faltantes-criticos      -> Tablero de alertas de quiebre + Botón Export
```

### 7.2 Cómo Dibujar la Grilla de la Matriz MRP (HU-19)
En la pantalla `/mrp/corridas/:id/matriz`:
1. Colocar un selector/autocomplete de artículo arriba.
2. Al seleccionar un artículo, la tabla muestra exactamente las **6 filas estándar** en el eje vertical y las semanas ($W_1, W_2, \dots, W_{12}$) en el eje horizontal:
   * **Fila 1:** Necesidades Brutas (NB)
   * **Fila 2:** Recepciones Programadas (RP)
   * **Fila 3:** Inventario Proyectado (IP) *(Colorear el fondo de la celda según semáforo)*
   * **Fila 4:** Necesidades Netas (NN) *(Destacar en negrita si es $> 0$)*
   * **Fila 5:** Recepción Órdenes Planificadas (ROP)
   * **Fila 6:** Liberación Órdenes Planificadas (LOP)

### 7.3 Snippet TypeScript para Descarga de Archivos Binarios (HU-40)

Para descargar el Excel o PDF sin romper la interfaz:

```typescript
export function descargarReporte(url: string, token: string, defaultFileName: string) {
  fetch(url, {
    method: 'GET',
    headers: {
      'Authorization': `Bearer ${token}`
    }
  })
  .then(response => {
    if (!response.ok) throw new Error('Error al generar el reporte');
    
    // Intentar extraer el filename del header Content-Disposition
    const disposition = response.headers.get('Content-Disposition');
    let filename = defaultFileName;
    if (disposition && disposition.indexOf('filename=') !== -1) {
      const match = disposition.match(/filename="?([^"]+)"?/);
      if (match && match[1]) filename = match[1];
    }
    
    return response.blob().then(blob => ({ blob, filename }));
  })
  .then(({ blob, filename }) => {
    const downloadUrl = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = downloadUrl;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    window.URL.revokeObjectURL(downloadUrl);
    document.body.removeChild(a);
  })
  .catch(error => {
    console.error('Fallo en la descarga:', error);
  });
}
```

---

## 8. Checklist de Validación para Pruebas

- [x] **Flyway V11 y V12:** Tablas y permisos creados físicamente en PostgreSQL local.
- [x] **Tenant Context:** `TenantInterceptor` y `TenantContext` enlazados en Spring Boot con fallback a tenant 1.
- [ ] **HU-19 Cálculo Regenerativo:** Endpoint `/api/mrp/ejecutar` procesa artículos en orden topológico `low_level_code ASC`.
- [ ] **HU-20 Políticas de Lote:** Validación de `LOTE_A_LOTE` ($Q=NN$) y `CANTIDAD_FIJA` con múltiplo superior exacto.
- [ ] **HU-19 Lead Time Offsetting:** Cálculo de `fecha_liberacion = fecha_requerida - lead_time`.
- [ ] **HU-38 Reporte Preventivo:** Listado de stock proyectado con banderas de alerta y tabla de faltantes.
- [ ] **HU-40 Exportación:** Archivos `.xlsx` y `.pdf` generados con cabeceras de descarga válidas.

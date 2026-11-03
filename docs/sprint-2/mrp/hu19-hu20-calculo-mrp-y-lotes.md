# Especificación y Documentación Técnica: HU-19 y HU-20

> **Proyecto:** NexoMRP - Sistema de Planificación de Recursos de Manufactura  
> **Módulo:** Módulo 4: Motor de Cálculo MRP Determinista  
> **Historias de Usuario:**  
> • **HU-19:** Ejecución del Cálculo MRP Regenerativo Multinivel con Time-Phasing y Netting APICS.  
> • **HU-20:** Políticas de Dimensionamiento de Lote (`LOTE_A_LOTE`, `CANTIDAD_FIJA` con mínimo/múltiplo, `POQ`).  
> **Estado de Pruebas:** 46/46 pruebas de integración automatizadas en verde (`BUILD SUCCESS`).  
> **Compatibilidad:** Multi-Tenant SaaS (`id_empresa`) con aislamiento y seguridad RBAC por JWT.

---

## 1. Catálogo Completo de Endpoints de la API REST

Todos los endpoints requieren autenticación mediante JSON Web Token (JWT) a través de la cabecera:  
`Authorization: Bearer <token_jwt>`  
Adicionalmente, soportan la cabecera opcional para selección explícita de inquilino:  
`X-Tenant-Id: <id_empresa>` (por defecto `1` para el tenant de prueba).

---

### 1.1 `POST /api/mrp/ejecutar`
Ejecuta de manera determinista y regenerativa el cálculo MRP completo para el horizonte configurado (12 semanas por defecto), generando la matriz semanal de 6 filas, las órdenes planificadas sugeridas y los mensajes de excepción por retraso de lead time.

* **Método:** `POST`
* **Ruta:** `/api/mrp/ejecutar`
* **Permiso requerido:** `PERMISO_MRP_EJECUTAR`
* **Headers:**
  ```http
  Authorization: Bearer <token_jwt>
  Content-Type: application/json
  ```
* **Request Body (JSON):** *(Opcional; si se envía vacío `{}` o nulo, el sistema autogenera el código y asume tipo `OFICIAL`).*
  ```json
  {
    "codigo": "MRP-2026-W42-01",
    "tipo": "OFICIAL",
    "observaciones": "Corrida semanal oficial correspondiente a la semana 42"
  }
  ```
  *Valores permitidos para `tipo`:* `OFICIAL`, `SIMULACION`.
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
* **Códigos de Error:**
  * `401 Unauthorized`: Token ausente o expirado.
  * `403 Forbidden`: El usuario no posee la autoridad `PERMISO_MRP_EJECUTAR`.

---

### 1.2 `GET /api/mrp/corridas`
Retorna el historial completo de corridas MRP ejecutadas para la empresa autenticada, ordenadas cronológicamente de forma descendente.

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
      "observaciones": "Corrida semanal oficial",
      "totalArticulosProcesados": 0,
      "totalOrdenesGeneradas": 8
    }
  ]
  ```

---

### 1.3 `GET /api/mrp/corridas/{id}`
Obtiene el detalle y metadatos de una corrida específica mediante su identificador único.

* **Método:** `GET`
* **Ruta:** `/api/mrp/corridas/{id}`
* **Permiso requerido:** `PERMISO_MRP_CONSULTAR`
* **Path Variables:** `id` (Long, obligatorio).
* **Response 200 OK (JSON):** Objeto `MrpCorridaResponse`.
* **Códigos de Error:** `404 Not Found` si la corrida no existe o no pertenece a la empresa.

---

### 1.4 `GET /api/mrp/corridas/{id}/matriz`
Retorna la matriz estándar APICS de 6 filas semanales para los artículos procesados en la corrida. Un artículo fantasma no tiene filas (ver [3.3](#33-artículos-fantasma-origen--fantasma)).

* **Método:** `GET`
* **Ruta:** `/api/mrp/corridas/{id}/matriz`
* **Permiso requerido:** `PERMISO_MRP_CONSULTAR`
* **Query Parameters:**
  * `articuloId` *(Opcional, Long)*: Filtra exclusivamente la matriz para un artículo específico (por ejemplo, `?articuloId=5`). Si se omite, retorna la matriz de todos los artículos de la corrida.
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
      "necesidadesNetas": 75.0000,
      "recepcionOrdenesPlanificadas": 75.0000,
      "liberacionOrdenes": 75.0000
    }
  ]
  ```

---

### 1.5 `GET /api/mrp/corridas/{id}/ordenes`
Retorna las órdenes planificadas generadas por el motor MRP (de producción o compra) con posibilidad de filtrado dinámico.

* **Método:** `GET`
* **Ruta:** `/api/mrp/corridas/{id}/ordenes`
* **Permiso requerido:** `PERMISO_MRP_CONSULTAR`
* **Query Parameters:**
  * `tipo` *(Opcional, String)*: `PRODUCCION` o `COMPRA`.
  * `estado` *(Opcional, String)*: `PLANIFICADA`, `LIBERADA`, `CANCELADA`.
* **Response 200 OK (JSON Array):**
  ```json
  [
    {
      "id": 501,
      "corridaId": 1,
      "articuloId": 5,
      "articuloCodigo": "PT-001",
      "articuloDescripcion": "Mesa Industrial de Madera 1.80m",
      "tipoOrden": "PRODUCCION",
      "cantidad": 75.0000,
      "fechaRequerida": "2026-10-19",
      "fechaLiberacion": "2026-10-12",
      "semanaPeriodo": 42,
      "estado": "PLANIFICADA"
    }
  ]
  ```

---

### 1.6 `GET /api/mrp/corridas/{id}/excepciones`
Retorna las alertas o advertencias detectadas durante el cálculo, principalmente requerimientos cuyo *Lead Time* vence antes de la fecha actual.

* **Método:** `GET`
* **Ruta:** `/api/mrp/corridas/{id}/excepciones`
* **Permiso requerido:** `PERMISO_MRP_CONSULTAR`
* **Response 200 OK (JSON Array):**
  ```json
  [
    {
      "id": 1,
      "corridaId": 1,
      "articuloId": 5,
      "articuloCodigo": "PT-001",
      "tipoExcepcion": "LEAD_TIME_VENCIDO",
      "descripcion": "El requerimiento para el artículo PT-001 en la semana 42 requiere liberación el 2026-10-05, fecha vencida respecto a hoy.",
      "fechaGeneracion": "2026-10-14T05:30:00Z",
      "resuelto": false
    }
  ]
  ```

---

### 1.7 `GET /api/articulos/{id}/parametros-planificacion` (HU-20)
Consulta los parámetros de planificación y política de dimensionamiento de lote de un artículo.

* **Método:** `GET`
* **Ruta:** `/api/articulos/{id}/parametros-planificacion`
* **Permiso requerido:** `PERMISO_ARTICULOS_CONSULTAR`
* **Response 200 OK (JSON):**
  ```json
  {
    "id": 1,
    "idArticulo": 5,
    "codigoArticulo": "PT-001",
    "descripcionArticulo": "Mesa Industrial de Madera 1.80m",
    "stockSeguridad": 10.0000,
    "puntoReorden": 25.0000,
    "loteMinimo": 50.0000,
    "loteMultiplo": 25.0000,
    "politicaLote": "POQ",
    "periodosPoq": 3
  }
  ```

---

### 1.8 `PUT /api/articulos/{id}/parametros-planificacion` (HU-20)
Actualiza los parámetros de inventario y la política de lote del artículo, incluyendo el parámetro `periodosPoq` incorporado en la migración `V13`.

* **Método:** `PUT`
* **Ruta:** `/api/articulos/{id}/parametros-planificacion`
* **Permiso requerido:** `PERMISO_ARTICULOS_EDITAR`
* **Request Body (JSON):**
  ```json
  {
    "stockSeguridad": 15.0,
    "puntoReorden": 25.0,
    "loteMinimo": 100.0,
    "loteMultiplo": 50.0,
    "politicaLote": "POQ",
    "periodosPoq": 4
  }
  ```
* **Validaciones Bean Validation:**
  * `stockSeguridad`: `@NotNull`, `@DecimalMin("0.0")`
  * `puntoReorden`: `@NotNull`, `@DecimalMin("0.0")`, debe ser $\ge$ `stockSeguridad`.
  * `loteMinimo`: `@NotNull`, `@DecimalMin("0.0001")`
  * `loteMultiplo`: `@NotNull`, `@DecimalMin("0.0001")`
  * `politicaLote`: `@NotNull` (`LOTE_A_LOTE`, `CANTIDAD_FIJA`, `POQ`)
  * `periodosPoq`: `@Min(1)`

---

## 2. Mapa y Estructura de Archivos del Proyecto

```
nexo-mrp/
├── backend/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/bo/edu/uagrm/nexomrp/
│   │   │   │   ├── catalog/
│   │   │   │   │   ├── CatalogController.java              # Controlador REST para Artículos y Parámetros
│   │   │   │   │   ├── CatalogDtos.java                    # DTOs y Request/Response de Planificación
│   │   │   │   │   ├── CatalogService.java                 # Lógica de actualización y persistencia de Parámetros
│   │   │   │   │   ├── ParametroPlanificacion.java         # Entidad JPA: mapea tabla parametro_planificacion
│   │   │   │   │   ├── ParametroPlanificacionRepository.java # Repositorio JPA
│   │   │   │   │   └── PoliticaLote.java                   # Enum: LOTE_A_LOTE, CANTIDAD_FIJA, POQ
│   │   │   │   ├── mrp/
│   │   │   │   │   ├── EstadoCorrida.java                  # Enum: EN_PROCESO, COMPLETADA, FALLIDA
│   │   │   │   │   ├── EstadoOrdenMrp.java                 # Enum: PLANIFICADA, LIBERADA, CANCELADA
│   │   │   │   │   ├── MensajeExcepcionMrp.java            # Entidad JPA: excepciones y alertas de corrida
│   │   │   │   │   ├── MensajeExcepcionMrpRepository.java  # Repositorio JPA de excepciones
│   │   │   │   │   ├── MrpController.java                  # Controlador REST con los 6 endpoints del motor MRP
│   │   │   │   │   ├── MrpCorrida.java                     # Entidad JPA: cabecera de la corrida MRP
│   │   │   │   │   ├── MrpCorridaRepository.java           # Repositorio JPA de corridas
│   │   │   │   │   ├── MrpDtos.java                        # DTOs de Request y Response para el motor MRP
│   │   │   │   │   ├── MrpMatrizPeriodo.java               # Entidad JPA: las 6 métricas APICS semanales
│   │   │   │   │   ├── MrpMatrizPeriodoRepository.java     # Repositorio JPA de la matriz con JOIN FETCH
│   │   │   │   │   ├── MrpPegging.java                     # Entidad JPA: rastreo ascendente padre-hijo
│   │   │   │   │   ├── MrpService.java                     # Motor de cálculo determinista regenerativo
│   │   │   │   │   ├── OrdenPlanificadaMrp.java            # Entidad JPA: órdenes de compra y producción
│   │   │   │   │   ├── OrdenPlanificadaMrpRepository.java  # Repositorio JPA de órdenes planificadas
│   │   │   │   │   ├── PlanMaestroProduccion.java          # Entidad JPA: demanda independiente del MPS
│   │   │   │   │   ├── PlanMaestroProduccionRepository.java# Repositorio JPA del MPS
│   │   │   │   │   ├── TipoCorrida.java                    # Enum: OFICIAL, SIMULACION
│   │   │   │   │   └── TipoOrdenMrp.java                   # Enum: COMPRA, PRODUCCION
│   │   │   │   └── config/tenant/
│   │   │   │       ├── TenantContext.java                  # ThreadLocal con el ID de empresa autenticado
│   │   │   │       ├── TenantInterceptor.java              # Interceptor HTTP para resolver inquilino
│   │   │   │       └── WebMvcTenantConfig.java             # Registro de interceptores WebMvc
│   │   │   └── resources/db/migration/
│   │   │       ├── V11__sprint2_5_saas.sql                 # Tablas SaaS y tablas base MRP
│   │   │       ├── V12__add_mrp_reportes_permisos.sql      # Permisos RBAC para MRP y Reportes
│   │   │       └── V13__add_parametro_planificacion_poq.sql# Columna periodos_poq para HU-20
│   │   └── test/java/bo/edu/uagrm/nexomrp/mrp/
│   │       ├── MrpIntegrationTest.java                     # Pruebas integradas de HU-19 (flujo y seguridad)
│   │       └── MrpPoliticaLoteIntegrationTest.java         # Pruebas integradas de HU-20 (políticas de lote)
│   └── pom.xml                                             # Dependencias y configuración Java 25 / Spring Boot 4
├── db2.5.txt                                               # Script maestro de base de datos consolidado
└── feedback.md                                             # Especificación técnica funcional de los sprints
```

---

## 3. Detalle por Archivo: Código, Contenido y Responsabilidad

### 3.1 Controladores (`*Controller.java`)

#### [`MrpController.java`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/mrp/MrpController.java)
* **Anotaciones:** `@RestController`, `@RequestMapping("/api/mrp")`.
* **Seguridad:** Utiliza `@PreAuthorize` evaluando autoridades individuales:
  * `PERMISO_MRP_EJECUTAR`: en el método `ejecutar(...)`.
  * `PERMISO_MRP_CONSULTAR`: en `listarCorridas()`, `obtenerCorrida(id)`, `obtenerMatriz(id, articuloId)`, `obtenerOrdenes(id, tipo, estado)` y `obtenerExcepciones(id)`.
* **Inyección:** Depende de [`MrpService`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/mrp/MrpService.java) vía inyección por constructor.

#### [`CatalogController.java`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/catalog/CatalogController.java)
* **Endpoints de Planificación:**
  * `GET /api/articulos/{id}/parametros-planificacion`: Retorna los parámetros de lote y stock de seguridad.
  * `PUT /api/articulos/{id}/parametros-planificacion`: Recibe el DTO validado con `@Valid` y actualiza la política de lote y los periodos POQ.

---

### 3.2 Lógica de Negocio y Servicios (`*Service.java`)

#### [`MrpService.java`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/mrp/MrpService.java)
Contiene la implementación algorítmica completa del motor determinista APICS.

1. **Resolución de Inquilino:**
   Obtiene el tenant desde `TenantContext.getTenantId()`, garantizando aislamiento de datos.
2. **Definición del Horizonte:**
   Consulta `ParametroSistema` para obtener `horizonteSemanas` (12 por defecto). Construye un arreglo de objetos `PeriodoSemanal` con año, número de semana ISO y fecha inicio (lunes).
3. **Ordenamiento Topológico Multinivel:**
   ```java
   articulos.sort(Comparator.comparing(Articulo::getLowLevelCode).thenComparing(Articulo::getId));
   ```
   Garantiza que ningún artículo hijo o materia prima se procese antes de que todos sus artículos padres hayan cerrado su cálculo y emitido sus liberaciones ($LOP$).
4. **Cálculo de las 6 Filas APICS por Artículo y Periodo:**
   * **Necesidades Brutas ($NB_t$):**
     * Si `lowLevelCode == 0`: Toma la demanda independiente del MPS ([`PlanMaestroProduccion`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/mrp/PlanMaestroProduccion.java)).
     * Si `lowLevelCode > 0`: Toma la suma acumulada de las liberaciones ($LOP$) de sus ensambles padres multiplicadas por el factor BOM y merma.
   * **Recepciones Programadas ($RP_t$):** Entradas programadas confirmadas (por defecto `0.00`).
   * **Inventario Proyectado Disponible ($Disp_t$):**
     $$Disp_t = IP_{t-1} + RP_t \quad (IP_0 = \text{stock físico disponible actual})$$
   * **Necesidad Neta ($NN_t$):**
     $$\text{Déficit}_t = NB_t + SS - Disp_t$$
     $$NN_t = \max(0, \text{Déficit}_t)$$
   * **Recepción de Órdenes Planificadas ($ROP_t$ o $Q_t$):**
     Calculado según la política configurada mediante la función privada `dimensionarLote(...)`.
   * **Inventario Proyectado Final ($IP_t$):**
     $$IP_t = Disp_t + Q_t - NB_t$$
   * **Desfase Temporal (*Lead Time Offsetting*) y Liberación ($LOP$):**
     $$\text{Fecha Liberación} = \text{Fecha Requerida} - LT \text{ (días)}$$
     Determina la semana en la que cae la liberación. Si la fecha calculada es anterior al día actual, persiste una excepción de tipo `LEAD_TIME_VENCIDO`.
5. **Explosión de Materiales hacia abajo (BOM Explosion):**
   Para artículos con lista de materiales activa ([`Bom`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/bom/Bom.java)):
   $$\text{factorMerma} = 1 + \left(\frac{\text{merma}}{100}\right)$$
   $$NB_{componente, t} += LOP_{padre, t} \times \text{cantBom} \times \text{factorMerma}$$
6. **Persistencia Transaccional:**
   Almacena en bloque (`saveAll`): matriz completa, órdenes planificadas y mensajes de excepción, actualizando el estado de la corrida a `COMPLETADA`.

### 3.3 Artículos fantasma (`origen = FANTASMA`)

Un fantasma (por ejemplo, un juego de herrajes) agrupa componentes dentro de la estructura: no se fabrica ni se compra por separado y no tiene stock. El motor no lo planifica, y su necesidad bruta (las liberaciones de su padre, o el MPS si está en el nivel 0) pasa en el **mismo período** a sus componentes:

$$NB_{componente, t} \mathrel{+}= NB_{fantasma, t} \times \text{cantBom} \times \text{factorMerma}$$

No se aplican su stock, su stock de seguridad, su política de lote ni su lead time, aunque los tenga cargados. Un fantasma dentro de otro funciona igual: el orden por `low_level_code` procesa primero al de arriba.

| Qué | Con un fantasma | Por qué |
| :--- | :--- | :--- |
| Órdenes planificadas | Ninguna | No se compra ni se fabrica. Antes salía una orden de `COMPRA`, porque todo lo que no era `FABRICADO` se compraba. |
| Excepciones | Ninguna por plazo | Sin orden ni plazo propio no hay `LEAD_TIME_VENCIDO`. El único caso con excepción está abajo. |
| Matriz (`mrp_matriz_periodo`) | **No aparece** | Ver la decisión abajo. |
| `totalArticulosProcesados` | No lo cuenta | `POST /ejecutar` y `GET /corridas` cuentan los artículos con filas en la matriz. |
| Pegging | Sin filas propias; sus componentes cuelgan del producto que lo usa | Ver [hu23-pegging.md](hu23-pegging.md#3-cómo-se-calcula). |

**Por qué no está en la matriz.** De sus seis filas solo tendría sentido la necesidad bruta: no tiene inventario, necesidad neta ni orden. Y la matriz alimenta los reportes: con el inventario en cero, `ReportService` lo marcaría en alerta `SEGURIDAD` todas las semanas (`0 ≤ SS`), lo listaría como faltante con acción `COMPRA` si tuviera stock de seguridad cargado, y el consolidado del BI sumaría una necesidad bruta que no corresponde a nada que se compre o se fabrique. La necesidad de cada componente ya incluye la del fantasma, y el pegging explica de qué producto viene.

**Fantasma sin estructura activa.** Si no tiene un BOM `ACTIVO` (por ejemplo, quedó en borrador), su necesidad no llega a ningún componente. Para no perderla en silencio, la corrida deja **una** excepción `FANTASMA_SIN_ESTRUCTURA` con el total del horizonte (solo si tiene necesidad), que llega como alerta igual que las demás. Es el único caso en que un fantasma deja una excepción.

Las corridas anteriores a este cambio conservan las órdenes, las excepciones y las filas que generaron sus fantasmas; el comportamiento nuevo se ve desde la siguiente corrida.

**Comprobado con los datos de demostración (03/11/2026, PostgreSQL 18 y `scripts/poblar-produccion.py`).** Muebles Chiquitanos tiene 85 artículos, dos de ellos fantasma (`SE-KIT-001` y `SE-KIT-002`). La corrida oficial cuenta 83 artículos, con 581 órdenes y 89 excepciones, y ningún juego aparece en las órdenes, las excepciones, la matriz, el pegging ni los reportes de inventario proyectado y faltantes. Al recalcular desde los BOM y las liberaciones la necesidad bruta de los 56 componentes que no son producto terminado, las 672 celdas (12 semanas) coinciden con la matriz; 7594,52 unidades llegan a través de los juegos. Con el BOM de `SE-KIT-002` en borrador, una simulación deja una sola excepción `FANTASMA_SIN_ESTRUCTURA` y ninguna orden del juego.

---

## 4. Algoritmos de Dimensionamiento de Lote (HU-20)

El método `dimensionarLote(...)` en [`MrpService.java:420-455`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/mrp/MrpService.java#L420-L455) implementa las tres políticas:

### 4.1 `LOTE_A_LOTE` (Lot-for-Lot)
* **Lógica:** Genera un pedido con la cantidad exacta requerida.
* **Fórmula:**
  $$Q_t = NN_t$$
* **Comportamiento:** Minimiza inventarios remanentes en almacén.

### 4.2 `CANTIDAD_FIJA` (Mínimo y Múltiplo)
* **Lógica:** Respeta la restricción de compra mínima del proveedor o tamaño mínimo de lote de fabricación ($L_{min}$) y redondea al múltiplo de empaque superior ($L_{mult}$).
* **Fórmulas:**
  $$Q_{base} = \max(NN_t, L_{min})$$
  $$Q_t = \left\lceil \frac{Q_{base}}{L_{mult}} \right\rceil \times L_{mult}$$
* **Casos validados con pruebas unitarias:**
  * **Caso A ($NN=15, L_{min}=50, L_{mult}=25$):**  
    $Q_{base} = 50 \implies Q_t = 50$. Remanente en $IP_t = 35$, el cual cubre la demanda de la semana siguiente sin generar orden adicional.
  * **Caso B ($NN=60, L_{min}=50, L_{mult}=25$):**  
    $Q_{base} = 60 \implies \lceil 60/25 \rceil \times 25 = 3 \times 25 = 75$. Remanente en $IP_t = 15$.

### 4.3 `POQ` (Period Order Quantity)
* **Lógica:** Agrupa las demandas netas de un número fijo de periodos consecutivos ($P = periodosPoq$) en una sola orden emitida en el periodo de necesidad inicial $t$.
* **Fórmula:**
  $$Q_t = NN_t + \sum_{k=t+1}^{\min(t + P - 1, H - 1)} \max(0, NB_k - RP_k)$$
* **Comportamiento:**
  * En la semana $t$ se emite la orden consolidada.
  * En las semanas $t+1 \dots t+P-1$ el $ROP$ es `0.00` y el inventario proyectado $IP$ va descendiendo a medida que se consume el lote recibido.
  * Reduce costos de emisión de órdenes y fletes.

---

## 5. Entidades y Esquema de Base de Datos

### Entidades Creadas / Modificadas:
1. [`MrpCorrida`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/mrp/MrpCorrida.java): Registro maestro de cada corrida regenerativa (`codigo`, `tipo`, `estado`, `fechaEjecucion`, `id_empresa`).
2. [`MrpMatrizPeriodo`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/mrp/MrpMatrizPeriodo.java): Persiste las 6 métricas estándar APICS (`necesidades_brutas`, `recepciones_programadas`, `inventario_proyectado`, `necesidades_netas`, `recepcion_ordenes_planificadas`, `liberacion_ordenes`) por corrida, artículo y semana.
3. [`OrdenPlanificadaMrp`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/mrp/OrdenPlanificadaMrp.java): Órdenes sugeridas con cantidad, fecha requerida, fecha de liberación y tipo (`PRODUCCION` o `COMPRA`).
4. [`MensajeExcepcionMrp`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/mrp/MensajeExcepcionMrp.java): Notificaciones de advertencia como `LEAD_TIME_VENCIDO`.
5. [`MrpPegging`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/mrp/MrpPegging.java): Mapeo relacional entre órdenes planificadas de componentes y sus requerimientos de nivel superior.
6. [`PlanMaestroProduccion`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/mrp/PlanMaestroProduccion.java): Almacena la demanda independiente por semana/año para artículos Nivel 0.
7. [`ParametroPlanificacion`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/catalog/ParametroPlanificacion.java): Extendido con el campo `periodosPoq` (Migración `V13`).

---

## 6. Cobertura de Pruebas Automatizadas

Las pruebas se ejecutan de manera reproducible con Maven sobre H2 en memoria:

| Clase de Prueba | Pruebas | Casos Verificados |
| :--- | :---: | :--- |
| [`MrpIntegrationTest.java`](../../../backend/src/test/java/bo/edu/uagrm/nexomrp/mrp/MrpIntegrationTest.java) | 7 | • **Flujo Determinista Multinivel:** Nivel 0 (PT Mesa) $\to$ Explosión BOM $25 \times 4 = 100$ hacia Nivel 1 (MP Tabla), cálculo neto $30+5-10=25$, generación de orden de `PRODUCCION` para mesa y orden de `COMPRA` para tabla, consulta de matriz 12 semanas.<br>• **Pegging:** cadena pedido $\to$ PT $\to$ componente.<br>• **Artículos fantasma:** producto con un fantasma que tiene plazo, stock, stock de seguridad y lote (ninguno influye): sin orden, excepción ni matriz para el fantasma, necesidad $10 \times 2 \times 1{,}05 \times 3 \times 1{,}10 = 69{,}3$ en la misma semana en el componente y pegging hasta el pedido y el producto; fantasma dentro de otro fantasma; fantasma en el plan maestro; fantasma sin BOM activo (`FANTASMA_SIN_ESTRUCTURA`).<br>• **Seguridad RBAC:** 401 Unauthorized sin token; 403 Forbidden para usuarios sin permisos `PERMISO_MRP_EJECUTAR` o `PERMISO_MRP_CONSULTAR`. |
| [`MrpPoliticaLoteIntegrationTest.java`](../../../backend/src/test/java/bo/edu/uagrm/nexomrp/mrp/MrpPoliticaLoteIntegrationTest.java) | 4 | • **Caso A:** `CANTIDAD_FIJA` con $NN=15, L_{min}=50, L_{mult}=25 \implies Q=50, IP=35$.<br>• **Caso B:** `CANTIDAD_FIJA` con $NN=60, L_{min}=50, L_{mult}=25 \implies Q=75, IP=15$.<br>• **Caso C:** `POQ` con $P=3$ semanas, consolidación de 10+20+15 = 45 en una sola orden de liberación.<br>• **Configuración REST:** Endpoint `PUT` y `GET` para actualizar parámetros de planificación con `periodosPoq`. |
| **Suite Completa del Backend** | **40** | **40 exitosas / 0 fallos / 0 errores** (Auth, Expiración JWT, Sprint 1, Catálogo, Inventario, MRP). |

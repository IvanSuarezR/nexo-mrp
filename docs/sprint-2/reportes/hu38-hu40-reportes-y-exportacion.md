# Especificación y Documentación Técnica: HU-38 y HU-40

> **Proyecto:** NexoMRP - Sistema de Planificación de Recursos de Manufactura  
> **Módulo:** Módulo 9: Reportes, Indicadores y Tableros  
> **Historias de Usuario:**  
> • **HU-38:** Consulta de Inventario Proyectado Semanal y Tablero de Faltantes Críticos (Quiebres de Stock).  
> • **HU-40:** Exportación Binaria de Reportes a Hojas de Cálculo Excel (`.xlsx`) y Documentos Vectoriales PDF (`.pdf`).  
> **Estado de Pruebas:** 46/46 pruebas de integración automatizadas en verde (`BUILD SUCCESS`).  
> **Compatibilidad:** Multi-Tenant SaaS (`id_empresa`) con aislamiento y seguridad RBAC por JWT.

---

## 1. Catálogo Completo de Endpoints REST

Todos los endpoints requieren autenticación mediante JWT a través de la cabecera:  
`Authorization: Bearer <token_jwt>`  
Adicionalmente, soportan la cabecera opcional para selección explícita de inquilino:  
`X-Tenant-Id: <id_empresa>` (por defecto `1`).

---

### 1.1 `GET /api/reportes/inventario-proyectado`
Consulta la grilla multidimensional de evolución temporal de existencias semana a semana para todos los artículos planificados.

* **Método:** `GET`
* **Ruta:** `/api/reportes/inventario-proyectado`
* **Permiso requerido:** `PERMISO_REPORTES_CONSULTAR`
* **Query Parameters (Opcionales con Mejoras Incorporadas):**
  * `corridaId` *(Long)*: ID de la corrida a consultar. **Mejora:** Si se omite o es nulo, el backend resuelve automáticamente la **última corrida completada** de la empresa.
  * `clasificacionAbc` *(String)*: Filtro por categoría ABC (`A`, `B`, `C`).
  * `origen` *(String)*: Filtro por origen (`FABRICADO`, `COMPRADO`).
  * `page` *(Integer)*: Número de página para paginación (base 0).
  * `size` *(Integer)*: Cantidad de artículos por página.
* **Response 200 OK (JSON):**
  ```json
  {
    "corridaId": 1,
    "codigoCorrida": "MRP-2026-W42-01",
    "fechaEjecucion": "2026-10-14T05:30:00Z",
    "totalArticulos": 12,
    "paginaActual": 0,
    "totalPaginas": 2,
    "items": [
      {
        "articuloId": 5,
        "codigo": "PT-001",
        "descripcion": "Mesa Industrial de Madera 1.80m",
        "unidad": "PZA",
        "clasificacionAbc": "A",
        "stockActual": 40.0000,
        "stockSeguridad": 15.0000,
        "periodos": [
          { "semana": 42, "anio": 2026, "fechaInicio": "2026-10-12", "inventarioProyectado": 25.0000, "alerta": "NORMAL" },
          { "semana": 43, "anio": 2026, "fechaInicio": "2026-10-19", "inventarioProyectado": 10.0000, "alerta": "SEGURIDAD" },
          { "semana": 44, "anio": 2026, "fechaInicio": "2026-10-26", "inventarioProyectado": -15.0000, "alerta": "QUIEBRE" }
        ]
      }
    ]
  }
  ```
* **Lógica del Semáforo Preventivo:**
  * 🟢 **`NORMAL`:** $IP_t > SS$ (Existencias suficientes).
  * 🟡 **`SEGURIDAD`:** $0 \le IP_t \le SS$ (Consumiendo colchón de seguridad).
  * 🔴 **`QUIEBRE`:** $IP_t < 0$ (Riesgo inminente de parada de línea o stockout).

---

### 1.2 `GET /api/reportes/faltantes-criticos`
Filtra exclusivamente los artículos en peligro inminente de quiebre o desabastecimiento, ordenados por semana del primer quiebre y magnitud del déficit.

El inventario proyectado de la corrida ya incluye las órdenes planificadas, que lo dejan justo en el
stock de seguridad. Por eso `cantidadFaltante` es lo que faltaría **sin** esas órdenes: el mayor
entre la necesidad neta de la semana y lo que el proyectado queda por debajo del stock de seguridad
(o, en un quiebre, `|IP| + SS`). Un artículo entra en la lista en la primera semana en alerta con
faltante mayor que cero; si solo toca el stock de seguridad sin necesidad neta, no falta nada y no
aparece.

* **Método:** `GET`
* **Ruta:** `/api/reportes/faltantes-criticos`
* **Permiso requerido:** `PERMISO_REPORTES_CONSULTAR`
* **Query Parameters:**
  * `corridaId` *(Long, Opcional)*: Resuelve la última completada si se omite.
  * `clasificacionAbc` *(String, Opcional)*: `A`, `B`, `C`.
  * `origen` *(String, Opcional)*: `FABRICADO`, `COMPRADO`.
  * `page`, `size` *(Integer, Opcionales)*: Para paginación de lista.
* **Response 200 OK (JSON Array):**
  ```json
  [
    {
      "articuloId": 5,
      "codigo": "PT-001",
      "descripcion": "Mesa Industrial de Madera 1.80m",
      "unidad": "PZA",
      "clasificacionAbc": "A",
      "stockActual": 40.0000,
      "stockSeguridad": 15.0000,
      "semanaPrimerQuiebre": 44,
      "fechaEstimada": "2026-10-26",
      "cantidadFaltante": 30.0000,
      "tipoAccionRecomendada": "PRODUCCION"
    }
  ]
  ```
  *(Nota: `tipoAccionRecomendada` es `PRODUCCION` para artículos `FABRICADO` y `COMPRA` para materias primas `COMPRADO`).*

---

### 1.3 `GET /api/reportes/inventario-proyectado/export`
Genera y descarga el archivo binario del Inventario Proyectado en formato Microsoft Excel (`.xlsx`) o Adobe PDF (`.pdf`).

* **Método:** `GET`
* **Ruta:** `/api/reportes/inventario-proyectado/export?corridaId=1&formato=xlsx`
* **Permiso requerido:** `PERMISO_REPORTES_EXPORTAR`
* **Query Parameters:**
  * `corridaId` *(Long, Opcional)*
  * `formato` *(String, Opcional, por defecto `xlsx`)*: `xlsx` o `pdf`.
  * `clasificacionAbc`, `origen` *(String, Opcionales)*
* **Headers de Respuesta:**
  * `Content-Disposition: attachment; filename="Inventario_Proyectado_Corrida_1_20261014_103000.xlsx"`
  * `Content-Type`: `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet` (para Excel) o `application/pdf` (para PDF).
* **Características de Formato:**
  * **Excel (`.xlsx`):** Cabeceras en azul corporativo (`#1E3A8A`), formato numérico `#,##0.00`, colores de semáforo condicionales suaves (`#DCFCE7` verde, `#FEF9C3` amarillo, `#FEE2E2` rojo) y auto-ajuste de ancho de columnas.
  * **PDF (`.pdf`):** Orientación **Landscape (Horizontal A4)** para desplegar con nitidez las 12 semanas, cabeceras estructuradas y celdas coloreadas.

---

### 1.4 `GET /api/reportes/faltantes-criticos/export`
Genera y descarga el tablero de Faltantes Críticos en formato Adobe PDF (`.pdf`) o Microsoft Excel (`.xlsx`).

* **Método:** `GET`
* **Ruta:** `/api/reportes/faltantes-criticos/export?corridaId=1&formato=pdf`
* **Permiso requerido:** `PERMISO_REPORTES_EXPORTAR`
* **Query Parameters:**
  * `corridaId` *(Long, Opcional)*
  * `formato` *(String, Opcional, por defecto `pdf`)*: `pdf` o `xlsx`.
* **Headers de Respuesta:**
  * `Content-Disposition: attachment; filename="Faltantes_Criticos_Corrida_1_20261014_103000.pdf"`
  * `Content-Type`: `application/pdf` o `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`.
* **Características de Formato:**
  * **PDF (`.pdf`):** Orientación **Portrait (Vertical A4)**, tabla estilizada con columnas de semana estimada, faltante y distintivos visuales para `PRODUCCION` (azul suave) y `COMPRA` (ámbar suave).

---

## 2. Mapa y Estructura de Archivos Creados

```
nexo-mrp/
├── backend/
│   ├── pom.xml                                           # Agregado poi-ooxml (5.4.1) y openpdf (2.0.3)
│   ├── src/
│   │   ├── main/java/bo/edu/uagrm/nexomrp/
│   │   │   ├── mrp/
│   │   │   │   └── MrpCorridaRepository.java             # Agregado findFirstByEmpresaIdAndEstadoOrderByFechaEjecucionDesc
│   │   │   ├── catalog/
│   │   │   │   └── ParametroPlanificacionRepository.java # Agregado findAllWithArticulo optimizado
│   │   │   └── reports/
│   │   │       ├── ReportController.java                 # Controlador REST con los 4 endpoints de reporte y exportación
│   │   │       ├── ReportDtos.java                       # DTOs tipados (Inventario, Faltantes, Periodos)
│   │   │       └── ReportService.java                    # Lógica de cálculo, agregación, POI (Excel) y OpenPDF (PDF)
│   │   └── test/java/bo/edu/uagrm/nexomrp/
│   │       ├── reports/
│   │       │   └── ReportIntegrationTest.java            # 6 pruebas de integración (JSON, binarios, RBAC)
│   │       └── Sprint1BusinessFlowIntegrationTest.java   # Aislamiento FK mejorado entre suites de prueba
```

---

## 3. Cobertura de Pruebas Automatizadas

Se ejecutó la suite completa de pruebas del backend con Maven:
* `bo.edu.uagrm.nexomrp.auth.AuthFlowIntegrationTest`: **17 pruebas exitosas**
* `bo.edu.uagrm.nexomrp.auth.ExpiredTokenIntegrationTest`: **1 prueba exitosa**
* `bo.edu.uagrm.nexomrp.mrp.MrpIntegrationTest`: **2 pruebas exitosas**
* `bo.edu.uagrm.nexomrp.mrp.MrpPoliticaLoteIntegrationTest`: **4 pruebas exitosas**
* `bo.edu.uagrm.nexomrp.reports.ReportIntegrationTest`: **6 pruebas exitosas**
* `bo.edu.uagrm.nexomrp.Sprint1BusinessFlowIntegrationTest`: **17 pruebas exitosas**
* `bo.edu.uagrm.nexomrp.NexoMrpBackendApplicationTests`: **1 prueba exitosa**

```text
[INFO] Results:
[INFO] Tests run: 46, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

## Formato de los archivos y corrida por defecto (04/11/2026)

Los Excel y PDF se leen como la pantalla: `04/11/2026` y `1.505,00` (`TextoLegible`). En Excel las cantidades siguen siendo números, para
poder sumarlas. Inventario proyectado y faltantes se descargan por su propia ruta, con la corrida elegida; `GET /api/reportes/catalogo/exportar`
responde 400 con esos códigos, donde antes daba un archivo sin datos. `scripts/verificacion/exportes.py` lee cada descarga por dentro.

Sin corrida elegida, los reportes usan la **última oficial** (`MrpCorridaRepository.corridaVigente`): una simulación más nueva no cambia lo
que se reporta, salvo que sea la única que hay.

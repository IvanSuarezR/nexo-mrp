# Documentación Completa de la API y Endpoints - Sprint 1

> **Sistema MRP - Nexo MRP**  
> **Versión:** 1.0.0 (Sprint 1)  
> **Base URL Local:** `http://localhost:8080`  
> **Autenticación:** Cabecera HTTP `Authorization: Bearer <token_jwt>`

---

## 1. Contexto y Arquitectura de Seguridad

Todos los endpoints (excepto los públicos de login, información del sistema y health check) están asegurados mediante **Spring Security** y tokens **JWT**. La consola H2 (`/h2-console`) no está expuesta públicamente.

Cada token contiene:
- `sub`: Correo electrónico del usuario.
- `roles`: Nombres de rol sin prefijo (`ADMINISTRADOR`, `PLANIFICADOR`, etc.). Al construir las autoridades se les antepone `ROLE_`.
- `permisos`: Nombres de permiso sin prefijo (`<MODULO>_<ACCION>`, p. ej. `ARTICULOS_CREAR`). Al construir las autoridades se les antepone `PERMISO_`.
- `iss`: Emisor del token (`nexomrp`); se valida en cada petición.
- `jti`: Identificador único del token.

En cada petición autenticada se valida que el usuario siga existiendo y activo: al desactivar a un usuario, sus tokens dejan de ser aceptados (`401 Unauthorized`) de inmediato, sin esperar a que expiren.

Para acceder a cada recurso, el usuario autenticado debe poseer el permiso específico del módulo o el rol `ADMINISTRADOR` (quien cuenta con todos los permisos del sistema).

---

## 2. Módulo 0: Autenticación y Sistema

### `POST /api/auth/login` (Público)
- **Propósito:** Iniciar sesión en el sistema y obtener el token JWT de acceso.
- **Payload:**
  ```json
  {
    "email": "admin@nexo.local",
    "password": "Admin123!"
  }
  ```
- **Respuesta (200 OK):**
  ```json
  {
    "accessToken": "eyJraWQi...",
    "tokenType": "Bearer",
    "expiresAt": "2026-09-18T00:51:00Z",
    "user": {
      "id": 1,
      "fullName": "Administrador Sistema",
      "email": "admin@nexo.local",
      "roles": ["ADMINISTRADOR"]
    }
  }
  ```

### `GET /api/auth/me`
- **Permiso:** Requiere autenticación.
- **Propósito:** Obtener los datos del usuario logueado en base al token JWT enviado.

### `GET /api/system/info` (Público)
- **Propósito:** Health check y estado básico del backend.

### `GET /actuator/health` (Público)
- **Propósito:** Estado técnico para contenedores y monitoreo.

---

## 3. Módulo 1: Seguridad y Usuarios (HU-01, HU-02, HU-03)

Todos los endpoints de usuarios requieren el rol `ADMINISTRADOR`.

### `GET /api/users`
- **Permiso:** `hasRole('ADMINISTRADOR')`
- **Respuesta (200 OK):** Lista de usuarios con sus roles asociados.

### `GET /api/users/{id}`
- **Permiso:** `hasRole('ADMINISTRADOR')`
- **Respuesta (200 OK):** Detalle de un usuario.

### `POST /api/users`
- **Permiso:** `hasRole('ADMINISTRADOR')`
- **Payload:**
  ```json
  {
    "nombre": "Carlos",
    "apellido": "Pizarro",
    "email": "carlos.pizarro@nexo.local",
    "password": "Password123!",
    "rolIds": [2]
  }
  ```
- **Respuesta:** `201 Created` con cabecera `Location: /api/users/{id}`.

### `PUT /api/users/{id}`
- **Permiso:** `hasRole('ADMINISTRADOR')`
- **Payload:**
  ```json
  {
    "nombre": "Carlos",
    "apellido": "Pizarro",
    "activo": true,
    "rolIds": [1, 2]
  }
  ```
  (El correo y la contraseña no se modifican por este endpoint.)
  - **Guardas:** un administrador no puede desactivar su propio usuario ni dejar el sistema sin al menos un administrador activo (responde `409 Conflict`).

### `DELETE /api/users/{id}`
- **Permiso:** `hasRole('ADMINISTRADOR')`
- **Propósito:** Desactivación lógica (`activo = false`).
- **Respuesta:** `204 No Content`.

---

## 4. Módulo 2: Configuración y Parámetros del Sistema (HU-04)

### Parámetros Generales
- **`GET /api/configuracion`**
  - **Permiso:** `PERMISO_PARAMETROS_SISTEMA_CONSULTAR`
  - **Respuesta (200 OK):**
    ```json
    {
      "id": 1,
      "horizonteSemanas": 12,
      "unidadTiempoDefecto": "SEMANA",
      "moneda": "BOB",
      "creadoEn": "2026-09-17T12:00:00Z",
      "actualizadoEn": "2026-09-17T12:00:00Z"
    }
    ```
- **`PUT /api/configuracion`**
  - **Permiso:** `PERMISO_PARAMETROS_SISTEMA_EDITAR`
  - **Payload:**
    ```json
    {
      "horizonteSemanas": 16,
      "unidadTiempoDefecto": "SEMANA",
      "moneda": "USD"
    }
    ```

### Calendario de Fábrica
- **`GET /api/configuracion/calendario?desde=YYYY-MM-DD&hasta=YYYY-MM-DD`**
  - **Permiso:** `PERMISO_PARAMETROS_SISTEMA_CONSULTAR`
  - **Propósito:** Obtener días laborales y feriados/días no laborables registrados.
- **`POST /api/configuracion/calendario`**
  - **Permiso:** `PERMISO_PARAMETROS_SISTEMA_CREAR`
  - **Payload:**
    ```json
    {
      "fecha": "2026-12-25",
      "esLaborable": false,
      "motivoNoLaborable": "Navidad"
    }
    ```
- **`PUT /api/configuracion/calendario/{id}`**
  - **Permiso:** `PERMISO_PARAMETROS_SISTEMA_EDITAR`
- **`DELETE /api/configuracion/calendario/{id}`**
  - **Permiso:** `PERMISO_PARAMETROS_SISTEMA_EDITAR`
  - **Respuesta:** `204 No Content`.

### Unidades de Medida
- **`GET /api/unidades-medida`**
  - **Permiso:** `PERMISO_ARTICULOS_CONSULTAR`
  - **Respuesta (200 OK):** Listado de unidades (`Unidad`, `Kilogramo`, `Metro`, `Litro`, etc.).
- **`POST /api/unidades-medida`**
  - **Permiso:** `PERMISO_ARTICULOS_CREAR`
  - **Payload:** `{"nombre": "Gramo", "simbolo": "g"}`
- **`PUT /api/unidades-medida/{id}`**
  - **Permiso:** `PERMISO_ARTICULOS_EDITAR`

---

## 5. Módulo 3: Catálogo de Artículos y Parámetros (HU-05, HU-06, HU-13)

### Artículos
- **`GET /api/articulos?q=...&tipo=...&clase=...`**
  - **Permiso:** `PERMISO_ARTICULOS_CONSULTAR`
  - **Filtros opcionales:** `q` (búsqueda por código o descripción), `tipo` (`PRODUCTO_TERMINADO`, `SUBENSAMBLE`, `COMPONENTE`, `MATERIA_PRIMA`), `clase` (`A`, `B`, `C`).
- **`GET /api/articulos/{id}`**
  - **Permiso:** `PERMISO_ARTICULOS_CONSULTAR`
- **`POST /api/articulos`**
  - **Permiso:** `PERMISO_ARTICULOS_CREAR`
  - **Payload:**
    ```json
    {
      "idUnidad": 1,
      "codigo": "BIC-100",
      "descripcion": "Bicicleta de Paseo Aro 26",
      "tipo": "PRODUCTO_TERMINADO",
      "origen": "FABRICADO",
      "leadTime": 3,
      "consumoAnual": 1200.00
    }
    ```
- **`PUT /api/articulos/{id}`**
  - **Permiso:** `PERMISO_ARTICULOS_EDITAR`
  - **Nota:** si el payload solicita la desactivación (`activo = false`), se requiere además el permiso `PERMISO_ARTICULOS_DESACTIVAR`.
- **`DELETE /api/articulos/{id}`**
  - **Permiso:** `PERMISO_ARTICULOS_DESACTIVAR`
  - **Respuesta:** `204 No Content` (desactivación lógica `activo = false`).

### Clasificación ABC (Regla 80/15/5)
- **`POST /api/articulos/calcular-abc`**
  - **Permiso:** `PERMISO_ARTICULOS_EDITAR`
  - **Propósito:** Recalcular dinámicamente la clase ABC de todos los artículos activos sin flag manual en base a su consumo anual acumulado:
    - **A:** Primer 80% de valor acumulado.
    - **B:** Siguiente 15% (80% a 95%).
    - **C:** Último 5% (> 95%).
- **`PUT /api/articulos/{id}/clase-abc`**
  - **Permiso:** `PERMISO_ARTICULOS_EDITAR`
  - **Payload:** `{"clase": "A"}`
  - **Propósito:** Ajuste manual de clasificación que fija `abcManual = true` protegiéndolo de futuros recálculos automáticos.

### Parámetros de Planificación por Artículo
- **`GET /api/articulos/{id}/parametros-planificacion`**
  - **Permiso:** `PERMISO_ARTICULOS_CONSULTAR`
  - **Respuesta:**
    ```json
    {
      "id": 1,
      "idArticulo": 5,
      "codigoArticulo": "BIC-100",
      "stockSeguridad": 10.0,
      "puntoReorden": 15.0,
      "loteMinimo": 1.0,
      "loteMultiplo": 1.0,
      "politicaLote": "LOTE_A_LOTE"
    }
    ```
- **`PUT /api/articulos/{id}/parametros-planificacion`**
  - **Permiso:** `PERMISO_ARTICULOS_EDITAR`
  - **Payload:**
    ```json
    {
      "stockSeguridad": 20.0,
      "puntoReorden": 25.0,
      "loteMinimo": 5.0,
      "loteMultiplo": 5.0,
      "politicaLote": "CANTIDAD_FIJA"
    }
    ```

---

## 6. Módulo 4: Listas de Materiales / BOM (HU-07, HU-08)

### Operaciones BOM
- **`GET /api/boms?articuloId=...`**
  - **Permiso:** `PERMISO_BOM_CONSULTAR`
- **`GET /api/boms/{id}`**
  - **Permiso:** `PERMISO_BOM_CONSULTAR`
- **`POST /api/boms`**
  - **Permiso:** `PERMISO_BOM_CREAR`
  - **Payload:**
    ```json
    {
      "idArticulo": 1,
      "fecha": "2026-09-17",
      "estado": "ACTIVO",
      "componentes": [
        {
          "idComponente": 2,
          "cantidad": 2.0,
          "merma": 0.0
        },
        {
          "idComponente": 3,
          "cantidad": 1.0,
          "merma": 3.5
        }
      ]
    }
    ```
  - **Validaciones:**
    - El artículo padre y todos los componentes deben existir y estar activos.
    - No se permiten componentes repetidos dentro del mismo BOM (`409 Conflict`).
    - Rechazo de dependencias circulares (recorrido recursivo de grafos).
    - Un único BOM en estado `ACTIVO` por artículo.
    - Recálculo topológico automático de `low_level_code`.
- **`PUT /api/boms/{id}`**
  - **Permiso:** `PERMISO_BOM_EDITAR`
  - **Nota:** si el payload solicita `estado = INACTIVO`, se requiere además el permiso `PERMISO_BOM_DESACTIVAR`. La actualización reutiliza los detalles existentes (no los recrea) y elimina los componentes omitidos.
- **`DELETE /api/boms/{id}`**
  - **Permiso:** `PERMISO_BOM_DESACTIVAR`
  - **Respuesta:** `204 No Content` (cambio de estado a `INACTIVO`).

### Explosión e Implosión
- **`GET /api/articulos/{id}/explosion`**
  - **Permiso:** `PERMISO_BOM_CONSULTAR`
  - **Propósito:** Explosión multinivel del producto. Retorna la jerarquía completa en formato de árbol, con niveles (0, 1, 2...), cantidades por unidad, porcentaje de merma y **cantidad requerida acumulada** considerando el factor de merma acumulado:
    $$\text{factor} = 1 + \left(\frac{\text{merma}}{100}\right)$$
- **`GET /api/articulos/{id}/implosion`**
  - **Permiso:** `PERMISO_BOM_CONSULTAR`
  - **Propósito:** Consulta de "dónde se usa" un componente, retornando todos los productos/BOMs en los que participa.

---

## 7. Módulo 5: Almacenes, Inventarios y Kardex (HU-10, HU-11, HU-12)

### Almacenes y Ubicaciones
- **`GET /api/almacenes`**
  - **Permiso:** `PERMISO_ALMACENES_CONSULTAR`
- **`POST /api/almacenes`**
  - **Permiso:** `PERMISO_ALMACENES_CREAR`
  - **Payload:** `{"nombre": "Almacén Central Planta"}`
- **`PUT /api/almacenes/{id}`**
  - **Permiso:** `PERMISO_ALMACENES_EDITAR`
  - **Nota:** no se puede pasar a `activo = false` si el almacén tiene stock disponible (`409 Conflict`).
- **`DELETE /api/almacenes/{id}`**
  - **Permiso:** `PERMISO_ALMACENES_DESACTIVAR`
  - **Nota:** rechaza con `409 Conflict` si el almacén tiene stock disponible; los movimientos históricos no impiden la desactivación.
- **`GET /api/almacenes/{almacenId}/ubicaciones`**
  - **Permiso:** `PERMISO_ALMACENES_CONSULTAR`
- **`POST /api/almacenes/{almacenId}/ubicaciones`**
  - **Permiso:** `PERMISO_ALMACENES_CREAR`
  - **Payload:** `{"nombre": "Pasillo A - Estante 3"}`
- **`PUT /api/almacenes/{almacenId}/ubicaciones/{id}`**
  - **Permiso:** `PERMISO_ALMACENES_EDITAR`
  - **Payload:** `{"nombre": "Pasillo A - Estante 4"}`
- **`DELETE /api/almacenes/{almacenId}/ubicaciones/{id}`**
  - **Permiso:** `PERMISO_ALMACENES_DESACTIVAR`
  - **Respuesta:** `204 No Content`.

### Saldos de Inventario
- **`GET /api/saldos?articuloId=...&almacenId=...`**
  - **Permiso:** `PERMISO_INVENTARIO_CONSULTAR`
  - **Respuesta:** Lista de saldos con `cantidadDisponible` y `cantidadReservada`. No incluye saldos de almacenes desactivados.

### Movimientos de Inventario y Kardex
- **`POST /api/movimientos`**
  - **Permiso:** `PERMISO_INVENTARIO_CREAR`
  - **Payload:**
    ```json
    {
      "idArticulo": 5,
      "idAlmacen": 1,
      "idUbicacion": null,
      "tipo": "ENTRADA",
      "cantidad": 100.00,
      "motivo": "Recepción de Orden de Compra"
    }
    ```
  - **Tipos permitidos:** `ENTRADA`, `SALIDA`, `AJUSTE_POSITIVO`, `AJUSTE_NEGATIVO`.
  - **Reglas:**
    - El `id_usuario` se toma automáticamente del token del usuario autenticado.
    - Operación transaccional con actualización atómica de stock.
    - Si el movimiento es `SALIDA` o `AJUSTE_NEGATIVO` y la cantidad requerida supera la disponible, la operación es **rechazada inmediatamente con `409 Conflict`**, impidiendo saldos negativos.
- **`GET /api/movimientos?articuloId=...&almacenId=...&desde=...&hasta=...`**
  - **Permiso:** `PERMISO_INVENTARIO_CONSULTAR`
  - **Propósito:** Reporte Kardex ordenado cronológicamente con cálculo del saldo acumulado resultante paso a paso. El saldo es **absoluto**: parte del saldo de apertura (todos los movimientos anteriores a `desde`) y no se reinicia dentro de la ventana consultada.
  - **Segmento obligatorio:** debe indicarse al menos `articuloId` o `almacenId` (`400 Bad Request` si faltan ambos).
  - **Formato de `desde`/`hasta`:** ISO-8601 fecha-hora (p. ej. `2026-09-01T00:00:00Z`). No usar solo fecha (`YYYY-MM-DD`). Si `desde > hasta` responde `400 Bad Request`.

# Guion de presentación del Sprint Especial

Recorrido de los siete requisitos del docente ([requisitos-docente.txt](requisitos-docente.txt)) en el
orden del enunciado, con qué cuenta entrar, qué mostrar y qué responder. Probado de punta a punta en
local el 28/10/2026 (PostgreSQL, Flyway V1–V41, app móvil en MEmu). Unos 25 minutos.

## Antes de presentar

1. **Servidores**: PostgreSQL, backend con perfil `postgres` y frontend, como indica el
   [README](../../README.md#ejecución-con-postgresql-local). En `.env.verify.local` deben estar
   `STRIPE_MOCK_ENABLED=true` y `STRIPE_MOCK_ALLOWED=true` para que el pago con tarjeta sea simulado.
2. **Licencia de PrimeUI**: pega la clave Community en `frontend/src/environments/license.ts` (la misma
   del secret `PRIMEUI_LICENSE` de GitHub). Sin ella aparece abajo a la derecha la insignia roja
   "Invalid PrimeUI License".
3. **Datos de demostración**: producción ya los tiene (trece empresas y seis meses de historia, ver
   [datos-de-demostracion.md](datos-de-demostracion.md)); allí la fábrica es *Muebles Chiquitanos S.R.L.* y
   su Admin es Rosa Justiniano. En local, con la empresa registrada en plan Intermedio o Avanzado y su
   Admin en `DEMO_ADMIN_EMAIL`/`DEMO_ADMIN_PASSWORD`, corre

   ```bash
   python scripts/demo-presentacion.py
   ```

   Crea (sin duplicar) la fábrica de muebles completa: artículos, BOM, almacenes, proveedores, pedidos,
   Kardex, plan maestro, corridas MRP y el equipo con un usuario por rol. Las contraseñas de las cuentas
   que falten las agrega al mismo archivo sin mostrarlas. Sin SQL, todo queda con la fecha de hoy.
4. **App móvil**: emulador o teléfono con el APK y `adb reverse tcp:8080 tcp:8080`.
5. **Cuentas**: todas en `.env.verify.local` (ignorado por git; nunca escribas contraseñas en el repo
   ni en las diapositivas).

| Variables | Persona | Empresa y plan | Para qué |
|---|---|---|---|
| `SUPER_ADMIN_*` | Super Administrador | Plataforma | Consola de empresas, aprobación de pagos, bitácora de la plataforma |
| `DEMO_ADMIN_*` | María Rojas (Admin) | Muebles del Sur S.R.L. · Intermedio | Casi toda la demostración |
| `DEMO_ALMACENERO_*` | Luis Vaca (Usuario, rol Almacenero) | Muebles del Sur S.R.L. | Nivel Usuario y app móvil |
| `DEMO_PLANIFICADOR_*` | Ana Suárez (Usuario, rol Planificador) | Muebles del Sur S.R.L. | Nivel Usuario |
| `DEMO_QR_ADMIN_*` | Jorge Quiroga (Admin) | Carpintería Los Andes · Básico anual | Pago por QR pendiente de aprobar |
| `NEXO_ADMIN_*` | Administrador Sistema | Empresa Principal Demo · Avanzado | Asistente de reportes por voz |

La contraseña del Super Admin es la variable `SUPER_ADMIN_PASSWORD` (en producción, el secret del
mismo nombre); el backend la aplica cada vez que arranca.

## 1. Solución universal: SaaS para muchas empresas

**Qué decir.** Una sola instalación atiende a cualquier fábrica: cada empresa es un inquilino con sus
datos aislados, su plan y sus usuarios. Se usa **PostgreSQL con base compartida y columna
discriminadora `id_empresa`** (`@TenantId` de Hibernate): una sola base que escala a muchas empresas
sin crear esquemas ni bases por cliente. El inquilino sale del token firmado (claim `empresaId`); la
cabecera `X-Tenant-Id` se ignora. Detalle en [saas/auditoria-aislamiento-datos.md](saas/auditoria-aislamiento-datos.md).

**Qué mostrar.**

1. <http://localhost:4200>: página pública con sus pestañas (Inicio, Características, Clientes, Planes,
   Contacto) y los cuatro planes, mensual o anual con 20 % de descuento.

   | | Gratis | Básico | Intermedio | Avanzado |
   |---|---|---|---|---|
   | Precio | 14 días sin tarjeta | USD 19/mes · 182,40/año | USD 49/mes · 470,40/año | USD 99/mes · 950,40/año |
   | Usuarios | 5 | 15 | 40 | Ilimitados |
   | Artículos | 300 | 2.000 | 10.000 | Ilimitados |
   | Almacenes | 2 | 5 | 15 | 50 |
   | Módulos | Catálogo, BOM, inventario, alertas, respaldos manuales | + pedidos de clientes, proveedores, respaldos automáticos | + plan maestro y ATP, MRP, reportes y tablero BI | + consultas por voz y lenguaje natural |

   Todos incluyen roles y permisos, bitácora, personalización y app móvil.
2. **Elegir plan → registro**: en la tarjeta Intermedio, *Elegir INTERMEDIO*. El registro (datos de la
   empresa y del Admin) crea la cuenta con 14 días gratis y lleva a *Mi suscripción* con el plan ya
   elegido. Paga con tarjeta: el plan se activa al instante y el menú muestra los módulos nuevos sin
   volver a iniciar sesión. En local el cobro es simulado (aviso "Modo de pago simulado"); con claves de
   Stripe Sandbox se usa la tarjeta de prueba `4242 4242 4242 4242`.
3. **Pago por QR** (cuenta `DEMO_QR_ADMIN`, ya tiene una solicitud enviada): *Mi suscripción* muestra el
   aviso "Cambio al plan INTERMEDIO pendiente de verificación" con monto, número de comprobante y fecha.
   Para enviar otra: *Mejorar plan* → *Transferencia Bancaria / QR* → número de transacción → *Confirmar
   y Enviar Solicitud*. Un comprobante repetido se rechaza.
4. **Super Admin** → *Empresas y suscripciones*: indicadores, empresas por plan, exportación a Excel/PDF y
   la fila de Carpintería Los Andes con la solicitud. *Aprobar* → confirmar. Al volver a entrar,
   Jorge Quiroga ve Plan maestro, MRP y Reportes.
5. **Aislamiento**: Carpintería Los Andes no ve ningún artículo de Muebles del Sur.

## 2. Tres niveles de usuario y permisos

**Qué decir.** Super Admin (dueños de NexoMRP: administra la plataforma y **no** entra a los datos de
las empresas), Admin (el cliente: administra su espacio) y Usuario (los empleados que crea el Admin).
Los permisos tienen dos niveles: **módulo** (qué pantallas ve) y **acción** (consultar, crear, editar,
eliminar…). Detalle en [niveles-usuario/hu49-tres-niveles-de-usuario.md](niveles-usuario/hu49-tres-niveles-de-usuario.md).

**Qué mostrar.**

1. Super Admin: el menú solo tiene Empresas y suscripciones, Usuarios y Bitácora; si escribe una ruta de
   empresa (por ejemplo `/articulos`) vuelve a la consola.
2. María Rojas → *Roles y permisos*: los roles del sistema (Planificador, Almacenero, Comprador, Jefe de
   producción) son comunes a todas las empresas y de solo lectura; Almacenero, por ejemplo, tiene todo en
   Almacenes e Inventario y solo *Consultar* en lo demás. Cada empresa crea sus propios roles: en
   *Permisos* se marcan los módulos (con *seleccionar todo*) y las acciones una por una. Nadie puede
   otorgar un permiso que no tiene.
3. *Usuarios*: columna Nivel y rol de cada persona; crear un usuario respeta el límite del plan.
4. Entra como Luis Vaca: su menú es Tablero, Calendario, Artículos, BOM, Proveedores, Almacenes y
   Saldos; en Artículos no tiene *Nuevo artículo*. Si intenta crear por la API recibe 403, que queda en
   la bitácora como `ACCESO_DENEGADO`. Ana Suárez (Planificador) sí ve pedidos, plan maestro y MRP.
5. En vivo: *Nuevo rol* "Catalogador" con *Consultar* y *Crear* en Artículos; en *Usuarios*, asígnalo a
   Luis junto con Almacenero (un usuario puede tener varios roles). Cuando Luis vuelve a entrar aparece
   *Nuevo artículo*. Un usuario cuyo único rol es propio también entra: ve el tablero y solo las
   opciones de ese rol (Reportes, por ejemplo, aparece solo con el permiso de consultar reportes).

## 3. Datos inalterables, bitácora y caja negra

**Qué decir.** Cada petición queda en `bitacora_auditoria`: quién, cuándo, IP, navegador, operación,
ruta, resultado y datos. La tabla es **inmutable**: triggers de PostgreSQL rechazan `UPDATE`, `DELETE` y
`TRUNCATE`. Cada registro guarda el hash SHA-256 del anterior (una cadena por empresa y otra de la
plataforma), así se detecta cualquier alteración. La **caja negra** es una copia cifrada con AES-256-GCM
en Cloud Storage (en local, `backend/data/almacenamiento/`). Detalle en
[auditoria/hu50-bitacora-de-auditoria.md](auditoria/hu50-bitacora-de-auditoria.md).

**Qué mostrar.**

1. María Rojas → *Bitácora*: filtros por usuario, operación, IP, resultado y fechas; por ejemplo, los
   inicios de sesión de Luis y Ana y sus accesos denegados.
2. *Verificar integridad* → "La cadena de hashes está íntegra".
3. Inmutabilidad, en `psql`: `DELETE FROM bitacora_auditoria;` falla con "La bitácora de auditoría es
   inmutable".
4. Lector de la caja negra (requiere `BITACORA_CLAVE` en el entorno):

   ```bash
   python scripts/leer-bitacora.py --carpeta backend/data/almacenamiento/grupo8-mrp-bitacora/pruebas-locales/empresa-10
   ```

   Descifra, verifica la cadena ("Cadena de hashes íntegra") y filtra con `--usuario`, `--operacion`,
   `--desde`; `--csv` exporta. Con `--bucket` lee directamente del bucket de Cloud Storage.

## 4. Reportes

**Qué decir.** Cuatro niveles: reportes definidos con filtros, consultas QBE, tablero de inteligencia
de negocios y consultas por voz. Detalle en [reportes/reportes-avanzados-qbe-bi.md](reportes/reportes-avanzados-qbe-bi.md).

**Qué mostrar** (María Rojas → *Reportes*).

1. **Reportes definidos**: kárdex, artículos ABC, cumplimiento del plan maestro, pedidos, inventario
   proyectado y faltantes críticos, con filtros y exportación a Excel y PDF. Los faltantes indican la
   semana y la cantidad que faltaría sin las órdenes planificadas (por ejemplo, 110 sillas en la
   semana 46) y si se compra o se fabrica.
2. **QBE**: escribir o dictar una pregunta libre, por ejemplo "qué pedidos hay que entregar en
   noviembre" o "órdenes de compra que se liberan esta semana". Un modelo de lenguaje (Groq) la
   traduce a la consulta estructurada (nunca a SQL); el servidor valida cada campo antes de
   consultar y, si el proveedor no responde, la interpreta el intérprete local. Mostrar *Así lo
   entendimos* con la marca *Traducido con IA*, una pregunta sin sentido ("receta de cocina") que
   responde *No entendimos la pregunta* con ejemplos, *Guardar consulta* y aplicarla desde *Mis
   consultas*, y la descarga en Excel, CSV o PDF.
3. **Tablero BI**: indicadores, inventario por clase ABC, stock por almacén, demanda frente al plan
   maestro y artículos críticos.
4. **Por voz**: la pestaña *4. Asistente por voz* solo aparece con el plan Avanzado (María Rojas,
   con Intermedio, no la tiene). Entra con `NEXO_ADMIN` (Avanzado) y ábrela: muestra un resumen del
   inventario. Pulsa *Hablar* y pregunta "¿Qué artículos tienen quiebre de stock?" o "¿Cuánto vale
   mi inventario?", o usa las consultas rápidas: responde en texto y con tabla, y *Escuchar* lo lee
   en voz alta. Para que lea cada respuesta solo, activa *Leer en voz alta* (viene apagado). Usa
   Chrome o Edge (reconocimiento de voz del navegador).
5. Super Admin: reportes de la plataforma (empresas, planes, ingresos) en Excel y PDF.

## 5. Personalización

**Qué decir.** Cada empresa adapta NexoMRP a su marca; la configuración es por empresa y queda en la
bitácora. Detalle en [personalizacion/hu52-personalizacion-de-interfaz.md](personalizacion/hu52-personalizacion-de-interfaz.md).

**Qué mostrar** (María Rojas → *Personalización*): un tema listo o colores propios (con control de
contraste), modo oscuro en toda la aplicación, logo, idioma español o inglés y el menú lateral o superior con opciones ocultas u ordenadas. *Restablecer* vuelve a
los valores por defecto.

## 6. Copias de seguridad

**Qué decir.** Con una sola base y muchas empresas, un respaldo de la base entera no sirve para
restaurar a un cliente sin pisar a los demás: cada respaldo contiene **solo las filas de la empresa**
(`id_empresa`) y restaurar reemplaza solo esas filas. Manuales en todos los planes; automáticos
(diarios o semanales, con retención) desde el Básico. Detalle en
[respaldos/hu53-respaldo-y-restauracion.md](respaldos/hu53-respaldo-y-restauracion.md).

**Qué mostrar** (María Rojas → *Respaldos*).

1. *Respaldar todo*, o marcar módulos (catálogo, BOM, inventario, pedidos, plan maestro,
   proveedores, configuración, MRP) y *Respaldar módulos elegidos*; luego *Descargar*.
2. Dar de baja un artículo (por ejemplo, Barniz para madera) y *Restaurar* solo el catálogo de ese
   respaldo: el artículo vuelve activo y los demás módulos no cambian.
3. *Respaldos automáticos*: activar respaldos diarios a las 02:00 conservando 7.

## 7. App móvil

**Qué decir.** La app Android usa las mismas cuentas y muestra solo lo que permiten el rol y el plan.
Lo que la distingue de la web es el trabajo en planta: escanear códigos de barras y QR con la cámara
para registrar entradas y salidas al momento. El punto 7 también pide manual y agente de guía: el
[manual de usuario](../manual-usuario/README.md) tiene un capítulo por nivel y por módulo, y la app
trae la guía *Ayuda*, que responde "¿cómo hago…?" con esos pasos según el rol y el plan. Detalle en
[movil/hu54-app-movil-y-escaneo.md](movil/hu54-app-movil-y-escaneo.md).

**Qué mostrar.**

1. Luis Vaca: Movimientos, Existencias y Artículos. Registrar una entrada escaneando el código del
   artículo y verla en Existencias.
2. María Rojas: *Nuevo artículo* (si un código escaneado no existe, la app ofrece registrarlo), Pedidos
   (nuevo pedido con productos escaneados), Planificación MRP (ejecutar una corrida) y Alertas.
3. Super Admin: aprobar o rechazar desde el teléfono un pago por QR.
4. *Ayuda* (en el inicio): Luis pregunta "¿cómo registro una entrada?" y recibe los pasos con el
   botón *Abrir Movimientos*; si pregunta "¿cómo creo un pedido?" no hay respuesta, porque su rol no
   lo permite. María recibe esos pasos con *Abrir Nuevo pedido*, y las tareas de la web (crear
   usuarios, mejorar el plan) marcadas *En la web*.

## Lo que no está y cómo responder

| Pedido del docente | Estado |
|---|---|
| Librería de Python para análisis dinámico de datos (punto 4) | No hay; Python se usa en el lector de la bitácora y en los scripts. El análisis dinámico está en QBE y el tablero BI |
| Permisos por componente de interfaz (punto 2) | Los permisos llegan a módulo y acción; las tablas `formulario_vista` y `componente_ui` del esquema no tienen API |
| Seguridad a nivel de fila en PostgreSQL | Comentada en `V14`; el aislamiento lo hace `@TenantId` más el claim del token |

## Problemas frecuentes

- **Insignia roja "Invalid PrimeUI License"**: falta la clave en `license.ts` (paso 2 de la preparación).
- **La app móvil dice "No hay conexión con el servidor"**: repite `adb reverse tcp:8080 tcp:8080`.
- **El pago con tarjeta falla**: revisa `STRIPE_MOCK_ENABLED` y `STRIPE_MOCK_ALLOWED` y reinicia el
  backend.
- **El Super Admin no puede entrar**: falta `SUPER_ADMIN_PASSWORD`; sin ella la cuenta queda desactivada.

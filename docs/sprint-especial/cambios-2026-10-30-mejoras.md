# Mejoras del 30/10/2026: consola del Super Admin, planes, configuración, asistente y app móvil

Registro para el equipo y para los asistentes de IA que sigan el trabajo. Responde a una lista de 11
pedidos de mejora sobre `staging-main` (después de los [cambios del 28 al 30/10](cambios-2026-10-28-al-30.md)).
Todo esto ya está en `main` (producción); lo último, en [Actualización del 03/11](#actualización-del-0311-lo-que-faltaba).

## Resumen por pedido

| # | Pedido | Qué se hizo | Dónde |
|---|---|---|---|
| 1 | El Super Admin administra a las empresas desde su panel | Ficha de cada empresa (resumen, miembros, suscripción, bitácora) y ajuste directo de la suscripción | [saas/consola-super-admin.md](saas/consola-super-admin.md) |
| 2 | La mejora de plan era anticuada y no se veía dónde comprar | Flujo en dos pasos (**1. Elige tu plan** › **2. Paga**) con un botón **Elegir {plan}** por tarjeta y el resumen del pedido junto al pago | [§2](#2-y-9-mejora-de-plan-y-tarjetas-de-los-planes) |
| 3 | Falta "Configuración" y ordenar el menú arrastrando | Página **Configuración** para todos; **Personalización** por permiso (`PERSONALIZACION_EDITAR`) y elementos del menú que se arrastran | [§3](#3-y-5-configuración-modo-oscuro-y-personalización) |
| 4 | Manual tipo asistente IA, que respete roles (el error de BoutiqueCruz) | Asistente del manual en la web (**Ayuda**) y en el celular, con IA si hay clave y respuestas locales si no | [ayuda/asistente-del-manual.md](ayuda/asistente-del-manual.md) |
| 5 | Modo oscuro para todos, no solo por la personalización | Apariencia propia de cada persona (claro, oscuro, del dispositivo o de la empresa), guardada en su cuenta | [§3](#3-y-5-configuración-modo-oscuro-y-personalización) |
| 6 | La APK no debe pedir "Servidor" | El servidor se fija al compilar (`--dart-define=API_URL=...`) | [movil/hu54-app-movil-y-escaneo.md](movil/hu54-app-movil-y-escaneo.md) |
| 7 | El `/login` de antes era más bonito | Se restauró el diseño del 13/10 (foto del almacén, logo grande y tarjeta), con **Volver al inicio** | [§7](#7-y-8-inicio-de-sesión-y-recuperación-de-la-contraseña) |
| 8 | ¿Funciona "olvidé mi contraseña"? | No funcionaba: el correo está apagado y el enlace del correo tenía un formato que la página no leía. Corregido, y el Admin puede generar el enlace sin correo | [§7](#7-y-8-inicio-de-sesión-y-recuperación-de-la-contraseña) |
| 9 | Los planes muestran lo obvio | Cada tarjeta muestra sus límites y lo que agrega frente al plan anterior; lo común va en una línea y el detalle en **Comparar planes en detalle** | [§2](#2-y-9-mejora-de-plan-y-tarjetas-de-los-planes) |
| 10 | La APK era muy simple y no seguía la personalización | Inicio con cabecera de la empresa, resumen, botón **Escanear y registrar**, barra inferior (Inicio, Ayuda, Ajustes), modo oscuro y logo de la empresa | [movil/hu54-app-movil-y-escaneo.md](movil/hu54-app-movil-y-escaneo.md) |
| 11 | El Super Admin abre con la clave las bitácoras de cada empresa y la suya | **Plataforma › Bitácoras**: la de la plataforma sin clave; las de las empresas y la caja negra, con la clave de la bitácora | [auditoria/hu50-bitacora-de-auditoria.md](auditoria/hu50-bitacora-de-auditoria.md#bitácoras-de-las-empresas-para-el-super-admin-30102026) |

## 2 y 9. Mejora de plan y tarjetas de los planes

- `features/saas/shared/planes-resumen.ts`: `resumirPlanes` ordena por precio y arma cada tarjeta con
  sus tres límites y las **novedades** frente al plan anterior ("Todo lo de Básico, más: …"), a partir
  de los módulos reales del plan (`modulos`) y de `backupsAutomaticos`. `INCLUIDO_EN_TODOS` (roles y
  permisos, bitácora, personalización, app móvil) se dice una sola vez. `compararPlanes` arma la tabla
  completa (capacidad, módulos, lo que traen todos).
- `features/saas/shared/comparar-planes.ts`: la tabla detallada; resalta el plan actual.
- `upgrade-plan-dialog.*`: paso **1. Elige tu plan** (solo planes superiores; con un único plan
  disponible, la tarjeta va centrada) y paso **2. Paga** (método de pago a la izquierda, **Tu pedido** con
  total, ahorro y botón **Pagar USD …** o **Enviar comprobante** a la derecha). Si el plan ya venía
  elegido desde el registro, el diálogo abre directo en el pago.
- La página pública **Planes** y la sección de precios de la portada usan el mismo resumen.

## 3 y 5. Configuración, modo oscuro y personalización

- **Apariencia propia**: columna `usuario.tema_preferido` (`V42`; NULL = la de la empresa),
  `PUT /api/auth/me/preferencias {tema}` y el campo `tema` en `/api/auth/login` y `/api/auth/me`.
  `TenantThemeService.establecerTema` combina la elección con el `modoTema` de la empresa
  (`modoEfectivo`), sigue al sistema con `matchMedia` y recuerda la última elección en
  `localStorage` (`nexomrp.tema`) para no mostrar un destello claro al cargar.
- **Barra superior**: luna/sol (cambia y guarda), **Ayuda** (abre el asistente) y en el menú de tu
  nombre **Configuración** y el interruptor **Modo oscuro** (en el celular la luna se oculta).
- **Configuración** (`/configuracion`, `features/configuracion`): Apariencia, Tu cuenta, Personalización
  de la empresa (botón **Abrir personalización** si el permiso lo permite) y acceso al asistente. La ven
  todos los niveles, también el Super Admin (`RUTAS_PLATAFORMA` en `nivel.guard.ts`).
- **Personalización por permiso**: nuevo permiso `PERSONALIZACION_EDITAR` (catálogo de
  `RolBaseService` y `V42`, asignado al rol ADMINISTRADOR). `TenantUiConfigController` acepta el rol
  ADMINISTRADOR o ese permiso; la ruta usa `permissionGuard` y el menú `permission`. En los diálogos de
  roles aparece como "Personalización de la empresa".
- **Elementos del menú**: se arrastran por el asa (≡) con el CDK de Angular dentro de cada grupo; las
  flechas siguen para teclado. **Apariencia** de la personalización pasa a ser la **apariencia
  predeterminada** de la empresa.

## 7 y 8. Inicio de sesión y recuperación de la contraseña

- `features/auth/pages/login.html`: primero se hizo un diseño de dos paneles; el equipo prefirió el
  `/login` del 13/10 (commit `9092114`) y se restauró: foto `login-bg.jpg` de fondo, degradado blanco
  con `logo-nexo.png` a la izquierda y tarjeta con `logo-nexo2.png` (o el logo de la empresa), textos
  `LOGIN.*` de i18n, **Recordarme** y botón **Iniciar sesión →**. Se le agregó lo que el original no
  tenía:
  - **Volver al inicio** (arriba a la izquierda, a la portada), **¿Olvidaste tu contraseña?** y
    **Crear una cuenta**.
  - Rótulos que ocupan el lugar del texto de ejemplo y suben al borde al escribir (el original solo
    tenía texto de ejemplo), errores al salir del campo y botón siempre pulsable.
  - Textos de 12 px como mínimo y controles de 44 px.
  - Tokens del tema: en modo oscuro la tarjeta es oscura, la foto se oscurece más y el logo grande se
    ve en blanco.
  - En el dominio de la plataforma el backend devuelve una paleta neutra gris; el login conserva ahí el
    azul de NexoMRP (`azulNexo`) y con el subdominio de una empresa usa su color.
- **Recordarme** no hacía nada: la sesión se guardaba siempre en `sessionStorage`. Ahora
  `AuthService.login(email, password, recordar)` la guarda en `localStorage` si está marcado (sigue
  abierta al cerrar el navegador hasta que vence el token, 8 h, y se comparte entre pestañas) y en
  `sessionStorage` si no. Al iniciar, el servicio lee primero `localStorage`. Cerrar sesión borra los
  dos, y un ingreso nuevo borra la copia del otro almacenamiento. Un token vencido da 401 y
  `auth.interceptor` cierra la sesión. El registro de empresa y la renovación del token (`setSession`) usan el almacenamiento de la
  sesión actual (`sessionStorage` si no hay una recordada).
  Pruebas en `auth.service.spec.ts` ("Recordarme").
- **Cómo funciona la recuperación**: `POST /api/auth/recuperar-password` genera un token aleatorio de
  32 bytes, guarda solo su SHA-256, vence en 30 minutos, sirve una vez, anula los anteriores y la
  respuesta es la misma exista o no la cuenta (no revela correos). Lo limita el rate limit de
  recuperación.
- **Por qué no funcionaba**:
  1. El envío de correos está apagado por defecto (`PASSWORD_RECOVERY_MAIL_ENABLED=false`, sin
     `SMTP_*`): nadie recibía el enlace y la pantalla decía "recibirás un correo".
  2. El correo armaba `…/recuperar-password#<token>`, pero la página leía `#token=<token>`: aun con
     SMTP, el enlace abría el formulario de pedir correo. Corregido en `PasswordRecoveryService.enlace`
     (`#token=`) y la página acepta los dos formatos.
- **Sin correo**: `GET /api/auth/recuperacion` dice si hay correo; la página lo explica y pide el
  enlace al Admin. El Admin lo genera en **Usuarios** (`POST /api/users/{id}/enlace-recuperacion`) y el
  Super Admin, para cualquier miembro, en la ficha de la empresa. La dirección base es
  `PASSWORD_RECOVERY_FRONTEND_URL` o, si no está, el `Origin` de quien lo pide.
- **Para activar el correo** (producción): `PASSWORD_RECOVERY_MAIL_ENABLED=true`, `SMTP_HOST`,
  `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `PASSWORD_RECOVERY_FROM` y
  `PASSWORD_RECOVERY_FRONTEND_URL` (la URL de `/recuperar-password` de la web).

## Backend: endpoints nuevos

| Método y ruta | Quién | Para qué |
|---|---|---|
| `PUT /api/auth/me/preferencias` | Cualquiera | Guarda la apariencia propia |
| `GET /api/auth/recuperacion` | Pública | `{ correoHabilitado }` |
| `POST /api/users/{id}/enlace-recuperacion` | Admin (su empresa) / Super Admin (plataforma) | Enlace de un solo uso |
| `GET /api/saas/superadmin/tenants/{id}` | Super Admin | Ficha de la empresa |
| `PUT /api/saas/superadmin/tenants/{id}/suscripcion` | Super Admin | Ajusta plan, periodicidad y vigencia |
| `GET /api/saas/superadmin/tenants/{id}/miembros` | Super Admin | Cuentas de la empresa |
| `PATCH /api/saas/superadmin/tenants/{id}/miembros/{u}/estado` | Super Admin | Activa o desactiva una cuenta (con motivo) |
| `POST /api/saas/superadmin/tenants/{id}/miembros/{u}/enlace-recuperacion` | Super Admin | Enlace para un miembro |
| `POST /api/auditoria/desbloquear` | Super Admin | Pase de 30 minutos con la clave de la bitácora |
| `GET /api/auditoria/empresas/{id}` (y `/verificar`) | Super Admin con pase | Bitácora de una empresa |
| `GET /api/auditoria/caja-negra` y `/empresas/{id}/caja-negra` | Super Admin con pase | Copia cifrada comparada con la base |
| `GET /api/ayuda`, `POST /api/ayuda/preguntar` | Cualquiera | Asistente del manual |

`/api/tenant/ui-config` devuelve además `nombreEmpresa` (la app móvil lo muestra en su cabecera).

## Cómo se verificó

| Qué | Resultado |
|---|---|
| Backend: pruebas nuevas (`AsistenteAyudaIntegrationTest`, `BaseConocimientoAyudaTest`, `SuperAdminEmpresaIntegrationTest`, `BitacoraClaveIntegrationTest`, `PreferenciasUsuarioIntegrationTest`) y las relacionadas | Ver la tabla final de la sección [Verificación final](#verificación-final) |
| Frontend: `npm test`, `npm run lint`, `npm run build` | Ver [Verificación final](#verificación-final) |
| App móvil: `flutter analyze`, `flutter test` | Ver [Verificación final](#verificación-final) |
| Navegador (backend con PostgreSQL local y `V42` aplicada) | Login nuevo; Admin: luna/sol, asistente con IA (respuesta que combina "crear usuario" y "crear rol"), Configuración, arrastre en Personalización (descartado), mejora de plan en dos pasos con comparación; Super Admin: consola, ficha, miembros, bitácora cerrada y clave incorrecta rechazada, Bitácoras de la plataforma; 375 px sin desborde |
| Teléfono real TECNO KM4 (Android 15, 720×1600) | APK `arm64-v8a` de release apuntando al backend local por `adb reverse`; ver [movil/hu54](movil/hu54-app-movil-y-escaneo.md#prueba-en-un-teléfono-real-30102026) |

La apertura de una bitácora con la clave **correcta** y la caja negra se probaron en
`BitacoraClaveIntegrationTest` (con una clave de prueba), no en el navegador: la clave real de la
bitácora es un secreto y no se usó en el recorrido.

## Prueba en el teléfono y revisión del asistente por rol

La prueba en el TECNO KM4 (detalle en [movil/hu54](movil/hu54-app-movil-y-escaneo.md#prueba-en-un-teléfono-real-30102026))
encontró errores que se corrigieron el mismo día:

| Dónde | Error | Corrección |
|---|---|---|
| App, inicio de sesión e inicio | Hora e íconos del teléfono oscuros sobre la cabecera azul noche | `estiloBarraSobre` (íconos claros u oscuros según el fondo) y una franja fija con el color de la cabecera |
| App, inicio de sesión | Con el teclado abierto o en pantallas anchas, el formulario medía 20 px de menos (un `ConstrainedBox` no limita el ancho al calcular la altura intrínseca) | El ancho máximo va como margen lateral; la prueba de 800×600 lo cubre |
| App, Empresas (Super Admin) | "Por atender" no contaba un cambio de plan pendiente y esa empresa quedaba abajo | `Empresa.porAtender`; primero las que tienen un pago por verificar |
| App, Ayuda | Las preguntas sugeridas largas se cortaban | Pastilla propia que pasa el texto a otra línea |
| App y web, Ayuda | La etiqueta decía "No disponible con tu rol o tu plan" aunque el motivo fuera el nivel | `textoBloqueo`: nivel, permiso o plan |
| App, Ajustes | **Como la empresa** no aplica al Super Admin | **Predeterminado** (como en la web) |
| App | "plan Basico" y "Órdenes del últim…" | "Básico"; **Órdenes MRP** · del último cálculo |
| Asistente | El Admin recibía "No disponible para tu nivel" al preguntar por "su equipo", y otros cruces de rol | Cobertura, distancia de ámbito y temas nuevos; ver [ayuda/asistente-del-manual.md](ayuda/asistente-del-manual.md#revisión-por-rol-30102026) |
| Web, Ayuda | El ejemplo del campo era "¿Cómo registro una entrada?" también para el Super Admin; al pegar y enviar enseguida, la pregunta quedaba en el campo | El ejemplo es la primera sugerencia de esa persona; el campo se vacía también en el DOM |

## Auditoría UX (`ux-audit`)

Se corrió sobre las pantallas de este trabajo (perfil `.ux-profile.md`), con capturas a 1280 y
375 px en claro y oscuro. Correcciones:

| Regla | Qué fallaba | Corrección |
|---|---|---|
| Tipografía (nada bajo 12px) | `text-[11px]`, `text-[10px]` y `text-xs` en las pantallas nuevas: con la raíz de 14px, `text-xs` mide **10,5px** | Token `text-meta` (12px, interlineado 16px) en `@theme`, usado en todo lo nuevo; pesos 800/900 bajados a 700. En la app móvil, `labelSmall` (insignias) pasa de 11 a 12sp |
| Formularios (enviar siempre se puede pulsar) | Confirmar en los diálogos con motivo, **Guardar ajuste**, **Abrir bitácoras** y enviar del asistente se desactivaban hasta escribir | Siempre se pueden pulsar; si falta el dato, el error aparece debajo del campo (`aria-invalid`) al salir de él o al enviar, y se borra al escribir |
| Confirmaciones destructivas | El título no nombraba la empresa y el foco empezaba en el campo | "Suspender {empresa}", "Rechazar el pago de {empresa}"; el foco empieza en **Cancelar** |
| Teclado (devolver el foco) | `p-dialog` no devuelve el foco al botón que lo abrió | `shared/utils/foco-dialogo.ts` (`FocoDeDialogo`) en los diálogos de la consola, de la ficha y del enlace de Usuarios |
| Panel dividido (Bitácoras) | Las flechas no movían la selección | ↑/↓ cambian de bitácora; Enter lleva el foco al visor |
| Rótulos | El buscador de Bitácoras y el campo del asistente solo tenían rótulo oculto | Rótulos visibles ("Buscar empresa" con lupa, "Tu pregunta") |
| Botones de ícono | Asa de arrastre de 21×25px con `title`; enviar del asistente sin tooltip | Asa de 32×32px con `pTooltip`; tooltip en enviar |
| Anti-slop / perfil | Plan, módulos, nivel y roles en pastillas; contador del título en pastilla | Texto simple; las pastillas quedan para estados |
| Códigos internos | "(BITACORA_CLAVE)" en el visor | En palabras |
| Verbos | **Continuar** en la recuperación sin correo | **Ver cómo recuperarla** |
| Estados vacíos | La consola filtrada sin resultados no ofrecía salida | **Quitar filtros** |
| Movimiento | Transiciones de color en lo nuevo y un esqueleto sin variante de movimiento reducido | Sin transiciones de color; `motion-reduce:animate-none` |
| Contenido | "Pagos por verificar · 1" decía "22 usuarios en la plataforma"; Configuración nombraba la luna, oculta en el celular | "Altas o cambios de plan por aprobar" (los usuarios pasan a "Empresas registradas"); el texto nombra el interruptor **Modo oscuro** |

Deuda de toda la app (no se cambió aquí, porque toca todas las pantallas):

- **La raíz de 14px** hace que `text-xs` mida 10,5px y `h-8` 28px, aunque la guía y el perfil
  hablaban de 12px y 32px (ya corregidos). Hay unos 620 textos de menos de 12px fuera de este trabajo.
  Opciones: redefinir `--text-xs` a 12px en `@theme` (cambio parejo, revisar tablas densas) o pasar
  pantalla por pantalla a `text-meta`.
- **Ningún `p-dialog` devuelve el foco** al cerrarse: aplicar `FocoDeDialogo` en el resto.
- **Diálogos para formularios**: la guía (§15) los manda; el skill `surfaces` pediría ruta o panel
  lateral para tareas largas (por ejemplo, la mejora de plan). Se mantuvo la convención del proyecto.
- **Consola del Super Admin** (patrón Analítica): no tiene rango de fechas porque muestra el estado
  actual de las suscripciones.
- **Personalización en oscuro**: la opción **Superior** de **Disposición del menú** se ve tenue.

## Verificación final

| Qué | Resultado |
|---|---|
| Backend `./mvnw -B -ntp verify` | 270 pruebas: 0 fallos, 0 errores, 3 omitidas (las de PostgreSQL, que piden `NEXOMRP_TEST_POSTGRES_*`). BUILD SUCCESS |
| Frontend `npm test` | 39 archivos, 254 pruebas en verde (también después de la auditoría UX) |
| Frontend `npm run lint` | 0 errores; 159 advertencias, todas en líneas anteriores a estos cambios |
| Frontend `npm run build` | Compila; 979 kB iniciales (aviso del presupuesto de 500 kB; no llega al límite de error) |
| App `flutter analyze` y `flutter test` | Sin problemas; 28 pruebas en verde (APK final instalado en el teléfono) |
| Asistente | Barrido de ~50 preguntas × 5 perfiles × 2 canales sin bloqueos equivocados |
| Teléfono real | Almacenero, Super Admin y Admin; ver la tabla de [movil/hu54](movil/hu54-app-movil-y-escaneo.md#prueba-en-un-teléfono-real-30102026) |

## Paso a producción y datos de demostración

**Migraciones en PostgreSQL.** CI usa H2 con Flyway apagado y nunca había aplicado V18–V42. Antes del
paso a producción se probó en un PostgreSQL 18 temporal (cluster propio con `initdb`, puerto 55432):

- **Desde cero:** V1–V42 se aplican y Hibernate valida el esquema. Pasan `AuditoriaPostgresIntegrationTest`
  y `RespaldoPostgresIntegrationTest`, con `NEXOMRP_TEST_POSTGRES_*`; el nombre de la base debe incluir
  `test`.
- **Como en producción:** el backend de `main` (exportado con `git archive`) deja la base en V17 con sus
  datos iniciales, y `staging-main` aplica V18–V42 encima sin fallas. Pasan también las pruebas de
  bitácora y recuperación de contraseña sobre esa base.

**Primer despliegue (30/10): el backend no arrancó.** Flyway aplicó V18–V42 sin errores (registro de
`flyway_schema_history`), pero el arranque se detuvo después. `SUPER_ADMIN_EMAIL` era el mismo correo
que el Admin inicial de la empresa por defecto (`NEXO_ADMIN_EMAIL`), una cuenta `TENANT_USER` en
producción. El backend se niega a arrancar así por dos controles a propósito:
`InitialAdminCredentialSynchronizer` (los dos correos no pueden coincidir) y
`RolBaseService.asegurarSuperAdmin` (no convierte una cuenta de empresa en Super Admin). La versión del
21/10 no tenía esos controles.

- **Por qué no se veía:** la cuenta de servicio del despliegue no puede leer los logs de Cloud Run. La
  causa salió de consultas de solo lectura a la base con el Cloud SQL Auth Proxy, desde un flujo
  temporal de GitHub Actions.
- **Producción no se cayó:** Cloud Run siguió con la revisión anterior. V18–V42 solo agregan objetos,
  así que la versión del 21/10 funciona sobre el esquema nuevo.
- **Solución:** un correo propio para la cuenta de plataforma en `SUPER_ADMIN_EMAIL`. El despliegue ahora
  lo valida en su primer paso, con un mensaje claro.

**La web publicada buscaba el backend en `localhost`.** El build de producción usa
`environment.ts`, que desde septiembre tenía `apiUrl: 'http://localhost:8080'`. La web desplegada le
pedía la API a la computadora de quien la abría: funcionaba solo con un backend local encendido y, para
el resto, el navegador bloqueaba la petición (`ERR_BLOCKED_BY_CLIENT`). La verificación del despliegue no
lo detectaba porque prueba `/api` con `curl`, sin pasar por la app. Ahora `apiUrl` es `''`: rutas
relativas que nginx reenvía al backend. `ng serve` sigue con `environment.development.ts` y su proxy.

> **Actualización del 03/11:** el juego de datos creció a trece empresas con seis meses de historia y se
> agregó el recorrido de la web con cada rol, que encontró varios errores. Lo vigente está en
> [datos-de-demostracion.md](datos-de-demostracion.md); lo que sigue describe la primera carga, del 30/10.

**Datos de demostración en producción.** El flujo **Actions › Datos de demostración**
(`.github/workflows/datos-demo.yml`, manual) corre `scripts/poblar-produccion.py` con los secrets de
GitHub. No imprime credenciales y no duplica nada si se repite:

1. Registra **Muebles Chiquitanos S.R.L.** (Santa Cruz, plan Avanzado, pago por QR) y el Super Admin
   aprueba el pago.
2. Registra **Panificadora La Espiga S.R.L.** (Cochabamba, plan Intermedio) y la deja con el pago por
   verificar, para la consola del Super Admin.
3. Corre `scripts/demo-presentacion.py` con `-` (variables de entorno). Carga una fábrica de muebles:
   - 9 artículos con clase ABC, 3 BOM de varios niveles, parámetros de planificación y 2 almacenes.
   - Stock inicial y 7 movimientos del mes (compra, consumos, despacho y ajustes).
   - 3 proveedores con lo que suministran y 5 pedidos de clientes.
   - Plan maestro y una corrida MRP, que solo se hace si la empresa no tiene ninguna.
   - Un usuario por rol: Almacenero, Planificador, Comprador y Jefe de producción.
4. Comprueba que las seis cuentas inician sesión y muestra cuántos datos quedaron.

**Estado en producción (30/10, 19:30):**
- **Despliegues:** PR #9 (Sprint Especial), #10 (validación del Super Admin) y #11 (rutas relativas). El
  flujo verificó el inicio de sesión del Super Admin.
- **Datos de demostración:** cargados. Muebles Chiquitanos (Avanzado, activa) tiene 9 artículos, 3 BOM,
  2 almacenes, 3 proveedores, 5 pedidos, una corrida MRP con 41 órdenes y las cinco cuentas por rol.
  La Espiga (Intermedio) quedó con el pago por verificar.
- **Web publicada:** pide `/api` a su propio origen.
- **APK 1.1.0+5000:** probado por 4G en el TECNO KM4. El servidor responde a un inicio de sesión de
  prueba.

Secrets que pide, además de `SUPER_ADMIN_*`: `DEMO_ADMIN_*`, `DEMO_QR_ADMIN_*`, `DEMO_ALMACENERO_*`,
`DEMO_PLANIFICADOR_*`, `DEMO_COMPRADOR_*` y `DEMO_JEFE_PRODUCCION_*` (`EMAIL` y `PASSWORD`). Son las
mismas cuentas de `.env.verify.local`: si faltan las de Comprador o Jefe de producción, correr el script
en local las genera y las agrega al archivo. Se prueba en local con
`scripts/poblar-produccion.py http://localhost:<puerto>` y las variables definidas.

## Lecciones

1. **Verifica el formato de un enlace de punta a punta**: el enlace de recuperación nunca funcionó
   porque cada lado usaba un formato distinto y ninguna prueba unía el correo con la página.
2. **El Super Admin ve cuentas, no operación**: la ficha de una empresa muestra datos de la cuenta,
   miembros, suscripción y bitácora; los artículos, el inventario o los pedidos siguen fuera de su
   alcance (`PlataformaAccesoInterceptor`).
3. **Un permiso nuevo va en tres lugares**: `RolBaseService.PERMISOS_CATALOGO` (perfil `local`), una
   migración Flyway (perfil `postgres`) y el `@PreAuthorize`; en la web, `Permissions` y la etiqueta del
   módulo en los diálogos de roles.
4. **Los temas del asistente del celular viven en dos lugares**: `mobile/assets/guia.json` (sin
   conexión) y `backend/src/main/resources/ayuda/movil.json` (asistente con IA). Copia el primero sobre
   el segundo; `guia_sincronizada_test.dart` falla si difieren.
5. **Una variable de plantilla (`#pago`) tapa a una propiedad del componente con el mismo nombre** en
   Angular: usa un método (`esPagoQr()`) o nombres distintos.
6. **En Git Bash, un heredoc grande con `<<'EOF'` puede fallar** al pasar por la herramienta de
   comandos; para reemplazos largos, escribe el script en un archivo y ejecútalo.
7. **Un asistente por palabras clave se prueba con un barrido por rol**, no con dos o tres preguntas:
   los errores aparecen al cruzar niveles (el "equipo" del Admin no es el del Super Admin) y con
   palabras comunes ("cambiar"). Gana el tema que explica más de la pregunta, no el de la palabra
   más rara.
8. **En Flutter, `IntrinsicHeight` y `ConstrainedBox(maxWidth)` no se llevan**: la altura intrínseca
   se calcula con el ancho completo y el contenido queda corto en pantallas anchas. Usa un margen.
9. **Prueba la app en un teléfono real**: la barra de estado ilegible, los textos cortados y el
   orden de **Empresas** no se veían en las pruebas ni en el emulador.
10. **Antes de llevar migraciones a producción, aplícalas sobre el estado real**: con el backend de
    `main` se llega a la versión de producción y con el de `staging-main` se aplican las nuevas. Sin
    Docker basta un cluster temporal con `initdb` y `pg_ctl` en otro puerto.
11. **Una validación que detiene el arranque tiene que repetirse antes de desplegar**: si el backend se
    niega a arrancar por la configuración, Cloud Run solo dice "no escuchó en el puerto". El flujo de
    despliegue debe comprobar lo mismo en su primer paso y decir qué secret corregir.
12. **Prueba la web publicada desde un navegador sin backend local**: con un backend en `localhost:8080`
    encendido, una web desplegada que apunta a `localhost` parece funcionar. Revisa las peticiones de
    red en producción.

## Actualización del 03/11: lo que faltaba

Se integraron las tablas a 1280 px (PR #15), los artículos fantasma en el MRP y el valor del inventario, y se
corrigió lo que esas tres líneas de trabajo dejaron anotado:

- **Clase ABC por impacto económico** (HU-06): consumo anual por costo, con `costos/CostoUnitarioService`.
- **Letra mínima de 12 px** en toda la app, y **acento azul fijo → color de la empresa** (quedan los azules con
  significado: clase C, estados y roles). Excel y PDF de Reportes pasan a acciones secundarias.
- **Táctil:** 44 px con `pointer: coarse` en acciones de fila, pestañas, paginador y barra superior.
- **Exportados legibles:** `TextoLegible` en vez de `MATERIA_PRIMA` o `EN_PRODUCCION`.
- **Perfil `local`:** arranca con una H2 nueva (`SaasDataInitializer` usa una transacción propia con su inquilino).
- **Kits:** editar un fantasma ya no lo convierte en Fabricado, y **Origen** ofrece la opción.
- **Semana laboral del calendario:** sale del registro (`GET /api/configuracion/calendario/semana-laboral`); solo
  sin ese dato se deduce de las filas.
- **Roles:** `DELETE /api/roles/{id}` y botón **Eliminar** para los roles propios sin usuarios; los permisos que
  ningún endpoint exige (`LEER`, y `ELIMINAR` salvo en MPS) ya no se ofrecen, y las acciones se ven legibles.
- **Botones de ícono** con `aria-label`; **Guardado** de Políticas de lote se inhabilita sin cambios.
- **Correo de recuperación:** `deploy-gcp.yml` lo activa solo con los secretos `SMTP_HOST`, `SMTP_USERNAME` y
  `SMTP_PASSWORD` (opcionales `SMTP_PORT` y `PASSWORD_RECOVERY_FROM`). Sin ellos la pantalla lo dice y el enlace lo
  da el Admin.
- **Bitácora del Admin:** `/bitacora` tenía su propia tabla, aunque la documentación decía que usaba la compartida; por
  eso un primer arreglo en `bitacora-tabla` no la corrigió. Ahora la usa de verdad: cabe a 1280 px con la IP debajo del
  usuario, en el celular son tarjetas y el detalle se abre con el teclado. **Buscar** y su par de Respaldos pasaron de un
  color fijo a `bg-slate-900`, que el modo oscuro sí eleva sobre la tarjeta.
- **Tablero BI:** calculaba sobre las primeras 100 filas aunque dijera "1991 filas" (el servidor cortaba cada consulta en
  100). Ahora recibe hasta 5000, el mismo tope de la descarga, y solo las tablas muestran las primeras 100. Mostraba nombres
  internos (`clasificacionAbc`, `CONTEO (leadTime)`) y categorías como `EN_PRODUCCION`; ahora van en palabras y el filtro
  del gráfico sigue usando el valor real. El donut dibujaba todos los sectores desde el mismo punto, encimados; ahora cada
  uno empieza donde termina el anterior. Se grafican las 30 categorías mayores, con aviso si hay más. Los botones del tipo
  de gráfico ya no se parten a 1280 px, y al entrar directo al tablero se ve la gráfica de barras en vez de la tabla.
- **Suscripción:** cada módulo mostraba su código interno (`DEMANDA_PEDIDOS`) debajo del nombre.
- **Cortes pasajeros:** el recorrido más rápido dio con uno real. Unos 5 minutos después de un despliegue, Cloud Run
  relevó la única instancia del frontend (`--max 1`) y respondió 429 durante unos 2 segundos. Ese instante le quitó a la
  empresa su color, mostró "Se aplicaron los valores por defecto" (por un logo que no cargó) y dejó sin efecto **Nuevo
  pedido** (por un módulo que no cargó). Ahora el logo no tira el tema, las consultas se reintentan dos veces, un módulo
  que no carga abre la pantalla desde cero (también sirve si se despliega con una pestaña abierta) y el frontend puede
  tener 2 instancias durante el relevo. El backend sigue con 1, porque guarda estado en memoria. Comprobado: en el
  siguiente despliegue el relevo se repitió a los 5,5 minutos, durante el recorrido, sin ningún 429 ni 5xx.
- **Recorrido:** solo espera a la API. El script de Stripe deja una petición (`m.stripe.com/6`) que nunca avisa que terminó, así que desde
  Suscripción cada pantalla agotaba los 20 s de espera: 29 avisos `lenta` falsos y 32 minutos en vez de unos 10. Ahora
  anota `peticion-lenta` con la ruta si la API tarda más de 8 s y `boton-partido` si un botón no cabe en una línea a
  1280 px. En el pegging despliega el primer pedido antes de contar filas: el aviso `sin-filas` era falso, porque los
  datos estaban dentro de los grupos plegados. También recorre cada conjunto de datos del Tablero BI y detecta cualquier
  código (`EN_PRODUCCION`) o nombre de campo (`leadTime`) visible, no solo una lista fija.

**Cómo se probó.** Además del recorrido, dos pruebas nuevas en `scripts/e2e-web/`, solo para una base local porque
modifican datos: `barrido.mjs` pulsa todos los botones que no guardan en cada pantalla y con cada rol (921 clics, sin
errores), y `flujos.mjs` y `flujos-guiados.mjs` llenan y envían los formularios (25 flujos). Se comparó además cada
llamada HTTP de la web con los controladores, porque ese desajuste fue la causa de las descargas rotas.

## Verificación del 03/11

`features/reportes` ya no es un solo componente de 4000 líneas: `pages/informes.component` es la página con sus pestañas,
cada pestaña vive en `components/` y `services/qbe-estado.ts` guarda la consulta que comparten Consultas QBE y Tablero BI.
Cada pestaña se crea la primera vez que se abre y conserva su estado al volver.

Requisito por requisito, con los criterios de calidad y los defectos que encontró:
[verificacion-requisitos-y-calidad.md](verificacion-requisitos-y-calidad.md).

## Pendientes

| Pendiente | Dónde empezar |
|---|---|
| Activar el correo de recuperación en producción | Necesita una cuenta SMTP: secretos `SMTP_HOST`, `SMTP_USERNAME` y `SMTP_PASSWORD` en GitHub y volver a desplegar |
| Librería de Python para análisis de datos (punto 4.3 de los requisitos) | No implementada; `scripts/` y `docs/sprint-especial/reportes/` |
| Clave de la bitácora por empresa | Hoy una sola clave abre todas las bitácoras; separar claves exigiría cifrar cada cadena con una clave derivada |
| Respaldo automático en producción | Falta el job de Cloud Scheduler (comando en `respaldos/`): sin instancias activas el reloj interno no corre |
| Idioma de toda la web | Solo están traducidos el menú, la barra superior, el inicio de sesión y Personalización (unos 104 de 740 textos) |
| Insignia "Invalid PrimeUI License" en local | Tapa la esquina inferior derecha (también el botón de enviar del asistente); pegar la clave en `license.ts` |
| Advertencias del lint (103, anteriores) | Sobre todo `any` en Reportes; las etiquetas sin control asociado ya se corrigieron |

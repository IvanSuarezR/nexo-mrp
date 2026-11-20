# Tecnologías, servicios y herramientas de NexoMRP

Qué usa el proyecto, en qué, para qué y por qué. Sacado el 04/11/2026 de `backend/pom.xml`, `frontend/package.json`,
`mobile/pubspec.yaml`, `.github/workflows/`, los `import` del código y la configuración real de Google Cloud. Las rutas de Java
parten de `bo/edu/uagrm/nexomrp/`, las de la web de `frontend/src/app/` y las de la app de `mobile/lib/`.

**Cómo leer "Por qué":** sin marca, la razón está escrita en los documentos del proyecto o en los
[requisitos de la docente](../sprint-especial/requisitos-docente.txt). Con `*` no está escrita: se deduce de cómo se usa, así
que conviene confirmarla con el equipo antes de presentarla.

## Servicios externos

| Qué | En qué | Para qué | Por qué |
|---|---|---|---|
| [Groq](https://groq.com), modelo `openai/gpt-oss-120b` | Reportes en lenguaje natural y asistente del manual<br>`reports/QbeTraductorIa`, `ayuda/RedactorAyudaIa` | Convertir frases en consultas y redactar respuestas | Cuenta gratuita y formato compatible con OpenAI: cambiar de proveedor es cambiar tres variables*. Nunca genera SQL; si falla o llega a su límite, responde el intérprete local |
| [Stripe](https://stripe.com), en modo de pruebas | Suscripciones<br>`saas/service/StripePaymentService`, `pago-saas.ts` | Cobrar con tarjeta | La tarjeta no pasa por nuestro servidor y se pueden mostrar cobros sin dinero real* |
| [Link](https://www.link.com), de Stripe | Pantalla de pago<br>lo dibuja el formulario de tarjeta de Stripe | Guardar y autocompletar los datos de pago de quien paga | No lo elegimos ni lo programamos: Stripe lo activa solo, sin costo aparte. Se oculta con `disableLink` |
| [Cloud Run](https://cloud.google.com/run) | Producción<br>`nexomrp-backend`, `nexomrp-frontend`, `nexomrp-ia` | Ejecutar la API, la web y el servicio de IA | Se paga por solicitud y puede bajar a cero instancias |
| [Firebase Cloud Messaging](https://firebase.google.com/docs/cloud-messaging), API HTTP v1 | Avisos push (HU-46)<br>`notification/push/FcmEnviadorPush`, `mobile/lib/servicios/avisos.dart`, proyecto `grupo8-mrp-895d3` | Avisar al teléfono aunque la app esté cerrada | Gratis y nativo de Android. El backend se autentica con la cuenta de servicio de Cloud Run, sin una clave guardada; `google-services.json` se versiona porque solo trae identificadores públicos |
| [Cloud SQL](https://cloud.google.com/sql), PostgreSQL 17 | Producción<br>`nexomrp-db` (`db-f1-micro`, 10 GB) | Base de datos | Copias diarias durante siete días; el disco de Cloud Run se borra |
| [Cloud Storage](https://cloud.google.com/storage) | Bitácora y respaldos<br>`grupo8-mrp-bitacora`, `grupo8-mrp-respaldos` | Guardar la copia cifrada y los respaldos por empresa | Deben sobrevivir a un daño de la base o a un reinicio* |
| [Cloud Scheduler](https://cloud.google.com/scheduler) | Respaldos<br>`nexomrp-respaldos` | Dispararlos cada hora | Sin instancias activas, la tarea interna no corre |
| [Secret Manager](https://cloud.google.com/secret-manager) | Despliegue<br>diez secretos `nexomrp-*` | Guardar las claves de producción | Las credenciales no van en el código |
| [Artifact Registry](https://cloud.google.com/artifact-registry) | Despliegue<br>repositorio `nexomrp` | Guardar las imágenes de cada versión | Cloud Run despliega desde ahí* |
| [Workload Identity Federation](https://cloud.google.com/iam/docs/workload-identity-federation) | GitHub Actions<br>`deploy-gcp.yml`, `datos-demo.yml`, `e2e-web.yml` | Entrar a Google Cloud | Evita una clave JSON permanente |
| [Cloud Logging](https://cloud.google.com/logging) | Producción<br>`gcloud logging read` | Leer errores 5xx y 429 | Cloud Run deja ahí sus registros* |
| [GitHub](https://github.com) y [GitHub Actions](https://github.com/features/actions) | CI y despliegue<br>`.github/workflows/` | Probar, compilar, desplegar, cargar datos y recorrer la web | Cada push a `main` despliega sin pasos a mano |

## Backend (Java 25)

| Qué | En qué | Para qué | Por qué |
|---|---|---|---|
| [Spring Boot](https://spring.io/projects/spring-boot) 4.1.2 | Todo el backend<br>`backend/` | API REST | Monolito modular: transacciones consistentes y despliegue sencillo. La elección de Spring en sí no está escrita |
| Spring Data JPA con Hibernate | Entidades y repositorios<br>`config/tenant/TenantEntity` | Acceso a datos | `@TenantId` limita cada consulta a una empresa |
| Spring Security y OAuth2 Resource Server | Inicio de sesión y permisos<br>`config/SecurityConfig`, `auth/JwtTokenService` | JWT HS256, roles, permisos y BCrypt | Contraseñas solo como hash; la empresa sale del token, nunca de una cabecera |
| Bean Validation | Entradas de la API<br>DTO de cada módulo | Validar lo que llega | Rechaza datos inválidos antes de tocar la base* |
| [PostgreSQL](https://www.postgresql.org) (controlador) | Producción y perfil `postgres` | Base real: 17 en producción, 18.6 en local | Transacciones, disparadores y bloqueos, que usan el stock y la bitácora* |
| [Flyway](https://flywaydb.org) | Migraciones<br>`db/migration`, `V1` a `V63` (el Sprint 3 usa los números reservados a cada integrante) | Versionar el esquema | El esquema lo manda Flyway; Hibernate solo lo valida |
| Cloud SQL Socket Factory 1.30.2 | Conexión a la base<br>`DB_URL` en `deploy-gcp.yml` | Unir Cloud Run con Cloud SQL | Es el conector de Google para esa conexión* |
| [H2](https://h2database.com) y su consola | Desarrollo y pruebas<br>perfiles `local` y `test` | Trabajar sin instalar una base | En Cloud Run se perderían los datos |
| Actuator | Estado del servicio<br>`/actuator/health` | Saber si el servicio está sano | Lo consultan el despliegue y `compose.yaml` |
| Spring Mail | Recuperar contraseña<br>`auth/SmtpPasswordRecoveryEmailSender` | Enviar el correo | Opcional: sin SMTP se genera un enlace. **Apagado en producción** |
| [stripe-java](https://github.com/stripe/stripe-java) 33.4.2 | Pagos<br>`saas/service/StripePaymentService` | Crear y consultar cobros | SDK oficial de Stripe* |
| [Apache POI](https://poi.apache.org) 5.5.1 | Reportes<br>`reports/`, `saas/service/ReportePlataformaService` | Exportar a Excel | Libre y sin costo* |
| [OpenPDF](https://github.com/LibrePDF/OpenPDF) 2.4.0 | Reportes<br>`reports/`, `saas/service/ReportePlataformaService` | Exportar a PDF | Libre y sin costo* |
| HTTP y cifrado del JDK | IA, Cloud Storage y bitácora<br>`QbeTraductorIa`, `AlmacenamientoGcs`, `CifradorBitacora` | Llamar a servicios; AES-256-GCM y cadena SHA-256 | Requisito 3 (bitácora y caja negra). Sin SDK extra, el backend gasta menos memoria* |
| Spring Boot Test y Security Test | Pruebas<br>`backend/src/test` | 312 pruebas | Prueban la API con seguridad y empresa de verdad* |

## Frontend

| Qué | En qué | Para qué | Por qué |
|---|---|---|---|
| [Angular](https://angular.dev) 22, RxJS y TypeScript 6 | Toda la web<br>`frontend/` | La aplicación | Web separada de la API, que comparte con el celular. La elección de Angular en sí no está escrita |
| [PrimeNG](https://primeng.org) 22, PrimeIcons y `@primeuix/themes` | Toda la interfaz<br>`core/theme/nexo-preset.ts` | Tablas, diálogos, formularios, íconos y tema | Componentes listos, con un tema que sigue el color de cada empresa*. Usa la clave `PRIMEUI_LICENSE` |
| [Tailwind CSS](https://tailwindcss.com) 4 con PostCSS | Estilos<br>`styles.scss` y plantillas | Tokens de color | Siguen el color de la empresa y el modo oscuro |
| [ngx-translate](https://github.com/ngx-translate/core) 18 | Español e inglés<br>`public/i18n/es.json`, `en.json` | Cambiar de idioma del menú, la barra y el inicio de sesión | Requisito 5 |
| Diccionario de pantalla propio | Inglés en toda la web<br>`core/i18n/traduccion-pantalla.ts`, `public/i18n/textos.en.json`, `scripts/i18n/` | Traducir cada texto fijo y atributo con un `MutationObserver` | Requisito 5 sin reescribir más de cien plantillas: 2.388 de 2.394 textos, medidos por el extractor |
| Angular CDK (`drag-drop`) | Personalización<br>`personalizacion.ts` | Arrastrar | Requisito 5; es la utilidad de Angular para arrastrar* |
| [`@stripe/stripe-js`](https://github.com/stripe/stripe-js) | Pantalla de pago<br>`pago-saas.ts` | Formulario de tarjeta | Los datos van directo a Stripe* |
| [`qrcode`](https://www.npmjs.com/package/qrcode) | Pantalla de pago<br>`pago-saas.ts` | Dibujar el QR | Medio de pago habitual en Bolivia*. No hay conexión con el banco: se aprueba solo y se revisa después |
| [`@fontsource/open-sans`](https://fontsource.org/fonts/open-sans) | Toda la web<br>`styles.scss` | Letra Open Sans | Sale de nuestro dominio, sin Google Fonts, y cumple la política de seguridad* |
| [Web Speech API](https://developer.mozilla.org/docs/Web/API/Web_Speech_API) | Reportes por voz y Configuración<br>`core/voz/`, `asistente-voz.ts` | Dictar y leer en voz alta | Requisitos 4 y 5. Viene en el navegador, sin librería ni clave* |
| SVG propio | Tablero BI y gráfico de movimientos<br>`tablero-bi`, `movimientos-chart` | Gráficos | Sin librería de gráficos: menos peso y colores del tema* |
| [nginx](https://nginx.org) | Contenedor de la web<br>`frontend/nginx.conf` | Servir la web, pasar `/api` y poner cabeceras de seguridad | Imagen ligera, con web y API bajo un mismo dominio* |

## App móvil

| Qué | En qué | Para qué | Por qué |
|---|---|---|---|
| [Flutter](https://flutter.dev) 3.47 (Dart) | Toda la app<br>`mobile/` | App Android | Requisito 7; usa la misma API que la web. La elección de Flutter en sí no está escrita |
| [`http`](https://pub.dev/packages/http) | Conexión<br>`servicios/api.dart` | Llamar a la API | Paquete del equipo de Dart* |
| [`mobile_scanner`](https://pub.dev/packages/mobile_scanner) | Escáner<br>`pantallas/escaner.dart` | Leer códigos con la cámara | CameraX y ML Kit van dentro de la app, sin depender de Google Play Services |
| [`image_picker`](https://pub.dev/packages/image_picker) | Escáner<br>`pantallas/escaner.dart` | Leer un código desde una foto | Sirve con cámaras sin enfoque y emuladores sin cámara |
| [`flutter_secure_storage`](https://pub.dev/packages/flutter_secure_storage) | Sesión<br>`servicios/sesion.dart` | Guardarla cifrada | AES-GCM con llave en el Android Keystore, nunca en texto plano |
| [`firebase_core`](https://pub.dev/packages/firebase_core) 5.2 y [`firebase_messaging`](https://pub.dev/packages/firebase_messaging) 17.1 | Avisos push<br>`servicios/avisos.dart`, `MainActivity.kt` | Recibir avisos y registrar el teléfono | El canal de Android se crea en Kotlin: así no hace falta `flutter_local_notifications`, que pedía otro SDK de compilación |
| `flutter_localizations` | Toda la app<br>`main.dart` | Textos de Material en español de Bolivia (calendario, accesibilidad) | Viene con Flutter* |
| Micrófono del teclado | Preguntar<br>`pantallas/preguntar.dart` | Dictar la pregunta | No pide otro permiso |

## Pruebas, datos y automatización

| Qué | En qué | Para qué | Por qué |
|---|---|---|---|
| [Vitest](https://vitest.dev) y jsdom | Web<br>`frontend/src/**/*.spec.ts` | 286 pruebas | Es lo que usa el compilador de Angular para las pruebas* |
| `flutter_test` y `flutter_lints` | App<br>`mobile/test/` | 35 pruebas y análisis | Herramientas estándar de Flutter* |
| [ESLint](https://eslint.org), `angular-eslint` e `import-x` | Web<br>`frontend/eslint.config.js` | Revisar el código y las fronteras entre módulos | Impide que una pantalla importe lo que no le toca |
| [Prettier](https://prettier.io) | Web<br>`frontend/` | Dar un formato único | Evita diferencias de estilo entre integrantes* |
| [Playwright](https://playwright.dev) 1.56.1 | Recorrido de la web<br>`scripts/e2e-web/`, `scripts/verificacion/` | Recorrerla con cada cuenta, como una persona | Los fallos del proyecto casi nunca los ven las pruebas unitarias |
| [axe-core](https://github.com/dequelabs/axe-core) | Accesibilidad<br>`scripts/verificacion/accesibilidad.mjs` | Revisar WCAG 2.1 AA en claro y oscuro | Encuentra contrastes y nombres faltantes que a simple vista se escapan* |
| Python 3, solo biblioteca estándar | Datos de demostración y requisitos<br>`scripts/demo/`, `poblar-produccion.py`, `requisitos_api.py`, `scripts/i18n/` | Cargar empresas, comprobar por la API y medir el diccionario de inglés | Sin instalar nada, corre igual en local y en CI* |
| [FastAPI](https://fastapi.tiangolo.com) con Uvicorn | Servicio de IA (HU-34 a HU-36)<br>`servicio-ia/` | Pronóstico (Holt), parámetros sugeridos y anomalías | Los algoritmos están en Python puro, sin numpy: imagen pequeña y el mismo cálculo replicado en Java (`AlgoritmosLocales`) por si el servicio no responde |
| [Cloud SQL Auth Proxy](https://github.com/GoogleCloudPlatform/cloud-sql-proxy) 2.14 y `psql` | Datos de demostración<br>`datos-demo.yml`, `scripts/demo/sql.py` | Poner fechas pasadas y estados | La API fecha todo con el día de la carga, a propósito |
| [`cryptography`](https://cryptography.io) | Lector de la bitácora<br>`scripts/leer-bitacora.py` | Descifrar y verificar la copia | Está cifrada con AES-256-GCM |
| [`pypdf`](https://pypi.org/project/pypdf/) | Revisión de exportaciones<br>`scripts/verificacion/exportes.py` | Leer los PDF por dentro | Encontró fechas mal escritas que ninguna prueba veía |
| [Docker](https://www.docker.com) y Compose | Empaquetado y entorno local<br>`backend/Dockerfile`, `frontend/Dockerfile`, `compose.yaml` | Crear imágenes y levantar todo | Cloud Run ejecuta contenedores |
| `adb` y MEmu | App<br>pruebas de `mobile/` | Probar en teléfono real y emulador | `adb reverse` conecta con el backend local |

## Herramientas de desarrollo

| Qué | Para qué |
|---|---|
| JDK 25 y Maven Wrapper (`mvnw`) | Compilar y probar el backend |
| Node 24.21 y npm 11 | Compilar y probar la web |
| Flutter SDK 3.47 | Compilar y probar la app |
| Git, [GitHub CLI](https://cli.github.com) y [gcloud](https://cloud.google.com/sdk) | Versionar, abrir PR, correr flujos y consultar la nube |
| [Claude Code](https://claude.com/claude-code), con `AGENTS.md` y el skill `verificar-nexomrp` | Programar, revisar, probar y documentar sin perder el contexto |

## Apagado, sin usar o sin integrar

- **Correo SMTP:** el código está listo, pero en producción no está configurado; la recuperación de contraseña usa enlaces.
- **`pandas` y `openpyxl`:** solo los usa la librería de Python del requisito 4 (`scripts/analitica/`), integrada en el Sprint 3.
- **`cupertino_icons`:** quedó de la plantilla de Flutter y la app no lo usa.
- **Cloud Build:** el flujo de despliegue habilita su API, pero las imágenes se construyen con Docker dentro de GitHub Actions.
- **Servicio de IA sin URL:** si `ANALITICA_URL` está vacía o el servicio no responde, el backend calcula lo mismo en Java;
  la pantalla dice qué motor respondió.

# Sprint Especial (Sprint 2.5) — Plataforma SaaS

Tres semanas. Siete requisitos transversales del docente, comunes a todos los grupos. Enunciado
original en [requisitos-docente.txt](requisitos-docente.txt); DDL de referencia del esquema en
[../base-de-datos/db2.5.txt](../base-de-datos/db2.5.txt).

## Historias de usuario (documento del grupo, §10.4)

| HU | Requisito | Responsable | PHU |
|---|---|---|---:|
| HU-48 | Solución universal: SaaS, planes y suscripciones | Huarachi Layme Eva Maribel | 8 |
| HU-49 | Gestión de tres niveles de usuarios | Suarez Rosales Ivan Joel | 8 |
| HU-50 | Seguridad y auditoría forense (bitácora inmutable) | Yavita Cardozo Jose Daniel | 8 |
| HU-51 | Reportes avanzados, QBE y dashboard BI | Hidalgo Bruno Rodrigo Alberto | 8 |
| HU-52 | Personalización de interfaz y branding | Martinez Bonilla Daniel Efrain | 5 |
| HU-53 | Respaldo y restauración de datos | Pizarro Limpias Carlos | 8 |
| HU-54 | Escaneo óptico y hardware de planta | Pizarro Limpias Carlos | 4 |

## Estado (04/11/2026)

Las siete historias están en producción; cada paso es un PR `staging-main` → `main`, que despliega a Cloud Run. Falta integrar
la librería de Python del requisito 4. **Para presentar y probar:**
[ruta del Sprint 2 y el Sprint Especial](../entregables/ruta-sprint-2-y-especial.md). Últimos cambios:
[cambios-2026-11-04-plataforma.md](cambios-2026-11-04-plataforma.md).

| HU | Origen | Qué hay | Documento |
|---|---|---|---|
| HU-48 | `ev-H` + `staging-main` | Cuatro planes con capacidad y módulos crecientes (`V41`, tabla en [saas/bitacora-onboarding-y-modulos.md](saas/bitacora-onboarding-y-modulos.md#2-matriz-de-módulos-por-plan-de-suscripción)), registro con 14 días gratis y, si se eligió un plan de pago, paso directo al cobro (Stripe sandbox o QR con número de transacción, aprobado por el Super Admin), suscripción mensual o anual, aislamiento con `@TenantId`, "Mi suscripción" con el aviso de la solicitud pendiente, consola de empresas. El registro pide ciudad, correo y teléfono de la empresa (`V39`) | [saas/](saas/) |
| HU-49 | rama `ivan` | Super Admin, Admin y Usuario; el Super Admin administra la plataforma y no entra a los datos de las empresas | [niveles-usuario/hu49-tres-niveles-de-usuario.md](niveles-usuario/hu49-tres-niveles-de-usuario.md) |
| HU-50 | `staging-main` (no había código) | Filtro HTTP, cadena SHA-256 por empresa, tabla inmutable (`V37`), copia cifrada en Cloud Storage y lector en Python | [auditoria/hu50-bitacora-de-auditoria.md](auditoria/hu50-bitacora-de-auditoria.md) |
| HU-51 | `bruno` + `staging-main` | Catálogo de reportes, QBE en lenguaje natural (escrito o dictado, traducido por un modelo de lenguaje como Groq con intérprete local de respaldo) o con criterios manuales, consultas guardadas (`V35`), tablero BI, exportación Excel/CSV/PDF, pestaña del asistente de consultas por voz (solo con el plan Avanzado) reportes de la plataforma para el Super Admin y una librería de Python para análisis de datos (`scripts/analitica/`) | [reportes/reportes-avanzados-qbe-bi.md](reportes/reportes-avanzados-qbe-bi.md) y [reportes/libreria-python-analitica.md](reportes/libreria-python-analitica.md) |
| HU-52 | `Martinez`, portada; rediseñada en `staging-main` | Temas de color listos o propios, modo claro u oscuro en toda la aplicación, logo, idioma es/en y menú por empresa (`V36`) | [personalizacion/hu52-personalizacion-de-interfaz.md](personalizacion/hu52-personalizacion-de-interfaz.md) |
| HU-53 | `staging-main` (no había código) | Respaldos por empresa, totales o por módulo, restauración y respaldos automáticos según el plan (`V38`) | [respaldos/hu53-respaldo-y-restauracion.md](respaldos/hu53-respaldo-y-restauracion.md) |
| HU-54 | `staging-main` (no había código) | App Android (`mobile/`) según roles y plan, con escaneo de códigos de barras y QR; registra movimientos, artículos y pedidos, ejecuta el MRP y, para el Super Admin, aprueba pagos. Incluye la guía **Ayuda**, que responde "¿cómo hago…?" con los pasos del manual según el rol y el plan | [movil/hu54-app-movil-y-escaneo.md](movil/hu54-app-movil-y-escaneo.md) |

La interfaz no muestra etiquetas de proceso (HU, sprint): solo lo que usa el usuario.

**Manual de usuario** (punto 7 del enunciado): [../manual-usuario/README.md](../manual-usuario/README.md),
con un capítulo por nivel (Super Admin, Admin, Usuario), uno por módulo, la app móvil y los problemas
frecuentes. La guía de la app usa los mismos pasos.

Qué se cambió del 28 al 30/10 (planes, pagos, permisos, QBE con IA, manual, guía del celular),
por qué, en qué archivos y cómo seguir: [cambios-2026-10-28-al-30.md](cambios-2026-10-28-al-30.md).

Mejoras del 30/10 (consola del Super Admin con la ficha de cada empresa, ajuste de suscripciones,
miembros y bitácoras con clave; mejora de plan en dos pasos; Configuración y modo oscuro para todos;
asistente del manual con IA en la web y el celular; login nuevo y recuperación de contraseña
corregida; app sin "Servidor", con inicio, ayuda y ajustes; prueba en un teléfono real):
[cambios-2026-10-30-mejoras.md](cambios-2026-10-30-mejoras.md), con
[saas/consola-super-admin.md](saas/consola-super-admin.md) y
[ayuda/asistente-del-manual.md](ayuda/asistente-del-manual.md).

Los datos de demostración y el recorrido de la web con cada rol: [datos-de-demostracion.md](datos-de-demostracion.md).

## Migraciones

`V11__hu42_notificaciones.sql` y `V14__sprint2_5_saas.sql` conservan los nombres aplicados en
producción. Después: `V18`–`V34` (SaaS de `ev-H`), `V35` consultas QBE guardadas, `V36`
personalización, `V37` bitácora de auditoría, `V38` respaldos, `V39` contacto de la empresa, `V40` avance
de la copia cifrada de la bitácora, `V41` planes con más capacidad y beneficios y `V42` apariencia
propia de cada usuario (`usuario.tema_preferido`) y permiso `PERSONALIZACION_EDITAR`, y `V43` ajuste de la
suscripción en la auditoría de pagos, `V44` retira los privilegios sin efecto, `V45` hace editables los planes y crea los
ajustes de la plataforma, y `V46` pasa al formato 28/10/2026 las fechas de alertas y excepciones ya guardadas. Las bases
locales creadas con la numeración antigua de las ramas (`V11` SaaS / `V14` notificaciones) deben
recrearse.

## Verificación (28/10/2026, `staging-main`; actualizada el 30/10)

La más reciente, requisito por requisito y con los criterios de calidad, está en
[verificacion-requisitos-y-calidad.md](verificacion-requisitos-y-calidad.md).

| Qué | Resultado |
|---|---|
| Backend `./mvnw -B -ntp verify` | 30/10 (tras las mejoras): 270 pruebas, 0 fallos (las 3 de PostgreSQL se omiten sin `NEXOMRP_TEST_POSTGRES_*`; el 28/10 pasaron con esa base) |
| Frontend | 30/10 (tras las mejoras): 254/254 pruebas, compilación correcta, lint sin errores |
| Recorrido de la interfaz | Todas las pantallas como Admin (modo claro y oscuro, con sus pestañas y diálogos), Almacenero y Super Admin con Chrome sin ventana: sin errores en consola ni respuestas fallidas de la API |
| E2E de la API sobre PostgreSQL (Flyway V1–V39) | 89/89 con `scripts/e2e-sprint2.py` (Sprint 1 y 2, segunda empresa y aislamiento, niveles, contacto de empresa y reportes de la plataforma) |
| App móvil | `flutter analyze` sin problemas, 28/28 pruebas (30/10); probada en MEmu con Admin, Almacenero y Super Admin (depuración y release): movimientos, alta de artículos y pedidos, cancelación, ejecución del MRP, aprobación de un pago QR y la guía **Ayuda** por rol (claro y oscuro). El 30/10, en un teléfono real (TECNO KM4, Android 15) con los tres niveles |
| Cloud Storage | Bitácora cifrada leída y verificada con el lector en Python; respaldos y restauraciones contra el bucket real |
| Flujo de la presentación | Los siete puntos recorridos en local (hoy, [ruta](../entregables/ruta-sprint-2-y-especial.md), con su comprobación automática): registro con plan elegido y pago con tarjeta, pago por QR aprobado por el Super Admin, menús por nivel y rol propio, bitácora y su lector, reportes con faltantes y asistente por voz, respaldo y restauración de un módulo, y la app móvil con la empresa de demostración |

## Pendiente fuera del código

- **Cloud Scheduler** para los respaldos automáticos: activo desde el 03/11/2026 (`nexomrp-respaldos`). Para otro proyecto: habilitar la
  API y crear el job (comando en la guía de respaldos).
- Librería de Python para análisis de datos: integrada en el Sprint 3 (`scripts/analitica/`), con la corrida oficial vigente;
  ver [reportes/libreria-python-analitica.md](reportes/libreria-python-analitica.md).
- Fuera del alcance de este sprint: RLS de PostgreSQL (comentada en `V14`) y RBAC por
  componente de interfaz (tablas `formulario_vista` / `componente_ui` sin API).

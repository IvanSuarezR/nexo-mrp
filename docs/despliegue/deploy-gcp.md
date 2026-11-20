# Despliegue automatico en Google Cloud

El workflow `.github/workflows/deploy-gcp.yml` se ejecuta al hacer push a `main`. Ejecuta las pruebas del backend y la compilacion del frontend, publica las imagenes en Artifact Registry y despliega tres servicios Cloud Run: backend, frontend y, desde el Sprint 3, el servicio de IA. Al final comprueba el backend, el frontend y el proxy del frontend hacia el backend; si alguna comprobacion falla, el despliegue queda marcado como fallido.

La base PostgreSQL se crea una sola vez si no existe. En ejecuciones posteriores se reutiliza la instancia y se aplican las migraciones Flyway pendientes.

## Recursos

- Proyecto: `grupo8-mrp`
- Region: `us-central1`
- Cloud SQL: PostgreSQL 17, `db-f1-micro`, 10 GB, una zona, sin alta disponibilidad
- Cloud Run backend: minimo segun `CLOUD_RUN_MIN_INSTANCES` (0 o 1), maximo 1 instancia, 1 GiB, facturacion por solicitud
- Cloud Run frontend: minimo segun `CLOUD_RUN_MIN_INSTANCES` (0 o 1), maximo 2 instancias, 256 MiB, facturacion por solicitud
- Cloud Run `nexomrp-ia` (Sprint 3, `servicio-ia/`): 0 a 1 instancia, 512 MiB. Solo recibe series de numeros agregadas, sin
  datos de personas. Si su despliegue falla, el paso sigue y el backend calcula lo mismo en Java (`ANALITICA_URL` vacia)
- Artifact Registry: `nexomrp`

El backend usa 1 GiB desde el 04/11/2026. Con 512 MiB vivia al 90-99 % incluso en reposo y Cloud Run lo reinicio cinco veces en dos dias, con exportaciones o durante la carga de datos de demostracion; cada reinicio deja unos 18 s de espera. Despues de desplegar, revisa que no vuelva a pasar:

```bash
gcloud logging read 'resource.type="cloud_run_revision" AND textPayload:"Memory limit"' --project grupo8-mrp --limit 10
```

## Secretos de GitHub Actions

Configura solo estos secretos en **Settings > Secrets and variables > Actions**:

- `GCP_WORKLOAD_IDENTITY_PROVIDER`: `projects/354900214948/locations/global/workloadIdentityPools/github/providers/github-provider`
- `GCP_SERVICE_ACCOUNT`: `github-deployer@grupo8-mrp.iam.gserviceaccount.com`
- `STRIPE_SECRET_KEY`: clave Sandbox `sk_test_...` del backend
- `STRIPE_PUBLIC_KEY`: clave Sandbox publica `pk_test_...`
- `SUPER_ADMIN_EMAIL`: correo de la consola SUPER_ADMIN
- `SUPER_ADMIN_PASSWORD`: contrasena inicial de la consola SUPER_ADMIN, usada para sincronizar la credencial semilla
- `ASISTENTE_IA_API_KEY` (opcional): clave de Groq para traducir las consultas QBE con un modelo de
  lenguaje. El workflow la copia al secreto `nexomrp-asistente-ia-key` y, si ese secreto existe,
  despliega el backend con `ASISTENTE_IA_ENDPOINT=https://api.groq.com/openai` y
  `ASISTENTE_IA_MODELO=openai/gpt-oss-120b`. Sin ella, las consultas las interpreta el intérprete local.

Las contrasenas de PostgreSQL y de la cuenta administrativa, junto con el secreto JWT, se generan y almacenan en Google Secret Manager por el workflow. Los valores de Stripe y SUPER_ADMIN se copian desde los secretos de GitHub a Secret Manager en cada despliegue. La credencial semilla conocida de SUPER_ADMIN queda bloqueada por la migracion V30 y el backend la sincroniza desde el secreto al iniciar; si se cambia desde la aplicacion deja de sincronizarse. El backend se despliega con `STRIPE_MOCK_ENABLED=false` y `STRIPE_MOCK_ALLOWED=false`. No subas `.env`, claves JSON ni contrasenas al repositorio.

Para obtener la contrasena administrativa desde una terminal autenticada con acceso al proyecto:

```powershell
gcloud secrets versions access latest --secret=nexomrp-admin-password --project=grupo8-mrp
```

El usuario inicial es `admin@nexomrp.local`. El backend sincroniza esta cuenta con el secreto al iniciar. El pipeline comprueba el health del backend, el proxy del frontend y el login real de SUPER_ADMIN sin mostrar la contrasena ni el token.

La cuenta de servicio necesita permisos para Cloud Run Admin, Cloud SQL Admin, Artifact Registry Writer, Secret Manager Admin/Accessor, Cloud Build Editor y Service Account User. Workload Identity Federation es preferible a una clave JSON permanente.

## Bitacora y respaldos en Cloud Storage

| Recurso | Uso | Configuracion |
|---|---|---|
| `gs://grupo8-mrp-bitacora` | Bitacora de auditoria cifrada (AES-256-GCM) | `us-central1`, acceso uniforme, sin acceso publico, retencion de 30 dias (no se puede borrar ni sobrescribir antes) |
| `gs://grupo8-mrp-respaldos` | Respaldos por empresa (`.json.gz`) | `us-central1`, acceso uniforme, sin acceso publico, versionado |

El workflow crea, si faltan, los secretos `nexomrp-bitacora-clave` (clave AES de 256 bits) y
`nexomrp-respaldos-token` (token de Cloud Scheduler) y los entrega a Cloud Run como `BITACORA_CLAVE` y
`RESPALDOS_TOKEN_PROGRAMADOR`. La cuenta de Cloud Run (`354900214948-compute@developer.gserviceaccount.com`)
lee los secretos con `roles/secretmanager.secretAccessor` del proyecto y escribe en los buckets
(`objectCreator` en la bitacora, `objectAdmin` en respaldos).

- Leer la bitacora: `python scripts/leer-bitacora.py --bucket grupo8-mrp-bitacora` (guia en
  [../sprint-especial/auditoria/hu50-bitacora-de-auditoria.md](../sprint-especial/auditoria/hu50-bitacora-de-auditoria.md)).
- Respaldos automaticos con Cloud Run sin instancias activas: en produccion ya existe `nexomrp-respaldos`; en otro proyecto, crear el job de Cloud Scheduler descrito en
  [../sprint-especial/respaldos/hu53-respaldo-y-restauracion.md](../sprint-especial/respaldos/hu53-respaldo-y-restauracion.md)
  (requiere habilitar la API `cloudscheduler.googleapis.com`).

## Clave de acceso a las bitácoras

`BITACORA_CLAVE` cifra los archivos de la bitácora (AES-256, secreto `nexomrp-bitacora-clave`) y no cambia: si cambiara, los
archivos ya guardados no se podrían leer. Para presentar el proyecto, el despliegue pone además
`BITACORA_CLAVE_ACCESO=bitacora-demo-2026`, una clave fácil de escribir que también abre las bitácoras en la consola del
Super Admin (Plataforma › Bitácoras). Sin la cuenta del Super Admin no sirve de nada. Para quitarla, borra esa variable en
`deploy-gcp.yml`.

## Servicio de IA y avisos push (Sprint 3)

El workflow pone dos variables nuevas en el backend:

- `ANALITICA_URL`: la URL de `nexomrp-ia`, que acaba de desplegar. `GET /salud` responde `{"estado":"ok"}`.
- `FCM_PROYECTO`: el proyecto de Firebase, leido de `mobile/android/app/google-services.json` (`grupo8-mrp-895d3`). Es un
  proyecto distinto de `grupo8-mrp`.

El backend envia los avisos push con el token de su cuenta de servicio (`354900214948-compute@developer.gserviceaccount.com`),
y esa cuenta necesita permiso de envio **en el proyecto de Firebase**. Sin el, cada envio responde 403 y los avisos quedan solo
en la web y en la app; todo lo demas funciona igual. Se da una sola vez, desde una terminal autenticada como propietario:

```powershell
gcloud projects add-iam-policy-binding grupo8-mrp-895d3 --member="serviceAccount:354900214948-compute@developer.gserviceaccount.com" --role="roles/firebasecloudmessaging.admin" --condition=None
```

La API `fcm.googleapis.com` ya esta activa en los dos proyectos. Para ver si un envio fallo:
`gcloud logging read 'resource.type="cloud_run_revision" AND textPayload:"Firebase"' --project grupo8-mrp --limit 10`
(al arrancar dice "Avisos push con Firebase Cloud Messaging en el proyecto…"; un envio fallido, "Firebase respondió 403…").

## Si "Probar backend" falla en el despliegue y no en el CI

El orden de las clases de prueba depende del sistema de archivos de cada maquina, y en GitHub cambia de una corrida a otra.
Hasta el 20/11/2026 todos los contextos de Spring compartian una sola base H2 en memoria: una clase que dejaba filas rompia la
limpieza de otra, y un contexto que se cerraba vaciaba con `create-drop` la base de otro todavia en cache. El CI del PR
pasaba y el despliegue se detenia (PR #30 y #36). Desde entonces cada contexto tiene su propia base
(`jdbc:h2:mem:nexomrp-test-${random.uuid}` en `application-test.yml`), y las clases que comparten contexto borran al terminar
los articulos y saldos que crearon (`@AfterEach`), no solo al empezar. Al escribir una prueba nueva, haz lo mismo. Para
comprobar que la suite no depende del orden: `./mvnw test -Dsurefire.runOrder=reversealphabetical` y
`-Dsurefire.runOrder=random`.

## Cupo de GitHub Actions

El repositorio es privado y la cuenta usa el plan Free: 500 MB de artefactos, medidos por hora durante el mes (unos 360 GB-hora),
y 12 USD de computo, unos 2000 minutos de Linux a 0,006 USD. Sin metodo de pago, al agotarlo GitHub bloquea el uso hasta el mes
siguiente: sin computo no corre ningun flujo, tampoco el despliegue. La cache tiene su propio limite de 10 GB y no cuenta aqui.

| Flujo | Minutos medidos (noviembre de 2026) |
|---|---|
| Verificar integracion (backend, web y app, antes de separarlos) | 18 |
| Deploy Google Cloud | 15 |
| Recorrido de la web | 14 |
| Datos de demostracion | 6,5 |

- Consumo real: <https://github.com/settings/billing/usage>.
- Liberar artefactos: `python scripts/limpiar-artefactos.py --simular` muestra que borraria; sin `--simular`, borra todo salvo el mas reciente de cada tipo. Lo ya acumulado en el mes no se descuenta, y GitHub tarda de 6 a 12 horas en actualizar el uso.
- Para gastar menos, el CI no corre dos veces en el PR `staging-main` -> `main`, se salta si solo cambian documentos o scripts, la app se prueba aparte, el APK se guarda 3 dias y el recorrido 7.

## Costos aproximados

Durante las presentaciones del 12 y 13 de octubre de 2026, la variable de GitHub Actions `CLOUD_RUN_MIN_INSTANCES` vale `1` y Cloud Run mantiene una instancia de cada servicio lista. Ambos usan facturacion por solicitud: las instancias inactivas se cobran a la tarifa reducida de reposo. Con 1 vCPU y 1 GiB para el backend, la tarifa de reposo es aproximadamente **0,43 USD por dia antes de la capa gratuita**; con 1 vCPU y 256 MiB para el frontend es aproximadamente **0,27 USD por dia antes de la capa gratuita**. El cargo real depende de los creditos gratuitos disponibles y del trafico. Cloud Build y Artifact Registry tienen cuotas gratuitas pequenas, pero pueden cobrar si se exceden.

Cloud SQL no tiene una capa gratuita permanente. En `us-central1`, el computo de `db-f1-micro` cuesta aproximadamente **7,67 USD por 730 horas** y 10 GiB de SSD aproximadamente **3,40 USD por 730 horas**; las copias de seguridad y otros cargos son adicionales. La instancia actual tiene copias diarias activadas y conserva siete.

Despues de las presentaciones, esta programada una pausa para el **14 de octubre de 2026 a las 00:05 (America/La_Paz)**: cambia `CLOUD_RUN_MIN_INSTANCES` a `0`, reduce ambos servicios a cero instancias minimas y detiene Cloud SQL. Con la base detenida, el almacenamiento de 10 GiB SSD sigue costando aproximadamente **0,11 USD al dia**, mas copias y otros cargos. Para una nueva sesion de pruebas, inicia Cloud SQL, establece `CLOUD_RUN_MIN_INSTANCES=1` si quieres evitar arranques en frio y actualiza ambos servicios a `min=1`.

Para minimizar el gasto:

- Mantener una instancia de cada servicio durante la presentacion y cambiar `CLOUD_RUN_MIN_INSTANCES` a `0` cuando terminen las pruebas.
- No usar alta disponibilidad ni replicas.
- No crear bases nuevas en cada despliegue.
- Detener o eliminar la instancia Cloud SQL cuando no se use.
- Crear una alerta de presupuesto en Billing para el proyecto.

Si no se necesita acceder a la aplicacion durante un tiempo, se puede detener Cloud SQL manualmente para suspender el cargo de computo. Mientras este detenida, el backend no funcionara y el almacenamiento y las copias de seguridad seguiran generando cargos. Para detenerla desde una terminal autenticada:

```powershell
gcloud sql instances patch nexomrp-db --project=grupo8-mrp --activation-policy=NEVER
```

Para volver a iniciarla:

```powershell
gcloud sql instances patch nexomrp-db --project=grupo8-mrp --activation-policy=ALWAYS
```

Para mantener listos los dos servicios durante otra sesion de pruebas, desde una terminal autenticada en Google Cloud y GitHub:

```powershell
gh variable set CLOUD_RUN_MIN_INSTANCES --body '1'
gcloud run services update nexomrp-backend --project=grupo8-mrp --region=us-central1 --min=1 --cpu-throttling
gcloud run services update nexomrp-frontend --project=grupo8-mrp --region=us-central1 --min=1 --cpu-throttling
```

Inicia la base antes de volver a probar o desplegar la aplicacion. No la detengas si otras personas necesitan acceder al proyecto.

SQLite/H2 no se usa como fallback en Cloud Run porque el disco del contenedor es efimero. Podria perder datos o crear una base distinta en otra instancia. El fallback H2 queda disponible solo para desarrollo local.

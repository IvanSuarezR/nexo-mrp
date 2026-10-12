# Despliegue automatico en Google Cloud

El workflow `.github/workflows/deploy-gcp.yml` se ejecuta al hacer push a `main`. Ejecuta las pruebas del backend y la compilacion del frontend, publica ambas imagenes en Artifact Registry y despliega dos servicios Cloud Run. Al final comprueba el backend, el frontend y el proxy del frontend hacia el backend; si alguna comprobacion falla, el despliegue queda marcado como fallido.

La base PostgreSQL se crea una sola vez si no existe. En ejecuciones posteriores se reutiliza la instancia y se aplican las migraciones Flyway pendientes.

## Recursos

- Proyecto: `grupo8-mrp`
- Region: `us-central1`
- Cloud SQL: PostgreSQL 17, `db-f1-micro`, 10 GB, una zona, sin alta disponibilidad
- Cloud Run backend: minimo 0, maximo 1 instancia, 512 MiB
- Cloud Run frontend: minimo 0, maximo 1 instancia, 256 MiB
- Artifact Registry: `nexomrp`

## Secretos de GitHub Actions

Configura solo estos secretos en **Settings > Secrets and variables > Actions**:

- `GCP_WORKLOAD_IDENTITY_PROVIDER`: `projects/354900214948/locations/global/workloadIdentityPools/github/providers/github-provider`
- `GCP_SERVICE_ACCOUNT`: `github-deployer@grupo8-mrp.iam.gserviceaccount.com`

Las contrasenas de PostgreSQL y de la cuenta administrativa, junto con el secreto JWT, se generan y almacenan en Google Secret Manager por el workflow. No subas `.env`, claves JSON ni contrasenas al repositorio.

Para obtener la contrasena administrativa desde una terminal autenticada con acceso al proyecto:

```powershell
gcloud secrets versions access latest --secret=nexomrp-admin-password --project=grupo8-mrp
```

El usuario inicial es `admin@nexomrp.local`. El backend sincroniza esta cuenta con el secreto al iniciar, y el pipeline comprueba el login real a traves del frontend sin mostrar la contrasena ni el token.

La cuenta de servicio necesita permisos para Cloud Run Admin, Cloud SQL Admin, Artifact Registry Writer, Secret Manager Admin/Accessor, Cloud Build Editor y Service Account User. Workload Identity Federation es preferible a una clave JSON permanente.

## Costos aproximados

Cloud Run escala a cero cuando no hay trafico. El backend limita la compilacion JIT y distribuye sus dependencias en capas para intentar reducir el tiempo de arranque sin pagar por instancias inactivas. La primera visita tras un periodo sin uso aun puede tardar. Cloud Build y Artifact Registry tienen cuotas gratuitas pequenas, pero pueden cobrar si se exceden.

Cloud SQL no tiene una capa gratuita permanente. En `us-central1`, el computo de `db-f1-micro` cuesta aproximadamente **7,67 USD por 730 horas** y 10 GiB de SSD aproximadamente **3,40 USD por 730 horas**; las copias de seguridad y otros cargos son adicionales. La instancia actual tiene copias diarias activadas y conserva siete.

Para minimizar el gasto:

- Mantener `min=0` y `max=1` en Cloud Run mientras se priorice el costo.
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

Ejecuta el segundo comando antes de volver a probar o desplegar la aplicacion. No detengas la base si otras personas necesitan acceder al proyecto.

SQLite/H2 no se usa como fallback en Cloud Run porque el disco del contenedor es efimero. Podria perder datos o crear una base distinta en otra instancia. El fallback H2 queda disponible solo para desarrollo local.

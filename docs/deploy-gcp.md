# Despliegue automatico en Google Cloud

El workflow `.github/workflows/deploy-gcp.yml` se ejecuta al hacer push a `main`. Ejecuta las pruebas del backend y la compilacion del frontend, publica ambas imagenes en Artifact Registry y despliega dos servicios Cloud Run. Al final comprueba el backend, el frontend y el proxy del frontend hacia el backend; si alguna comprobacion falla, el despliegue queda marcado como fallido.

La base PostgreSQL se crea una sola vez si no existe. En ejecuciones posteriores se reutiliza la instancia y se aplican las migraciones Flyway pendientes.

## Recursos

- Proyecto: `grupo8-mrp`
- Region: `us-central1`
- Cloud SQL: PostgreSQL 17, `db-f1-micro`, 10 GB, una zona, sin alta disponibilidad
- Cloud Run backend: minimo 1, maximo 1 instancia, 512 MiB
- Cloud Run frontend: minimo 1, maximo 1 instancia, 256 MiB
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

Cloud Run mantiene una instancia activa de cada servicio para evitar la espera de arranque tras periodos sin trafico. Estas instancias generan cargos tambien cuando estan inactivas. Cloud Build y Artifact Registry tienen cuotas gratuitas pequenas, pero pueden cobrar si se exceden.

Cloud SQL no tiene una capa gratuita permanente. La instancia minima puede costar aproximadamente **10 a 30 USD al mes**, dependiendo de la region, edicion, almacenamiento y backups. El total real puede aumentar por trafico de red, almacenamiento y operaciones.

Para minimizar el gasto:

- Revisar el uso de Cloud Run y ajustar las instancias minimas si cambia la prioridad entre latencia y costo.
- No usar alta disponibilidad ni replicas.
- No crear bases nuevas en cada despliegue.
- Detener o eliminar la instancia Cloud SQL cuando no se use.
- Crear una alerta de presupuesto en Billing para el proyecto.

SQLite/H2 no se usa como fallback en Cloud Run porque el disco del contenedor es efimero. Podria perder datos o crear una base distinta en otra instancia. El fallback H2 queda disponible solo para desarrollo local.

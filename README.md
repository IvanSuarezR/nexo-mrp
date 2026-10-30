# NexoMRP

Sistema web para la planificación de requerimientos de materiales y producción en empresas manufactureras. Este repositorio contiene la base compartida del proyecto del Grupo 8: seguridad, usuarios, frontend, API, persistencia y automatización.

## Tecnologías

- Java 25 y Spring Boot 4.1.2
- Angular 22.2, PrimeNG 22.1 y TypeScript 6.0 (Angular 22 no admite TypeScript 7)
- Node.js 24.21 LTS
- PostgreSQL 18.6
- H2 para ejecución local sin Docker
- Maven Wrapper, Docker Compose y GitHub Actions

## Abrir y probar en Visual Studio Code

1. Abre esta carpeta en VS Code.
2. Instala las extensiones recomendadas cuando VS Code las solicite.
3. Presiona `Ctrl+Shift+P`, ejecuta **Tasks: Run Task** y selecciona `NexoMRP: Preparar entorno`.
4. Ejecuta las tareas `Backend: Ejecutar local` y `Frontend: Ejecutar` en terminales separadas. La tarea del backend usa PostgreSQL local (ver [Ejecución con PostgreSQL local](#ejecución-con-postgresql-local)); sin PostgreSQL usa la [ejecución manual con H2](#ejecución-manual-con-h2).
5. Abre <http://localhost:4200>.

## Ejecución manual con H2

Backend:

```powershell
cd backend
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

Frontend, en otra terminal:

```powershell
.\scripts\run-frontend.ps1
```

La API se publica en <http://localhost:8080>, la aplicación en <http://localhost:4200> y la consola H2 local en <http://localhost:8080/h2-console>.

Credenciales locales iniciales:

- Correo: `admin@nexomrp.local`
- Contraseña: `Admin123!`

El perfil local usa una base H2 guardada en `backend/data/`, por lo que no necesitas instalar PostgreSQL ni Docker para la primera prueba. Si esa base es de una versión anterior y el backend falla al arrancar, borra `backend/data/nexomrp.mv.db` para que se cree de nuevo. Cambia la contraseña inicial antes de utilizar el sistema fuera del equipo de desarrollo.

## Ejecución con PostgreSQL local

Es la forma de ver todo como en producción: Flyway aplica las migraciones al arrancar y el backend valida el esquema.

1. Copia `.env.example` como `.env` y completa la base (`POSTGRES_*`), `JWT_SECRET` y la cuenta `SUPER_ADMIN_*`.
2. Opcional: en `.env.verify.local` (ignorado por git) van las variables que solo valen en tu equipo y reemplazan a las del `.env`; por ejemplo `DB_URL` para usar otra base, `NEXO_ADMIN_*`, `BITACORA_CLAVE` para la copia cifrada de la bitácora, o `STRIPE_MOCK_ENABLED=true` y `STRIPE_MOCK_ALLOWED=true` para simular los pagos con tarjeta.
3. Ejecuta `.\scripts\run-backend.ps1` y, en otra terminal, `.\scripts\run-frontend.ps1`.

Los archivos de la bitácora y de los respaldos se guardan en `backend/data/almacenamiento/`; en Cloud Run van a Cloud Storage.

El despliegue automatico a Google Cloud y sus requisitos estan documentados en [docs/despliegue/deploy-gcp.md](docs/despliegue/deploy-gcp.md).

## Ejecución con PostgreSQL y Docker

1. Instala Docker Desktop.
2. Copia `.env.example` como `.env` y cambia las contraseñas.
3. Ejecuta:

```powershell
docker compose up --build
```

El frontend quedará disponible en <http://localhost:4200>. PostgreSQL se inicializa mediante Flyway y el backend valida el esquema al arrancar.

El ejemplo de Docker inicia Stripe en modo simulado (`STRIPE_MOCK_ENABLED=true` y `STRIPE_MOCK_ALLOWED=true`) y no procesa cargos; ese modo solo se permite en desarrollo local. Para probar Stripe Sandbox, reemplaza `STRIPE_SECRET_KEY` y `STRIPE_PUBLIC_KEY` en `.env` por claves `sk_test_...` y `pk_test_...`, y establece `STRIPE_MOCK_ENABLED=false` y `STRIPE_MOCK_ALLOWED=false`. El backend no convierte errores de Stripe en pagos simulados.

### Pagos SaaS: Stripe Sandbox y Transferencia/QR

- **`pk_test_...` (frontend):** pégala en `stripePublicKey` de `frontend/src/environments/environment.development.ts` (la usa `npm start`) y de `frontend/src/environments/environment.ts` (build de producción).
- **`sk_test_...` (backend):** variable de entorno `STRIPE_SECRET_KEY` (o `.env`), junto con `STRIPE_PUBLIC_KEY`, `STRIPE_MOCK_ENABLED=false` y `STRIPE_CURRENCY` (`usd` por defecto).
- **Datos bancarios del QR:** `PAGOS_BANCO`, `PAGOS_CUENTA`, `PAGOS_TITULAR`.

Prueba con tarjeta (`/registro-empresa` con un plan de pago, o *Mejorar plan*): elige "Tarjeta", usa `4242 4242 4242 4242`, MM/AA `12/28`, CVC `123`. El backend verifica que el `PaymentIntent` esté `succeeded` (un intent no se reutiliza).

Prueba con QR en el registro: elige "Transferencia Bancaria / QR", revisa el QR, los datos de cuenta y la glosa `NEXO-{NIT}-{PLAN}`, e ingresa un comprobante de al menos 6 caracteres alfanuméricos (p. ej. `TX-123456`). La suscripción queda en `PENDIENTE_VERIFICACION` y la empresa no puede operar hasta que un SUPER_ADMIN apruebe el pago. El plan GRATIS no solicita pago.

En *Mejorar plan* con QR o transferencia, el upgrade **no cambia el plan ni la vigencia actuales**: se crea una solicitud en `solicitud_upgrade` y el diálogo muestra "Solicitud enviada, pendiente de verificación". La pantalla *Mi suscripción* mantiene el plan vigente y muestra la solicitud pendiente. Con tarjeta el upgrade sigue siendo inmediato.

En la consola de tenants, el SUPER_ADMIN puede aprobar el comprobante inicial (la suscripción pasa a `ACTIVA/PAGADO` y renueva su vigencia) o rechazarlo con un motivo (`CANCELADA/RECHAZADO`). Para un upgrade pendiente, aprobarlo aplica el plan solicitado y renueva la vigencia; rechazarlo solo descarta la solicitud sin tocar la suscripción. Todas las acciones quedan registradas en `saas_pago_auditoria` con usuario, IP, estados anterior/nuevo y, cuando aplica, la solicitud de upgrade.

Para levantar solamente PostgreSQL y desarrollar las aplicaciones desde VS Code:

```powershell
docker compose up -d postgres
cd backend
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=postgres
```

## Pruebas

Ejecuta todas las verificaciones con:

```powershell
.\scripts\test-all.ps1
```

La comprobación ejecuta las pruebas de Spring, las pruebas de Angular y la compilación de producción del frontend.

## Organización del repositorio

```text
nexo-mrp/
├── backend/              API Spring Boot y migraciones
├── frontend/             Aplicación Angular
├── docs/                 Documentación por tema y por sprint/módulo (índice: docs/README.md)
├── scripts/              Preparación y ejecución local
├── .github/workflows/    Integración continua
├── .vscode/              Tareas y extensiones del equipo
└── compose.yaml          PostgreSQL y aplicación completa
```

La arquitectura comienza como un monolito modular. Cada área funcional se implementa en su propio paquete y puede evolucionar sin añadir la complejidad operativa de microservicios durante los primeros sprints.

Consulta [el índice de documentación](docs/README.md), [la arquitectura](docs/arquitectura/arquitectura.md), [la API inicial](docs/api/api-sprint1.md) y [las reglas de contribución](CONTRIBUTING.md) antes de agregar un módulo.


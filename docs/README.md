# Documentación de NexoMRP

Índice de la documentación técnica, ordenada por tema y por sprint. Las guías para agentes de IA y
contribuidores están en la raíz: [AGENTS.md](../AGENTS.md) y [CONTRIBUTING.md](../CONTRIBUTING.md).

Para quienes usan el sistema: el **[manual de usuario](manual-usuario/README.md)** (web y app
móvil, por nivel y por módulo).

Para presentar o explicar el proyecto: la **[ruta del Sprint 2 y el Sprint Especial](entregables/ruta-sprint-2-y-especial.md)**,
con las cuentas de ejemplo y qué mostrar en cada módulo. Para explicar qué usa el proyecto y por qué:
[tecnologías, servicios y herramientas](entregables/tecnologias-y-servicios.md).

Para retomar el trabajo (personas o asistentes de IA): [AGENTS.md](../AGENTS.md) y los últimos cambios:
[20/11](sprint-3/cambios-2026-11-20-sprint-3.md) (Sprint 3 completo),
[04/11](sprint-especial/cambios-2026-11-04-plataforma.md) (consola, plan Gratis, IA, empresa de ejemplo),
[03/11](sprint-especial/verificacion-requisitos-y-calidad.md) (verificación de requisitos y calidad),
[30/10](sprint-especial/cambios-2026-10-30-mejoras.md) y [28 al 30/10](sprint-especial/cambios-2026-10-28-al-30.md).
Para verificar un cambio: [scripts/verificacion/](../scripts/verificacion/README.md).

```text
docs/
├── arquitectura/        visión general, guía y mapa del frontend, modelo de datos
├── api/                 contratos REST
├── base-de-datos/       DDL de referencia del esquema 2.5 (y versiones históricas)
├── despliegue/          Google Cloud Run + Cloud SQL
├── manual-usuario/      manual de usuario: niveles, módulos, app móvil y problemas frecuentes
├── sprint-1/            planes y auditoría de cobertura del Sprint 1
├── sprint-2/            una carpeta por módulo (demanda, producción, mrp, compras, reportes)
├── sprint-especial/     requisitos SaaS del Sprint 2.5 y estado por HU
├── sprint-3/            cierre del alcance: reparto, tareas y un documento por módulo (compras, producción, ia...)
└── entregables/         ruta de presentación, tecnologías usadas y documentos .docx entregados al docente
```

## Arquitectura

- [arquitectura/arquitectura.md](arquitectura/arquitectura.md): monolito modular, módulos y reglas de seguridad.
- [arquitectura/frontend-guia.md](arquitectura/frontend-guia.md): **obligatoria** para cualquier
  vista nueva (estructura, fronteras, routing, stores, diseño, pruebas).
- [arquitectura/frontend-mapa.md](arquitectura/frontend-mapa.md): mapa de rutas, roles y endpoints del frontend.
- [arquitectura/modelo-datos.png](arquitectura/modelo-datos.png): diagrama del modelo de datos.

## API y base de datos

- [api/api-sprint1.md](api/api-sprint1.md): endpoints del Sprint 1. Los del Sprint 2 están en
  los documentos de cada HU dentro de [sprint-2/](sprint-2/README.md).
- [base-de-datos/db2.5.txt](base-de-datos/db2.5.txt): DDL de referencia del esquema SaaS 2.5. El
  esquema real lo mandan las migraciones de `backend/src/main/resources/db/migration/`.
- [base-de-datos/historico/](base-de-datos/historico/): versiones previas, solo como referencia.

## Despliegue e integración continua

- [despliegue/deploy-gcp.md](despliegue/deploy-gcp.md): pipeline `deploy-gcp.yml` (push a `main`), buckets
  de bitácora y respaldos.
- `.github/workflows/ci.yml`: en cada push a `staging-main` y en los PR hacia `staging-main` o `main`
  verifica el backend (`mvnw verify`), el frontend (pruebas y compilación) y la app móvil (análisis,
  pruebas y APK de release como artefacto).

## Aplicación móvil

- [sprint-especial/movil/hu54-app-movil-y-escaneo.md](sprint-especial/movil/hu54-app-movil-y-escaneo.md):
  app Android en Flutter (`mobile/`), menú según roles y plan, escaneo de códigos, guía de ayuda y
  cómo probarla.
- [manual-usuario/11-app-movil.md](manual-usuario/11-app-movil.md): uso de la app para el usuario final.

## Asistente del manual y consola del Super Admin

- [sprint-especial/ayuda/asistente-del-manual.md](sprint-especial/ayuda/asistente-del-manual.md):
  asistente de ayuda con IA en la web y el celular, cómo decide qué responder según nivel, permisos y
  plan, y cómo mantener sus temas.
- [sprint-especial/verificacion-requisitos-y-calidad.md](sprint-especial/verificacion-requisitos-y-calidad.md): cada requisito y cada característica de calidad, con lo probado y lo que falta.
- [sprint-especial/reportes/libreria-python-analitica.md](sprint-especial/reportes/libreria-python-analitica.md): librería de Python para
  analizar los reportes con pandas (`scripts/analitica/`).
- [sprint-especial/datos-de-demostracion.md](sprint-especial/datos-de-demostracion.md): las trece empresas de
  producción, cómo se genera su historia y el recorrido de la web con cada rol.
- [sprint-especial/saas/consola-super-admin.md](sprint-especial/saas/consola-super-admin.md): ficha de
  cada empresa, ajuste de la suscripción, miembros y bitácoras con la clave.

## Sprints

| Sprint | Índice | Contenido |
|---|---|---|
| Sprint 1 | [sprint-1/](sprint-1/) | planes de backend y seguridad, auditoría de cobertura (HU-01…13) |
| Sprint 2 | [sprint-2/README.md](sprint-2/README.md) | HU-16…25, 37, 38, 40 y 42 por módulo, bitácora de integración, verificación, [historia de la unificación de ramas](sprint-2/unificacion-ramas-historico.md) |
| Sprint Especial | [sprint-especial/README.md](sprint-especial/README.md) | HU-48…54 (SaaS, niveles de usuario, auditoría, BI, personalización, respaldos, escaneo) y el [guion de presentación](sprint-especial/guion-presentacion.md) |
| Sprint 3 | [sprint-3/README.md](sprint-3/README.md) | HU-09, 14, 15, 24, 26–36, 39, 45 y 46 y los requisitos 4 y 5: [compras](sprint-3/compras/hu26-29-ordenes-de-compra.md), [producción](sprint-3/produccion/hu30-33-ordenes-de-produccion.md), [lotes e inventario físico](sprint-3/inventario/hu14-15-lotes-e-inventario-fisico.md), [versiones de BOM y KPIs](sprint-3/bom-y-kpis/hu09-39-versiones-de-bom-y-kpis.md), [IA y simulación](sprint-3/ia/hu24-34-36-ia-y-simulacion.md), [celular: recepción y push](sprint-3/movil/hu45-46-recepcion-y-push.md), [inglés](sprint-3/idioma/requisito-5-ingles.md) y la [búsqueda con IA ampliada](sprint-especial/reportes/reportes-avanzados-qbe-bi.md#311-búsqueda-ampliada-sprint-3-20112026) |

## Convenciones para documentos nuevos

- Español, Markdown, nombre en minúsculas con guiones: `huNN-nombre-corto.md`.
- Ubicación: `docs/<sprint>/<módulo>/`. Si el módulo no existe, crea la carpeta.
- Enlaces relativos al repositorio; nunca rutas locales (`file:///C:/Users/...`).
- Actualiza el índice del sprint y, si cambia la estructura, este archivo.

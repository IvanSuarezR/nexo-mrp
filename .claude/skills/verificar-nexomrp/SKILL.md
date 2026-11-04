---
name: verificar-nexomrp
description: Cómo reproducir, arreglar y dar por terminado un cambio en NexoMRP sin dejar huecos. Úsalo antes de decir que algo funciona, al recibir un reporte de error, al tocar pantallas, planes, permisos, respaldos, reportes, la app móvil o los datos de demostración, y antes de abrir un PR a producción.
---

# Verificar NexoMRP

El usuario ya nos dijo "normalmente siempre fallas en detalles". Casi ningún fallo lo vio una prueba unitaria: los vio
una persona usando la pantalla. Cada lección de abajo salió de un error real.

## Regla general

**No digas "funciona" sin haberlo visto funcionar.** Si no lo probaste, dilo: "no lo probé". Las pruebas en verde no
prueban que la pantalla sirva.

## Al recibir un error

1. **Reprodúcelo antes de tocar código**, igual que la persona: su rol, su plan, su pantalla, sus pasos. Si no se
   reproduce, no inventes la causa.
2. Busca **todas** las causas, no la primera. El caso típico: "restaurar no cambia nada" tenía tres (pantalla que no
   recarga, tabla sin fila, choque de valor único).
3. Mira **qué componente pinta la pantalla** antes de arreglar: una vez se corrigió la tabla equivocada.
4. Convierte el error en una prueba que falle sin el arreglo.

## Antes de dar por terminado un cambio

- [ ] ¿Se ve bien a **1280 y 375 px**, en **claro y oscuro**? Con la barra de desplazamiento visible
      (`ignoreDefaultArgs: ['--hide-scrollbars']`): sin ella, una tabla "cabe" y luego no.
- [ ] ¿La usaste con **cada rol y plan** que la ve? Un plan sin el módulo, un rol de solo lectura, una empresa suspendida.
- [ ] ¿Llenaste el formulario, enviaste **vacío y mal**, y miraste el mensaje? ¿La pantalla se actualiza sin recargar?
- [ ] **Texto**: sin códigos internos (`SUPER_ADMIN`, `tenant_ui_config`), sin fechas `2026-11-04` ni números `1,505.00`
      (Bolivia: `04/11/2026` y `1.505,00`), sin palabras de programador (`backend`, `tenant`). Botones con verbo, tuteo y sin
      culpar al usuario.
- [ ] **Archivos**: abre el Excel, el PDF y el CSV y léelos (`exportes.py`). Que descarguen no dice nada: salían con fechas ISO,
      `5.0000` y hasta sin datos.
- [ ] **Mensajes guardados**: un texto que se arma en el backend y queda en la base (alertas, excepciones) sigue mal después de
      arreglar el código. Migra lo guardado.
- [ ] **Lo que el manual dice es lo que se ve**: si un paso nombra un botón, ese botón existe con ese nombre. Un ícono sin texto no
      se llama "Consultar ATP". Sigue los pasos del manual con la cuenta que dice.
- [ ] ¿Actualizaste el **manual** (`docs/manual-usuario/`), el **asistente** (`ayuda/web.json`) y, si existe en el celular,
      `mobile/assets/guia.json` copiado sobre `ayuda/movil.json`?
- [ ] ¿Lo documentaste en el `.md` del módulo?
- [ ] Si tocaste un **plan o sus módulos**: `SaasDataInitializer`, la migración, `scripts/demo/datos_empresas.py` (`modulos`),
      el manual (capítulo 2) y los textos de la web. El plan se decide por precio, no por nombre.
- [ ] Si agregaste un **permiso**: que un endpoint lo exija (`PermisosConEfectoTest` falla si no).
- [ ] Si cambió la **API que usa la app**: `flutter analyze && flutter test` y probarla en el teléfono.

## Herramientas

Todo en `scripts/verificacion/` (ver su README):

| Qué | Con qué |
|---|---|
| Requisitos del docente por API | `requisitos_api.py` |
| Consola del Super Admin y restauración, en el navegador | `consola_e2e.mjs` |
| Frases habladas contra la IA | `frases_ia.py` |
| Cada rol y pantalla, sin cambiar datos | `scripts/e2e-web/recorrido.mjs` (Actions › Recorrido de la web) |
| Formularios que sí guardan, solo en local | `scripts/e2e-web/flujos.mjs`, `flujos-guiados.mjs`, `barrido.mjs` |
| Cada descarga por dentro: fechas, números y datos | `exportes.py` |
| Accesibilidad en claro y oscuro | `accesibilidad.mjs` |
| Lo que promete la ruta de presentación, con cada cuenta | `scripts/e2e-web/ruta.mjs` (también en producción) |
| Las acciones en vivo de la ruta, en cadena, solo en local | `ruta_en_vivo.mjs` |

Backend: `./mvnw -B -ntp verify`. Los `*PostgresIntegrationTest` solo corren con `NEXOMRP_TEST_POSTGRES_URL`: córrelos si
tocas respaldos o migraciones, porque H2 no aplica restricciones `CHECK` ni dispara triggers.

## Trampas de esta máquina y del proyecto

- `networkidle` no espera lo que sale al pulsar: espera el elemento.
- Las pestañas de Reportes quedan en la página, ocultas: usa `:visible`, o el clic busca el botón de otra pestaña.
- `innerText` devuelve las mayúsculas de `text-transform`: compara sin distinguir mayúsculas.
- `fill()` no dispara el `p-inputNumber`: el total queda en 0 y el botón sigue apagado. Usa `pressSequentially` y `blur`.
- El perfil `test` tiene Flyway apagado: una migración rota solo se ve con PostgreSQL (`postgres`).
- `--max` de Cloud Run es el tope de todo el servicio: `--max 1` con relevo de instancia da 429 en el proxy.
- La CSP no deja script en línea: por eso `inlineCritical: false` en `angular.json`.
- El proveedor de IA limita por minuto: un `429` no es un error de la consulta.
- El presupuesto del frontend salta en 1 MB de inicial: no agrandes lo que no es perezoso.
- Una petición lenta no es un caso aislado hasta mirar los registros: busca `Memory limit` y `Started NexoMrp`. Si el backend
  se reinició, la web tarda 18 s y el backend solo anota lo que tardó después de arrancar.
- La app también habla con la nube: si el backend está dormido, la primera respuesta tarda hasta 23 s. Prueba las esperas
  largas con un servidor simulado y `adb reverse`, no solo con el backend local, que siempre está despierto.
- El recorrido corre en Linux, donde la letra monoespaciada ocupa cerca de un 10 % más que en Windows: mide las tablas justas
  también con `Courier New`.

## Producción

Antes del PR `staging-main` → `main`: skill `deploy-checklist` (migraciones y secretos). Después del despliegue: correr
**Datos de demostración** si cambió la carga, **Recorrido de la web**, y revisar `gcloud logging read` por 5xx, 429 y
`Memory limit`.
Nunca escribas claves reales en un formulario ni en un archivo: solo por nombre de variable.

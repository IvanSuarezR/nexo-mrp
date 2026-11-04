# Verificación

Pruebas que repiten lo que una persona comprobaría a mano. Se niegan a correr fuera de `localhost` las que cambian datos:
son para un backend local con PostgreSQL y la carga de demostración (`scripts/poblar-produccion.py`). Cómo usarlas al
terminar un cambio: skill `verificar-nexomrp` (`.claude/skills/`).

## Preparar

```bash
cd scripts && python -m demo.cuentas > /tmp/cuentas.json          # cuentas de ejemplo, con su correo y clave
export SUPER_ADMIN_EMAIL=... SUPER_ADMIN_PASSWORD=...             # las del backend local
mkdir -p /tmp/e2e && cd /tmp/e2e && npm init -y && npm i playwright && npx playwright install chromium
```

## Qué hay

| Archivo | Qué comprueba | Cómo |
|---|---|---|
| `requisitos_api.py` | Los 7 requisitos del Sprint Especial que se ven por la API: aislamiento entre empresas, tres niveles, permisos de roles propios, bitácora inmutable, respaldos, planes | `python requisitos_api.py /tmp/cuentas.json` |
| `consola_e2e.mjs` | La consola del Super Admin en el navegador: crea una empresa, edita sus datos y sus miembros, crea y retira un plan, publica un aviso; y restaura la personalización mirando que la pantalla cambie | Desde `/tmp/e2e`: `node <ruta>/consola_e2e.mjs carpeta-capturas` |
| `frases_ia.py` | 35 frases habladas contra el asistente de reportes: qué entendió y cuántas filas dio. Solo lee, así que sirve en local y en producción | `API=http://localhost:8080 python frases_ia.py` |
| `exportes.py` | Descarga cada reporte en Excel, PDF y CSV y lo lee por dentro: fechas sin formato, números en inglés, códigos internos, archivos sin datos. Solo lee | `pip install --target py pypdf`, luego `python exportes.py http://localhost:8080 salida` |
| `ruta_en_vivo.mjs` | Las acciones en vivo de la [ruta de presentación](../../docs/entregables/ruta-sprint-2-y-especial.md), en cadena: empresa nueva que mejora su plan, pedido, plan maestro, MRP, liberar, pegging hasta ese pedido, rol nuevo y restaurar un respaldo | `WEB=http://localhost:4200 node ruta_en_vivo.mjs capturas` |
| `accesibilidad.mjs` | WCAG 2.1 AA con axe-core en cada pantalla, en claro y oscuro, del Admin y del Super Admin. Solo lee | `npm i axe-core` junto a Playwright, luego `WEB=http://localhost:4200 node accesibilidad.mjs` |
| `sesion.mjs` | Ayuda de los anteriores: abre una sesión, fija tema y tamaño y anota errores | |

`frases_ia.py` usa el Admin de Muebles Chiquitanos; con otra cuenta, `NL_EMAIL` y `NL_CLAVE`. El proveedor de IA limita las
peticiones por minuto: por eso espera 15 s entre frases. Una respuesta sin título ("Resultado") la dio el intérprete local, no
el modelo: revisa la clave o el límite.

Otras pruebas en `scripts/e2e-web/`: `recorrido.mjs` (cada rol y pantalla, sin cambiar datos; también en **Actions › Recorrido
de la web**), `ruta.mjs` (lo que promete la ruta de presentación; también en ese flujo), `barrido.mjs`, `flujos.mjs` y `flujos-guiados.mjs` (formularios que sí guardan, solo en local).

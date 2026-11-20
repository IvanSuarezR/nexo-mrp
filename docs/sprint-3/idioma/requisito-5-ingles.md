# Requisito 5 — La web completa en inglés

Rama `feature/sp3-reportes-ia-e-idioma`. Antes, el idioma de **Personalización** solo cambiaba el menú, la barra superior, el
inicio de sesión y la propia Personalización (unos 104 textos, con claves de ngx-translate). Ahora cambia **toda la web**.

## Cómo funciona

- El Admin elige **Idioma predeterminado › English** en **Personalización** y guarda; vale para todo el equipo.
- Con el idioma en inglés, `TraduccionPantalla` (`frontend/src/app/core/i18n/`) carga `public/i18n/textos.en.json` y cambia en la
  pantalla cada texto fijo, y los atributos `placeholder`, `title`, `aria-label` y `alt`. Un `MutationObserver` hace lo mismo con
  lo que Angular dibuja después (diálogos, avisos, filas nuevas). Al volver al español restaura lo original.
- **Patrones con datos**: "Recepción {0} registrada" → "Receipt {0} recorded". Si el dato es otro texto conocido también se traduce.
  Un patrón demasiado general ("{0} de {1}") no se usa: traduciría datos de la empresa ("Biblioteca de cinco repisas").
- Los textos propios de PrimeNG (calendarios, listas vacías, paginador) cambian con `PRIMENG_EN`.
- **No se traducen**: los datos de la empresa (artículos, clientes, roles propios), lo que esté marcado `translate="no"` y los
  mensajes que arma el servidor (errores de validación, respuestas del asistente). Fechas y números siguen el formato boliviano.

## El diccionario

| Script | Para qué |
|---|---|
| `python scripts/i18n/extraer_textos.py` | Cobertura por carpeta: textos de las plantillas, de las interpolaciones (`'Guardando…'`), de los atributos y de los `.ts` que se muestran (avisos, estados, plantillas de texto) |
| `python scripts/i18n/extraer_textos.py --faltan [carpeta]` | Lista en JSON lo que falta traducir |
| `python scripts/i18n/agregar_traducciones.py lote.json` | Incorpora un lote `{"español": "English"}`; valida que las marcas `{0}` coincidan |

Estado al 20/11/2026: **2.388 de 2.394 textos** (2.171 textos y 220 patrones). Los 6 restantes no son de la interfaz (una cabecera
`Bearer`, un mensaje de consola, códigos de ejemplo). Al agregar una pantalla, corre el extractor, traduce lo que lista con
`--faltan` e incorpóralo: la prueba `traduccion-pantalla.spec.ts` revisa que no haya traducciones vacías ni marcas perdidas.

## Verificación

- `traduccion-pantalla.spec.ts`: textos exactos, patrones, el patrón demasiado general, la pantalla en inglés, lo que se dibuja
  después y la vuelta al español.
- En pantalla: con la empresa de ejemplo en inglés se recorrieron Personalización, Tablero, Órdenes de compra (también a 375 px),
  Órdenes de producción, Inventario físico e Inteligencia artificial; luego se volvió al español.

// Barrido: entra con cada cuenta, abre cada opción del menú y pulsa lo que no modifica datos.
// Anota respuestas de error, excepciones de la página, consola y botones sin nombre.
import { chromium } from 'playwright';
import { writeFileSync } from 'node:fs';

const WEB = (process.env.E2E_WEB_URL ?? 'http://localhost:4200').replace(/\/$/, '');
if (!/^https?:\/\/(localhost|127\.0\.0\.1)(:|$)/.test(WEB)) {
  console.error('Esta prueba modifica datos: solo corre contra una web local (E2E_WEB_URL).');
  process.exit(2);
}
const SALIDA = process.env.E2E_SALIDA ?? '.';
const SOLO = process.argv[2];

// Lo que cambia datos o cierra la sesión no se pulsa en este barrido.
const PELIGROSO = /eliminar|borrar|quitar|desactiv|activar|anular|cancelar|cerrar sesi|salir|restaur|rechaz|aprob|suspend|confirm|guardar|ejecutar|registrar|crear|pagar|restablec|revocar|enviar|consolidar|marcar|generar|respaldar|nuevo|nueva|agregar|añadir|calcular|mejorar|renovar|ajustar|subir|descartar|cambiar a modo|simular|actualizar plan|contratar|recalcular|verificar|sí,|aceptar/i;

const cuentas = [
  ['admin', process.env.DEMO_ADMIN_EMAIL, process.env.DEMO_ADMIN_PASSWORD],
  ['planificador', process.env.DEMO_PLANIFICADOR_EMAIL, process.env.DEMO_PLANIFICADOR_PASSWORD],
  ['almacenero', process.env.DEMO_ALMACENERO_EMAIL, process.env.DEMO_ALMACENERO_PASSWORD],
  ['comprador', process.env.DEMO_COMPRADOR_EMAIL, process.env.DEMO_COMPRADOR_PASSWORD],
  ['jefe', process.env.DEMO_JEFE_PRODUCCION_EMAIL, process.env.DEMO_JEFE_PRODUCCION_PASSWORD],
  ['superadmin', process.env.SUPER_ADMIN_EMAIL, process.env.SUPER_ADMIN_PASSWORD],
].filter(([e]) => !SOLO || SOLO.split(',').includes(e));

const hallazgos = [];
const resumen = {};
const navegador = await chromium.launch();

async function quieto(page, ms = 450) {
  await page.waitForTimeout(ms);
  await page.waitForLoadState('networkidle', { timeout: 2500 }).catch(() => {});
}

async function cerrarCapas(page) {
  for (let i = 0; i < 3; i++) {
    const hay = await page.locator('.p-dialog:visible, [role=dialog]:visible, .p-select-overlay:visible, .p-datepicker-panel:visible, .p-popover:visible, .p-menu-overlay:visible, .p-drawer:visible').count();
    if (!hay) return;
    await page.keyboard.press('Escape');
    await page.waitForTimeout(250);
  }
  // Un diálogo propio sin Escape: se cierra con su botón
  const cerrar = page.locator('[role=dialog] button[aria-label*="errar" i], .p-dialog-close-button').first();
  if (await cerrar.count()) await cerrar.click({ timeout: 1500 }).catch(() => {});
}

for (const [etiqueta, email, clave] of cuentas) {
  const contexto = await navegador.newContext({ viewport: { width: 1280, height: 950 }, acceptDownloads: true });
  const page = await contexto.newPage();
  let ruta = '/login';
  let accion = 'entrar';
  const anotar = (tipo, detalle) => {
    const h = { cuenta: etiqueta, ruta, accion, tipo, detalle: String(detalle).slice(0, 220) };
    hallazgos.push(h);
    console.log(`  [${tipo}] ${ruta} · ${accion}: ${h.detalle}`);
  };
  page.on('response', (r) => {
    const u = r.url().replace(WEB, '');
    if (r.status() >= 400 && u.startsWith('/api/')) anotar(`http-${r.status()}`, `${r.request().method()} ${decodeURIComponent(u)}`);
  });
  page.on('pageerror', (e) => anotar('excepcion', e.message));
  page.on('console', (m) => {
    if (m.type() !== 'error') return;
    const t = m.text();
    if (/Failed to load resource|license/i.test(t)) return;
    anotar('consola', t);
  });
  page.on('dialog', (d) => d.dismiss().catch(() => {}));

  await page.goto(`${WEB}/login`, { waitUntil: 'domcontentloaded', timeout: 120000 });
  await page.locator('#login-email').waitFor({ timeout: 90000 });
  await page.fill('#login-email', email);
  await page.fill('#login-password', clave);
  await page.click('button[type=submit]');
  await page.waitForFunction(() => !location.pathname.startsWith('/login'), null, { timeout: 60000 });
  await quieto(page, 1500);

  // Menú lateral
  const rutas = await page.evaluate(() => {
    const vistos = new Set();
    for (const a of document.querySelectorAll('aside a[href], nav a[href]')) {
      const h = a.getAttribute('href');
      if (h && h.startsWith('/') && !h.startsWith('/login')) vistos.add(h.split('?')[0]);
    }
    return [...vistos];
  });
  console.log(`${etiqueta}: ${rutas.length} rutas`);
  resumen[etiqueta] = { rutas: rutas.length, pulsados: 0, omitidos: 0, sinNombre: [] };

  for (ruta of rutas) {
    accion = 'abrir';
    await page.goto(`${WEB}${ruta}`, { waitUntil: 'domcontentloaded', timeout: 60000 }).catch((e) => anotar('navegacion', e.message));
    await quieto(page, 900);
    const yaPulsados = new Set();

    for (let vuelta = 0; vuelta < 60; vuelta++) {
      // Vuelve a leer los botones: pueden cambiar tras cada clic
      const candidatos = await page.evaluate(() => {
        const main = document.querySelector('main') ?? document.body;
        const lista = [];
        for (const el of main.querySelectorAll('button, [role=tab], a[href], p-select, .p-select, summary')) {
          const r = el.getBoundingClientRect();
          if (!r.width || !r.height) continue;
          if (el.closest('.p-select') && el.tagName !== 'P-SELECT' && !el.classList.contains('p-select')) continue;
          if (el.disabled || el.getAttribute('aria-disabled') === 'true') continue;
          const icono = el.querySelector('i')?.className ?? '';
          const texto = (el.getAttribute('aria-label') || el.getAttribute('title') || el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 60);
          const fila = el.closest('tbody tr');
          const clave = `${el.tagName}|${fila ? 'fila' : ''}|${fila ? (icono || texto.replace(/[0-9]/g, '#').slice(0, 16)) : texto}|${icono}`;
          lista.push({ clave, texto, icono, tag: el.tagName, href: el.getAttribute('href'), sinNombre: !texto });
          el.setAttribute('data-barrido', clave);
        }
        return lista;
      });
      const siguiente = candidatos.find((c) => !yaPulsados.has(c.clave));
      if (!siguiente) break;
      yaPulsados.add(siguiente.clave);
      if (siguiente.sinNombre) resumen[etiqueta].sinNombre.push(`${ruta}: ${siguiente.tag} ${siguiente.icono}`);
      if (PELIGROSO.test(siguiente.texto) || /pi-(trash|times|ban|power-off|check|save|sign-out|plus|upload|play)\b/.test(siguiente.icono)) {
        resumen[etiqueta].omitidos++;
        continue;
      }
      if (siguiente.href && (/^(https?:|mailto:|tel:)/.test(siguiente.href) || !siguiente.href.startsWith('/'))) continue;

      accion = `${siguiente.tag.toLowerCase()} "${siguiente.texto || siguiente.icono}"`;
      resumen[etiqueta].pulsados++;
      const objetivo = page.locator(`[data-barrido="${siguiente.clave.replace(/"/g, '\\"')}"]`).first();
      const antes = page.url();
      await objetivo.scrollIntoViewIfNeeded({ timeout: 1500 }).catch(() => {});
      await objetivo.click({ timeout: 2500 }).catch((e) => {
        if (!/intercepts pointer|Timeout/.test(e.message)) anotar('clic', e.message.split('\n')[0]);
      });
      await quieto(page);

      // Un desplegable abierto: se elige la segunda opción para probar el filtro
      const opciones = page.locator('.p-select-overlay [role=option]');
      if (await opciones.count()) {
        const n = await opciones.count();
        await opciones.nth(Math.min(1, n - 1)).click({ timeout: 2000 }).catch(() => {});
        await quieto(page);
      }
      await cerrarCapas(page);
      if (page.url() !== antes) {
        await page.goto(antes, { waitUntil: 'domcontentloaded' }).catch(() => {});
        await quieto(page, 700);
      }
    }
    accion = 'fin';
  }
  await contexto.close();
}
await navegador.close();
writeFileSync(`${SALIDA}/barrido.json`, JSON.stringify({ resumen, hallazgos }, null, 1));
console.log('\nResumen:', JSON.stringify(Object.fromEntries(Object.entries(resumen).map(([k, v]) => [k, { rutas: v.rutas, pulsados: v.pulsados, omitidos: v.omitidos, sinNombre: v.sinNombre.length }]))));
console.log('Hallazgos:', hallazgos.length);

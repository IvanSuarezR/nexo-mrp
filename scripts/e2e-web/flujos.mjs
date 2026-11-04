// Flujos que modifican datos, en la base temporal: abre cada "Nuevo…" y la edición de la primera fila,
// llena el formulario como una persona y lo envía. Busca desajustes entre la web y la API.
import { chromium } from 'playwright';
import { deMuebles } from './cuentas-ejemplo.mjs';
import { writeFileSync } from 'node:fs';

const WEB = (process.env.E2E_WEB_URL ?? 'http://localhost:4200').replace(/\/$/, '');
if (!/^https?:\/\/(localhost|127\.0\.0\.1)(:|$)/.test(WEB)) {
  console.error('Esta prueba modifica datos: solo corre contra una web local (E2E_WEB_URL).');
  process.exit(2);
}
const SALIDA = process.env.E2E_SALIDA ?? '.';
const SOLO_RUTA = process.argv[2];
const SELLO = String(Date.now()).slice(-6);

const ABRIR = /^(nuevo|nueva|registrar|agregar|crear|ejecutar|añadir)\b/i;
const ENVIAR = /^(guardar|crear|registrar|confirmar|ejecutar|agregar|actualizar|aplicar|añadir|enviar|sí)\b/i;
const resultados = [];
const navegador = await chromium.launch();
const contexto = await navegador.newContext({ viewport: { width: 1280, height: 950 } });
const page = await contexto.newPage();
let etiqueta = 'entrar';
let pedidos = [];
page.on('response', async (r) => {
  const u = r.url().replace(WEB, '');
  const m = r.request().method();
  if (!u.startsWith('/api/') || m === 'GET') return;
  let detalle = '';
  if (r.status() >= 400) {
    try { const j = await r.json(); detalle = j.message ?? j.detail ?? JSON.stringify(j).slice(0, 200); } catch { detalle = ''; }
  }
  pedidos.push({ m, u: decodeURIComponent(u).slice(0, 90), s: r.status(), detalle: String(detalle).slice(0, 260) });
});
page.on('pageerror', (e) => console.log(`  [excepción] ${etiqueta}: ${e.message.slice(0, 200)}`));
page.on('console', (m) => {
  if (m.type() === 'error' && !/Failed to load resource|license/i.test(m.text())) console.log(`  [consola] ${etiqueta}: ${m.text().slice(0, 200)}`);
});
page.on('dialog', (d) => d.accept().catch(() => {}));

async function quieto(ms = 500) {
  await page.waitForTimeout(ms);
  await page.waitForLoadState('networkidle', { timeout: 3000 }).catch(() => {});
}

async function llenar(zona, soloVacios) {
  const manana = new Date(Date.now() + 86400000 * 9);
  const iso = manana.toISOString().slice(0, 10);
  const controles = zona.locator('[formcontrolname], [ng-reflect-name], input:not([type=hidden]):not([type=checkbox]):not([type=radio]):not([type=file]), textarea, select, p-select');
  const total = await controles.count();
  const vistos = new Set();
  for (let i = 0; i < total; i++) {
    const c = controles.nth(i);
    if (!(await c.isVisible().catch(() => false))) continue;
    const info = await c.evaluate((el) => ({
      tag: el.tagName.toLowerCase(),
      nombre: el.getAttribute('formcontrolname') ?? el.getAttribute('name') ?? el.id ?? '',
      tipo: el.getAttribute('type') ?? '',
      valor: el.value ?? '',
      deshabilitado: el.disabled || el.getAttribute('aria-disabled') === 'true' || el.classList.contains('p-disabled'),
      dentroDeSelect: !!el.closest('p-select') && el.tagName !== 'P-SELECT',
      dentroDePrime: !!el.closest('p-inputnumber, p-datepicker') && el.tagName === 'INPUT',
      prime: el.tagName.startsWith('P-') ? el.tagName.toLowerCase() : '',
    })).catch(() => null);
    if (!info || info.deshabilitado || info.dentroDeSelect) continue;
    const clave = `${info.tag}|${info.nombre}|${i}`;
    if (vistos.has(clave)) continue;
    vistos.add(clave);
    const n = info.nombre.toLowerCase();
    try {
      if (info.tag === 'p-select') {
        const sel = c;
        const ya = (await sel.locator('.p-select-label').first().innerText().catch(() => '')).trim();
        if (soloVacios && ya && !/selecc|elige|elegir|todos|todas/i.test(ya)) continue;
        await sel.click({ timeout: 2000 });
        const op = page.locator('.p-select-overlay [role=option]:not([aria-disabled=true])');
        await op.first().waitFor({ timeout: 2500 }).catch(() => {});
        const k = await op.count();
        let elegida = -1;
        for (let j = 0; j < k; j++) {
          const t = (await op.nth(j).innerText()).trim();
          if (t && !/^selecc|^elige|^todos|^todas|^ninguno/i.test(t)) { elegida = j; break; }
        }
        if (elegida >= 0) await op.nth(elegida).click({ timeout: 2000 });
        else await page.keyboard.press('Escape');
        await page.waitForTimeout(250);
      } else if (info.tag === 'select') {
        const hay = await c.evaluate((el) => el.options.length);
        if (hay > 1) await c.selectOption({ index: 1 });
      } else if (info.tag === 'input' || info.tag === 'textarea') {
        if (soloVacios && info.valor) continue;
        if (info.tipo === 'date' || /fecha/.test(n)) {
          if (info.tipo === 'date') await c.fill(iso);
          else { await c.click(); await c.fill(`${String(manana.getDate()).padStart(2, '0')}/${String(manana.getMonth() + 1).padStart(2, '0')}/${manana.getFullYear()}`); await page.keyboard.press('Escape').catch(() => {}); }
        } else if (info.tipo === 'number' || info.dentroDePrime || /cantidad|precio|stock|lote|lead|plazo|consumo|semana|anio|año|merma|horizonte|tiempo|hora|retener|dias/.test(n)) {
          await c.click({ timeout: 1500 });
          await c.fill(/anio|año/.test(n) ? String(manana.getFullYear()) : /semana/.test(n) ? '50' : /merma/.test(n) ? '2' : '5');
          await c.blur();
        } else if (/mail|correo/.test(n) || info.tipo === 'email') {
          await c.fill(`flujo${SELLO}${i}@ejemplo.test`);
        } else if (/pass|clave|contras/.test(n) || info.tipo === 'password') {
          await c.fill(`Flujo-${SELLO}-Aa1!`);
        } else if (/tel|cel/.test(n)) {
          await c.fill('+591 70000000');
        } else if (/nombre|razon/.test(n) && /rol/.test(etiqueta)) {
          await c.fill(`ROL ${SELLO}`);
        } else if (/buscar|search|filtro/.test(n)) {
          continue;
        } else {
          await c.fill(`FL${SELLO}${i}`);
        }
      }
    } catch (e) {
      console.log(`  [control] ${etiqueta} · ${info.nombre || info.tag}: ${e.message.split('\n')[0].slice(0, 120)}`);
    }
  }
}

async function probar(ruta, nombre, abrir, soloVacios) {
  etiqueta = `${ruta} · ${nombre}`;
  pedidos = [];
  await abrir();
  await quieto(700);
  const dialogo = page.locator('.p-dialog:visible, [role=dialog]:visible').last();
  const hayDialogo = await dialogo.count();
  const zona = hayDialogo ? dialogo : page.locator('main');
  const urlAntes = page.url();

  // Líneas de detalle (pedido, BOM…)
  const lineas = zona.locator('button', { hasText: /agregar (l[ií]nea|componente|art[ií]culo|fila)|añadir (l[ií]nea|componente)/i }).first();
  if (await lineas.count()) { await lineas.click({ timeout: 1500 }).catch(() => {}); await quieto(300); }

  await llenar(zona, soloVacios);
  await page.waitForTimeout(250);

  const botones = zona.locator('button:visible');
  const k = await botones.count();
  let enviar = null;
  for (let i = k - 1; i >= 0; i--) {
    const b = botones.nth(i);
    const texto = (await b.innerText().catch(() => '')).trim();
    const tipo = await b.getAttribute('type').catch(() => '');
    if ((tipo === 'submit' || ENVIAR.test(texto)) && !/cancel|cerrar|volver/i.test(texto)) { enviar = b; break; }
  }
  if (!enviar) {
    resultados.push({ etiqueta, estado: 'sin-boton', pedidos: [...pedidos] });
    console.log(`${etiqueta}: sin botón de envío (${hayDialogo ? 'diálogo' : 'página'})`);
  } else {
    const inhabilitado = await enviar.isDisabled().catch(() => false);
    const texto = (await enviar.innerText().catch(() => '')).trim();
    await enviar.click({ timeout: 2500, force: false }).catch((e) => console.log(`  [clic] ${etiqueta}: ${e.message.split('\n')[0].slice(0, 120)}`));
    await quieto(1100);
    // Confirmaciones en dos pasos
    const conf = page.locator('.p-dialog:visible button:visible, [role=dialog]:visible button:visible').filter({ hasText: /^\s*(confirmar|sí|registrar movimiento|aceptar)\b/i }).first();
    if (await conf.count()) { await conf.click({ timeout: 1500 }).catch(() => {}); await quieto(900); }
    const errores = (await page.locator('.p-dialog:visible .text-red-500, .p-dialog:visible .text-danger, [role=dialog]:visible .text-red-500, main .text-red-500:visible, [role=alert]:visible, .p-toast-message-error').allInnerTexts().catch(() => [])).map((t) => t.trim()).filter(Boolean).slice(0, 4);
    const malos = pedidos.filter((p) => p.s >= 400);
    const buenos = pedidos.filter((p) => p.s < 400);
    const estado = malos.length ? 'ERROR' : buenos.length ? 'ok' : 'SIN-ENVIO';
    console.log(`${estado.padEnd(9)} ${etiqueta} [${texto}${inhabilitado ? ', inhabilitado' : ''}] ${buenos.map((p) => `${p.m} ${p.s}`).join(' ')}`);
    for (const p of malos) console.log(`    ${p.m} ${p.u} -> ${p.s}: ${p.detalle}`);
    if (estado !== 'ok' && errores.length) console.log(`    en pantalla: ${errores.join(' | ').slice(0, 300)}`);
    resultados.push({ etiqueta, estado, pedidos: [...pedidos], errores });
  }
  // Cierra lo que siga abierto
  for (let i = 0; i < 3; i++) {
    if (!(await page.locator('.p-dialog:visible, [role=dialog]:visible, .p-select-overlay:visible').count())) break;
    await page.keyboard.press('Escape');
    await page.waitForTimeout(250);
  }
  const cerrar = page.locator('.p-dialog:visible button, [role=dialog]:visible button').filter({ hasText: /cancelar|cerrar/i }).first();
  if (await cerrar.count()) await cerrar.click({ timeout: 1000 }).catch(() => {});
  if (!page.url().startsWith(urlAntes.split('?')[0])) await page.waitForTimeout(200);
}

await page.goto(`${WEB}/login`, { waitUntil: 'domcontentloaded', timeout: 120000 });
await page.locator('#login-email').waitFor({ timeout: 90000 });
await page.fill('#login-email', deMuebles('ADMINISTRADOR').email);
await page.fill('#login-password', deMuebles('ADMINISTRADOR').clave);
await page.click('button[type=submit]');
await page.waitForFunction(() => !location.pathname.startsWith('/login'), null, { timeout: 60000 });
await quieto(1500);
const rutas = await page.evaluate(() => [...new Set([...document.querySelectorAll('aside a[href], nav a[href]')].map((a) => a.getAttribute('href')).filter((h) => h && h.startsWith('/')).map((h) => h.split('?')[0]))]);

for (const ruta of rutas.filter((r) => !SOLO_RUTA || r.includes(SOLO_RUTA))) {
  await page.goto(`${WEB}${ruta}`, { waitUntil: 'domcontentloaded' });
  await quieto(1100);
  const acciones = await page.evaluate((patron) => {
    const re = new RegExp(patron, 'i');
    const main = document.querySelector('main');
    const t = [];
    for (const b of main?.querySelectorAll('button, a[href]') ?? []) {
      const r = b.getBoundingClientRect();
      if (!r.width || b.closest('tbody') || b.disabled) continue;
      const texto = b.textContent.replace(/\s+/g, ' ').trim();
      if (re.test(texto) && !t.includes(texto)) t.push(texto);
    }
    return t.slice(0, 4);
  }, ABRIR.source);
  for (const accion of acciones) {
    await page.goto(`${WEB}${ruta}`, { waitUntil: 'domcontentloaded' });
    await quieto(900);
    await probar(ruta, accion, async () => {
      await page.locator('main button:visible, main a[href]:visible').filter({ hasText: accion }).first().click({ timeout: 3000 }).catch((e) => console.log(`  [abrir] ${e.message.split('\n')[0].slice(0, 100)}`));
    }, false);
  }
  // Editar la primera fila sin cambiar nada: lo que el formulario manda tiene que ser aceptable
  await page.goto(`${WEB}${ruta}`, { waitUntil: 'domcontentloaded' });
  await quieto(900);
  const lapiz = page.locator('main tbody tr:first-child button:has(i.pi-pencil), main tbody tr:first-child button[aria-label*="ditar" i]').first();
  if (await lapiz.count()) {
    await probar(ruta, 'editar primera fila', async () => { await lapiz.click({ timeout: 2500 }).catch(() => {}); }, true);
  }
}
await navegador.close();
writeFileSync(`${SALIDA}/flujos.json`, JSON.stringify(resultados, null, 1));
const cuenta = resultados.reduce((a, r) => ({ ...a, [r.estado]: (a[r.estado] ?? 0) + 1 }), {});
console.log('Resumen', JSON.stringify(cuenta));

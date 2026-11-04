// Flujos guiados de los formularios que el relleno genérico no completó, y de las pantallas sin "Nuevo".
import { chromium } from 'playwright';
import { deMuebles } from './cuentas-ejemplo.mjs';

const WEB = (process.env.E2E_WEB_URL ?? 'http://localhost:4200').replace(/\/$/, '');
if (!/^https?:\/\/(localhost|127\.0\.0\.1)(:|$)/.test(WEB)) {
  console.error('Esta prueba modifica datos: solo corre contra una web local (E2E_WEB_URL).');
  process.exit(2);
}
const SALIDA = process.env.E2E_SALIDA ?? '.';
const SOLO = process.argv[2];
const SELLO = String(Date.now()).slice(-6);
const navegador = await chromium.launch();
const contexto = await navegador.newContext({ viewport: { width: 1280, height: 950 }, acceptDownloads: true });
const page = await contexto.newPage();
let nombreFlujo = '';
let pedidos = [];
const resumen = [];

page.on('response', async (r) => {
  const u = r.url().replace(WEB, '');
  const m = r.request().method();
  if (!u.startsWith('/api/')) return;
  if (m === 'GET' && r.status() < 400) return;
  let detalle = '';
  if (r.status() >= 400) {
    try { const j = await r.json(); detalle = j.message ?? j.detail ?? JSON.stringify(j).slice(0, 200); } catch { /* sin cuerpo */ }
  }
  pedidos.push({ m, u: decodeURIComponent(u).slice(0, 80), s: r.status(), detalle: String(detalle).slice(0, 240) });
});
page.on('pageerror', (e) => console.log(`  [excepción] ${nombreFlujo}: ${e.message.slice(0, 220)}`));
page.on('console', (m) => {
  if (m.type() === 'error' && !/Failed to load resource|license/i.test(m.text())) console.log(`  [consola] ${nombreFlujo}: ${m.text().slice(0, 220)}`);
});
page.on('dialog', (d) => d.accept().catch(() => {}));

const quieto = async (ms = 500) => {
  await page.waitForTimeout(ms);
  await page.waitForLoadState('networkidle', { timeout: 3000 }).catch(() => {});
};
const ir = async (ruta) => { await page.goto(`${WEB}${ruta}`, { waitUntil: 'domcontentloaded' }); await quieto(1000); };
const dialogo = () => page.locator('.p-dialog:visible, [role=dialog]:visible').last();
const boton = (zona, texto) => zona.locator('button:visible, a[href]:visible').filter({ hasText: texto }).first();

async function elegir(control, patron) {
  const tag = await control.evaluate((el) => el.tagName.toLowerCase());
  if (tag === 'select') {
    const n = await control.evaluate((el) => el.options.length);
    if (n > 1) await control.selectOption({ index: 1 });
    return;
  }
  await control.click({ timeout: 2500 });
  const op = page.locator('.p-select-overlay [role=option]:not([aria-disabled=true]), .p-autocomplete-overlay [role=option]');
  await op.first().waitFor({ timeout: 3000 }).catch(() => {});
  const n = await op.count();
  for (let i = 0; i < n; i++) {
    const t = (await op.nth(i).innerText()).trim();
    if (patron ? patron.test(t) : t && !/^selecc|^elige|^todos|^todas|^ninguno/i.test(t)) {
      await op.nth(i).click({ timeout: 2000 });
      await page.waitForTimeout(200);
      return;
    }
  }
  await page.keyboard.press('Escape');
}
async function numero(control, valor) {
  const input = (await control.evaluate((el) => el.tagName.toLowerCase())) === 'input' ? control : control.locator('input').first();
  await input.click({ timeout: 2000 });
  await input.fill(String(valor));
  await input.blur();
}
async function fecha(control, dias = 12) {
  const d = new Date(Date.now() + 86400000 * dias);
  const input = (await control.evaluate((el) => el.tagName.toLowerCase())) === 'input' ? control : control.locator('input').first();
  const tipo = await input.getAttribute('type');
  if (tipo === 'date') await input.fill(d.toISOString().slice(0, 10));
  else {
    await input.click();
    await input.fill(`${String(d.getDate()).padStart(2, '0')}/${String(d.getMonth() + 1).padStart(2, '0')}/${d.getFullYear()}`);
    await page.keyboard.press('Tab');
  }
}

async function flujo(nombre, pasos) {
  if (SOLO && !nombre.toLowerCase().includes(SOLO.toLowerCase())) return;
  nombreFlujo = nombre;
  pedidos = [];
  let fallo = '';
  try {
    await pasos();
    await quieto(900);
  } catch (e) {
    fallo = e.message.split('\n')[0].slice(0, 170);
  }
  const malos = pedidos.filter((p) => p.s >= 400);
  const escritos = pedidos.filter((p) => p.m !== 'GET' && p.s < 400);
  const estado = malos.length || fallo ? 'ERROR' : escritos.length ? 'ok' : 'SIN-ENVIO';
  console.log(`${estado.padEnd(9)} ${nombre}: ${escritos.map((p) => `${p.m} ${p.u.replace(/\/api/, '')} ${p.s}`).join(', ').slice(0, 170)}`);
  if (fallo) console.log(`    paso: ${fallo}`);
  for (const p of malos) console.log(`    ${p.m} ${p.u} -> ${p.s}: ${p.detalle}`);
  if (estado !== 'ok') {
    const errores = (await page.locator('.text-red-500:visible, .text-red-600:visible, .text-danger:visible, [role=alert]:visible').allInnerTexts().catch(() => [])).map((t) => t.trim()).filter((t) => t && t !== '*').slice(0, 4);
    if (errores.length) console.log(`    en pantalla: ${errores.join(' | ').slice(0, 280)}`);
    await page.screenshot({ path: `${SALIDA}/flujo-${nombre.replace(/[^a-z]/gi, '-').toLowerCase()}.png` }).catch(() => {});
  }
  resumen.push(estado);
  for (let i = 0; i < 3; i++) {
    if (!(await page.locator('.p-dialog:visible, [role=dialog]:visible, .p-select-overlay:visible').count())) break;
    await page.keyboard.press('Escape');
    await page.waitForTimeout(200);
  }
}

await page.goto(`${WEB}/login`, { waitUntil: 'domcontentloaded', timeout: 120000 });
await page.locator('#login-email').waitFor({ timeout: 90000 });
await page.fill('#login-email', deMuebles('ADMINISTRADOR').email);
await page.fill('#login-password', deMuebles('ADMINISTRADOR').clave);
await page.click('button[type=submit]');
await page.waitForFunction(() => !location.pathname.startsWith('/login'), null, { timeout: 60000 });
await quieto(1500);

await flujo('Nuevo rol', async () => {
  await ir('/roles-permisos');
  await boton(page.locator('main'), /nuevo rol/i).click();
  await quieto(400);
  const d = dialogo();
  const entradas = d.locator('input:visible, textarea:visible');
  await entradas.nth(0).fill(`ROL_${SELLO}`);
  await entradas.nth(0).blur();
  if ((await entradas.count()) > 1) await entradas.nth(1).fill('Rol creado por la prueba de flujos');
  await page.waitForTimeout(250);
  await boton(d, /crear rol/i).click({ timeout: 3000 });
});

await flujo('Calcular ABC', async () => {
  await ir('/articulos');
  await boton(page.locator('main'), /calcular abc/i).click();
  await quieto(300);
  await boton(dialogo(), /calcular/i).last().click({ timeout: 3000 });
  await quieto(1200);
  console.log('    aviso:', (await page.locator('.p-toast-detail').allInnerTexts()).join(' | ').slice(0, 160));
});

await flujo('Dia especial', async () => {
  await ir('/calendario-fabrica');
  await boton(page.locator('main'), /registrar/i).click();
  await quieto(400);
  const d = page.locator('body');
  await fecha(page.locator('[formcontrolname=fecha]').first(), 40);
  const motivo = page.locator('[formcontrolname=motivoNoLaborable]').first();
  if (await motivo.isVisible().catch(() => false)) await motivo.fill(`Feriado de prueba ${SELLO}`);
  await page.waitForTimeout(250);
  await page.locator('button:visible').filter({ hasText: /^\s*(guardar|registrar)/i }).last().click({ timeout: 3000 });
});

await flujo('Nueva estructura', async () => {
  await ir('/bom');
  await boton(page.locator('main'), /nueva estructura/i).click();
  await quieto(500);
  const d = dialogo();
  const selects = d.locator('p-select:visible, select:visible');
  await elegir(selects.nth(0), /^FL|PT-SIL-006/);
  await page.waitForTimeout(300);
  const agregar = d.locator('button:visible').filter({ hasText: /agregar|añadir/i }).first();
  if (await agregar.count()) await agregar.click();
  await page.waitForTimeout(300);
  const componentes = d.locator('tbody p-select:visible, tbody select:visible, [class*=linea] p-select:visible');
  if (await componentes.count()) await elegir(componentes.first(), /^MP-/);
  const numeros = d.locator('tbody input:visible');
  if (await numeros.count()) { await numeros.nth(0).fill('2'); await numeros.nth(0).blur(); }
  await page.waitForTimeout(250);
  await boton(d, /crear estructura/i).click({ timeout: 3000 });
});

let codigoPedido = '';
await flujo('Nuevo pedido', async () => {
  await ir('/produccion/pedidos-clientes');
  await boton(page.locator('main'), /nuevo pedido/i).click();
  await quieto(600);
  codigoPedido = `FL-${SELLO}`;
  const codigo = page.locator('[formcontrolname=codigoPedido]').first();
  if (await codigo.isEnabled().catch(() => false)) await codigo.fill(codigoPedido);
  await page.locator('[formcontrolname=cliente]').first().fill(`Cliente de prueba ${SELLO}`);
  await fecha(page.locator('[formcontrolname=fechaComprometida]').first(), 30);
  await elegir(page.locator('[formcontrolname=idArticulo]').first(), /^PT-/);
  await numero(page.locator('[formcontrolname=cantidad]').first(), 3);
  await page.waitForTimeout(300);
  await page.locator('main button:visible').filter({ hasText: /guardar y confirmar/i }).first().click({ timeout: 3000 });
});

await flujo('Editar pedido', async () => {
  await ir('/produccion/pedidos-clientes');
  await page.locator('main p-select').filter({ hasText: /todos los estados/i }).first().click({ timeout: 3000 });
  await page.locator('.p-select-overlay [role=option]').filter({ hasText: /borrador/i }).first().click({ timeout: 3000 });
  await quieto(500);
  const fila = page.locator('main tbody tr').filter({ hasText: /borrador/i }).first();
  await fila.locator('button:has(i.pi-pencil)').first().click({ timeout: 3000 });
  await quieto(500);
  const cliente = page.locator('[formcontrolname=cliente]').first();
  await cliente.fill(`${await cliente.inputValue()} `.trimEnd());
  const lineas = page.locator('[formcontrolname=idArticulo]');
  const guardar = page.locator('main button:visible').filter({ hasText: /guardar/i }).first();
  console.log(`    líneas: ${await lineas.count()}; guardar habilitado: ${await guardar.isEnabled().catch(() => 'no')}`);
  await guardar.click({ timeout: 3000 });
});

await flujo('Nuevo periodo MPS', async () => {
  await ir('/produccion/mps');
  await boton(page.locator('main'), /nuevo per[ií]odo/i).click();
  await quieto(500);
  const d = dialogo();
  await elegir(d.locator('[formcontrolname=idArticulo]').first(), /^PT-/);
  await numero(d.locator('[formcontrolname=anio]').first(), 2027);
  await numero(d.locator('[formcontrolname=semanaPeriodo]').first(), 40);
  await numero(d.locator('[formcontrolname=cantidadPronosticada]').first(), 10);
  await numero(d.locator('[formcontrolname=cantidadPedidosFirmes]').first(), 2);
  await numero(d.locator('[formcontrolname=cantidadMpsFinal]').first(), 10);
  await page.waitForTimeout(300);
  await boton(d, /guardar/i).click({ timeout: 3000 });
});

await flujo('Consolidar MPS', async () => {
  await ir('/produccion/mps');
  await boton(page.locator('main'), /consolidar/i).click({ timeout: 3000 });
  await quieto(500);
  await boton(dialogo(), /consolidar/i).last().click({ timeout: 3000 });
});

await flujo('Ejecutar MRP', async () => {
  await ir('/mrp/ejecucion');
  await boton(page.locator('main'), /ejecutar mrp/i).click();
  await quieto(500);
  const d = dialogo();
  const codigo = d.locator('[formcontrolname=codigo]').first();
  if (await codigo.count()) await codigo.fill(`SIM-${SELLO}`);
  await d.locator('[formcontrolname=observaciones]').first().fill('Corrida de la prueba de flujos').catch(() => {});
  await page.waitForTimeout(250);
  const iniciar = boton(d, /iniciar c[aá]lculo/i);
  console.log(`    iniciar habilitado: ${await iniciar.isEnabled().catch(() => 'no')}`);
  await iniciar.click({ timeout: 3000 });
  await quieto(5000);
});

await flujo('Politica de lote', async () => {
  await ir('/mrp/politicas-lote');
  await page.getByRole('button', { name: 'Configuración avanzada' }).first().click({ timeout: 3000 });
  await quieto(600);
  const d = dialogo();
  const guardar = (await d.count()) ? boton(d, /guardar/i) : page.locator('main tbody tr').first().locator('button').filter({ hasText: /guardar/i }).first();
  await guardar.click({ timeout: 3000 });
});

await flujo('Asociar articulo a proveedor', async () => {
  await ir('/compras/proveedores');
  const fila = page.locator('main tbody tr').first();
  await fila.locator('button[aria-label*="rt" i], button:has(i.pi-box), button:has(i.pi-list)').first().click({ timeout: 3000 });
  await quieto(600);
  const d = dialogo();
  await elegir(d.locator('[formcontrolname=idArticulo]').first(), /^CP-|^MP-/);
  const precio = d.locator('[formcontrolname=precioUnitario]').first();
  await numero(precio, 7.5);
  const plazo = d.locator('[formcontrolname=tiempoEntregaDias]').first();
  if (await plazo.count()) await numero(plazo, 4);
  await page.waitForTimeout(250);
  await boton(d, /agregar|asociar|guardar/i).click({ timeout: 3000 });
});

await flujo('Ubicacion de almacen', async () => {
  await ir('/inventario/almacenes');
  await page.locator('main tbody tr').first().locator('button:has(i.pi-map-marker), button:has(i.pi-sitemap), button[aria-label*="bicaci" i]').first().click({ timeout: 3000 });
  await quieto(500);
  const d = dialogo();
  await d.locator('input:visible').first().fill(`Estante ${SELLO}`);
  await page.waitForTimeout(250);
  await boton(d, /agregar|crear|guardar/i).click({ timeout: 3000 });
});

await flujo('Parametros', async () => {
  await ir('/parametros');
  const moneda = page.locator('#select-moneda');
  await moneda.selectOption('USD').catch(() => {});
  await page.waitForTimeout(250);
  await page.locator('main button:visible').filter({ hasText: /guardar/i }).first().click({ timeout: 3000 });
  await quieto(700);
  await moneda.selectOption('BOB').catch(() => {});
  await page.waitForTimeout(250);
  await page.locator('main button:visible').filter({ hasText: /guardar/i }).first().click({ timeout: 3000 });
});

await flujo('Personalizacion', async () => {
  await ir('/personalizacion');
  await page.locator('main button:visible').filter({ hasText: /Grafito/ }).first().click({ timeout: 3000 });
  await page.locator('button:visible').filter({ hasText: /guardar cambios/i }).first().click({ timeout: 3000 });
});

await flujo('Perfil', async () => {
  await ir('/perfil');
  const b = page.locator('main button:visible').filter({ hasText: /editar|guardar/i }).first();
  await b.click({ timeout: 3000 });
  await quieto(400);
  const g = page.locator('main button:visible, .p-dialog:visible button:visible').filter({ hasText: /guardar/i }).first();
  await g.click({ timeout: 3000 });
});

await flujo('Notificaciones', async () => {
  await ir('/notificaciones');
  await page.locator('main button:visible').filter({ hasText: /marcar/i }).first().click({ timeout: 3000 });
});

await flujo('Respaldo manual', async () => {
  await ir('/respaldos');
  await page.locator('main button:visible').filter({ hasText: /crear|generar|respaldar/i }).first().click({ timeout: 3000 });
  await quieto(600);
  const conf = dialogo();
  if (await conf.count()) await boton(conf, /crear|generar|confirmar|respaldar/i).click({ timeout: 2000 }).catch(() => {});
  await quieto(3000);
});

await flujo('Consulta QBE guardada', async () => {
  await ir('/reportes');
  await page.locator('main button:visible').filter({ hasText: /consultas qbe/i }).first().click({ timeout: 3000 });
  await quieto(700);
  const entrada = page.locator('main input:visible, main textarea:visible').first();
  await entrada.fill('materias primas compradas');
  await page.locator('main button:visible').filter({ hasText: /^\s*consultar/i }).first().click({ timeout: 3000 });
  await quieto(1500);
  await page.locator('main button:visible').filter({ hasText: /guardar/i }).first().click({ timeout: 3000 });
  await quieto(400);
  const nombre = page.locator('main input:visible, .p-dialog:visible input:visible').filter({ hasNot: page.locator('xx') }).last();
  await nombre.fill(`Consulta ${SELLO}`);
  await page.locator('main button:visible, .p-dialog:visible button:visible').filter({ hasText: /guardar/i }).last().click({ timeout: 3000 });
  await quieto(600);
  for (const formato of [/^\s*excel/i, /^\s*pdf/i]) {
    await page.locator('main button:visible').filter({ hasText: formato }).first().click({ timeout: 3000 }).catch(() => console.log('    sin botón', formato));
    await quieto(1000);
  }
});

await navegador.close();
console.log('Resumen', JSON.stringify(resumen.reduce((a, e) => ({ ...a, [e]: (a[e] ?? 0) + 1 }), {})));

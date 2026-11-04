// WCAG 2.1 AA con axe-core en cada pantalla, en claro y oscuro: Admin de la empresa de ejemplo y, si hay credenciales, Super Admin.
// Uso, desde una carpeta con playwright y axe-core: WEB=http://localhost:4200 node accesibilidad.mjs
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';

const requerir = createRequire(path.join(process.cwd(), 'noop.js'));
const { chromium } = requerir('playwright');
const axe = fs.readFileSync(requerir.resolve('axe-core/axe.min.js'), 'utf8');
const WEB = process.env.WEB ?? 'http://localhost:4200';

const CUENTAS = [
  {
    email: 'rosa.justiniano@muebleschiquitanos.test', clave: '12345678',
    rutas: ['/dashboard', '/users', '/roles-permisos', '/bitacora', '/respaldos', '/parametros', '/personalizacion', '/configuracion',
      '/calendario-fabrica', '/administracion/suscripcion', '/articulos', '/bom', '/compras/proveedores', '/inventario/almacenes',
      '/inventario/saldos', '/produccion/pedidos-clientes', '/produccion/mps', '/produccion/mps/atp', '/mrp/ejecucion',
      '/mrp/politicas-lote', '/mrp/pegging', '/reportes', '/notificaciones'],
  },
];
if (process.env.SUPER_ADMIN_EMAIL) {
  CUENTAS.push({
    email: process.env.SUPER_ADMIN_EMAIL, clave: process.env.SUPER_ADMIN_PASSWORD,
    rutas: ['/saas-admin/tenants', '/saas-admin/planes', '/saas-admin/pagos', '/saas-admin/bitacoras', '/saas-admin/ajustes', '/users'],
  });
}

let total = 0;
const navegador = await chromium.launch();
for (const cuenta of CUENTAS) {
  for (const tema of ['claro', 'oscuro']) {
    const contexto = await navegador.newContext({ viewport: { width: 1280, height: 900 } });
    const page = await contexto.newPage();
    await page.goto(`${WEB}/login`, { waitUntil: 'domcontentloaded', timeout: 120000 });
    await page.locator('#login-email').waitFor({ timeout: 90000 });
    await page.fill('#login-email', cuenta.email);
    await page.fill('#login-password', cuenta.clave);
    await page.click('button[type=submit]');
    await page.waitForFunction(() => !location.pathname.startsWith('/login'), null, { timeout: 60000 });
    await page.waitForTimeout(1200);
    const boton = page.locator(`button[aria-label="Cambiar a modo ${tema}"]`).first();
    if (await boton.count()) await boton.click();

    const hallazgos = {};
    for (const ruta of cuenta.rutas) {
      await page.goto(`${WEB}${ruta}`, { waitUntil: 'domcontentloaded' });
      await page.waitForLoadState('networkidle', { timeout: 15000 }).catch(() => {});
      await page.waitForTimeout(600);
      await page.evaluate(axe);
      const fallas = await page.evaluate(async () => {
        const r = await window.axe.run(document.querySelector('main') ?? document.body, { runOnly: ['wcag2a', 'wcag2aa', 'wcag21aa'] });
        return r.violations.map((v) => ({ id: v.id, nodos: v.nodes.length, ejemplo: v.nodes[0].html.slice(0, 110), detalle: (v.nodes[0].failureSummary ?? '').slice(0, 170) }));
      });
      for (const f of fallas) {
        hallazgos[f.id] ??= { nodos: 0, rutas: [], ejemplo: f.ejemplo, detalle: f.detalle };
        hallazgos[f.id].nodos += f.nodos;
        hallazgos[f.id].rutas.push(ruta);
      }
    }
    const reglas = Object.keys(hallazgos).length;
    total += reglas;
    console.log(`${cuenta.email.split('@')[0]} en ${tema}: ${cuenta.rutas.length} pantallas, ${reglas} reglas incumplidas`);
    for (const [id, h] of Object.entries(hallazgos)) {
      console.log(`  ${id} x${h.nodos} ${h.rutas.slice(0, 5).join(' ')}\n    ${h.ejemplo}\n    ${h.detalle.replace(/\s+/g, ' ')}`);
    }
    // Quien corre la prueba no deja a la cuenta en otro modo.
    const volver = page.locator('button[aria-label="Cambiar a modo claro"]').first();
    if (tema === 'oscuro' && await volver.count()) await volver.click();
    await page.waitForTimeout(500);
    await contexto.close();
  }
}
await navegador.close();
process.exit(total ? 1 : 0);

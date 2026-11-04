// Ayuda para las pruebas locales: abre una sesión de prueba y anota errores. Solo contra localhost.
import path from 'node:path';
import { createRequire } from 'node:module';

// Playwright se instala aparte (ver README), sin tocar el package.json del frontend.
const { chromium } = createRequire(path.join(process.cwd(), 'noop.js'))('playwright');

export const WEB = process.env.WEB ?? 'http://localhost:4200';
if (!/localhost|127\.0\.0\.1/.test(WEB)) throw new Error('Solo contra local');

export async function abrir({ email, clave, ancho = 1280, alto = 800, tema = 'claro', permisos = [] } = {}) {
  const navegador = await chromium.launch({ ignoreDefaultArgs: ['--hide-scrollbars'] });
  const contexto = await navegador.newContext({ viewport: { width: 1280, height: 800 }, acceptDownloads: true, permissions: permisos });
  const page = await contexto.newPage();
  const errores = [];
  page.on('console', (m) => m.type() === 'error' && errores.push(m.text().slice(0, 200)));
  page.on('response', (r) => r.status() >= 400 && errores.push(`${r.status()} ${r.request().method()} ${r.url().replace(WEB, '')}`));
  page.on('pageerror', (e) => errores.push(e.message.slice(0, 200)));
  if (email) {
    await page.goto(`${WEB}/login`, { waitUntil: 'domcontentloaded', timeout: 180000 });
    await page.locator('#login-email').waitFor({ timeout: 120000 });
    await page.fill('#login-email', email);
    await page.fill('#login-password', clave);
    await page.click('button[type=submit]');
    await page.waitForFunction(() => !location.pathname.startsWith('/login'), null, { timeout: 60000 });
    await page.waitForTimeout(1200);
  }
  const cambiarTema = async (destino = tema) => {
    await page.evaluate((d) => {
      try { localStorage.setItem('nexo-tema', d === 'oscuro' ? 'OSCURO' : 'CLARO'); } catch {}
    }, destino);
    const boton = page.locator(`button[aria-label="Cambiar a modo ${destino}"]`).first();
    if (await boton.count()) await boton.click().catch(() => {});
    await page.waitForTimeout(200);
  };
  if (email) await cambiarTema(tema);
  await page.setViewportSize({ width: ancho, height: alto });
  const ir = async (ruta, espera = 1500) => {
    await page.goto(`${WEB}${ruta}`, { waitUntil: 'domcontentloaded', timeout: 90000 });
    await page.waitForTimeout(espera);
  };
  const desborde = () => page.evaluate(() => {
    const r = document.scrollingElement;
    const m = document.querySelector('main') ?? r;
    return Math.max(r.scrollWidth - r.clientWidth, m.scrollWidth - m.clientWidth);
  });
  return { navegador, contexto, page, errores, ir, desborde, cambiarTema };
}

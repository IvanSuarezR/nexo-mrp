/**
 * Recorrido de la web desplegada desde afuera, con un navegador real y cada rol de la demostración.
 *
 * Entra con cada cuenta, abre todas las pantallas de su menú y cada pestaña, y anota lo que un usuario notaría:
 * respuestas de error de la API, peticiones lentas, errores de la consola, tablas vacías, desbordes en el celular,
 * tablas y botones que no caben a 1280 px y textos que no deberían verse ("undefined", códigos internos). Deja capturas
 * a 1280 y 375 px, en claro y en oscuro.
 * No crea ni cambia datos: abre los formularios y los cierra sin guardar.
 *
 * Las credenciales salen de las variables de entorno y nunca se imprimen (ver scripts/demo/cuentas.py):
 *   SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD
 *   E2E_BITACORA_CLAVE   opcional: abre las bitácoras con clave del Super Admin
 *   E2E_SOLO             opcional: expresión regular con las cuentas a recorrer
 *
 * Uso: E2E_WEB_URL=https://... E2E_CUENTAS=cuentas.json E2E_SALIDA=salida node recorrido.mjs
 */
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';

// Playwright se instala en la corrida (NODE_PATH o carpeta actual), sin tocar el package.json del frontend.
const requerir = createRequire(path.join(process.cwd(), 'noop.js'));
const { chromium } = requerir('playwright');

const WEB = (process.env.E2E_WEB_URL ?? 'http://localhost:4200').replace(/\/$/, '');
const SALIDA = process.env.E2E_SALIDA ?? 'e2e-salida';
const CUENTAS = JSON.parse(fs.readFileSync(process.env.E2E_CUENTAS ?? 'cuentas.json', 'utf8'));
const CAPTURAS = path.join(SALIDA, 'capturas');
const SOLO = process.env.E2E_SOLO ? new RegExp(process.env.E2E_SOLO) : null;
fs.mkdirSync(CAPTURAS, { recursive: true });

const ESCRITORIO = { width: 1280, height: 800 };
const CELULAR = { width: 375, height: 812 };
const TEXTOS_PROHIBIDOS = [
  /\bundefined\b/, /\bNaN\b/, /\[object Object\]/, /Invalid Date/, /\{\{/, /\bHU-\d+/, /\bSprint\b/,
  /\b(MENU|NAVBAR|LOGIN|DASHBOARD|COMMON)\.[A-Za-z]/,
  /\b[A-Z]{2,}(?:_[A-Z]+)+\b/, // códigos: EN_PRODUCCION, ROLE_ADMIN
  /\b[a-z]{3,}[A-Z][a-z]+\b/, // nombres de campos: clasificacionAbc, leadTime
  /(?<![/\w-])(backend|frontend|endpoint|payload|tenant)\b/i, // palabras de programador (la bitácora muestra rutas: /api/tenant)
  /\b20\d{2}-\d{2}-\d{2}\b/, // fechas sin formato: en Bolivia, 04/11/2026
  /\b\d{1,3},\d{3}\.\d{1,2}\b/, // números en formato inglés: en Bolivia, 1.505,00
];
const TEXTOS_VACIO = /(no hay |sin datos|sin registros|sin resultados|todavía no|aún no)/i;
const PETICION_LENTA_MS = 8000;

const resultado = { web: WEB, inicio: new Date().toISOString(), cuentas: [], problemas: [] };
let numeroCaptura = 0;

function nombreArchivo(texto) {
  return texto.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '').slice(0, 90);
}

function anotar(cuenta, pantalla, tipo, detalle) {
  resultado.problemas.push({ cuenta, pantalla, tipo, detalle: String(detalle).slice(0, 300) });
}

class Sesion {
  constructor(navegador, etiqueta, opciones = {}) {
    this.navegador = navegador;
    this.etiqueta = etiqueta;
    this.opciones = opciones;
    this.pantallas = [];
    this.errores = [];
  }

  async abrir() {
    this.contexto = await this.navegador.newContext({ viewport: ESCRITORIO, locale: 'es-BO', timezoneId: 'America/La_Paz',
                                                      colorScheme: this.opciones.esquema ?? 'light' });
    this.page = await this.contexto.newPage();
    this.page.setDefaultTimeout(20000);
    // Solo se espera a la API: el script de Stripe deja peticiones que nunca avisan que terminaron.
    this.enCurso = new Set();
    this.page.on('request', (peticion) => {
      if (peticion.url().includes('/api/')) this.enCurso.add(peticion);
    });
    this.page.on('requestfinished', (peticion) => {
      this.enCurso.delete(peticion);
      const ms = Math.round(peticion.timing().responseEnd);
      if (ms > PETICION_LENTA_MS && peticion.url().includes('/api/')) {
        anotar(this.etiqueta, new URL(this.page.url()).pathname, 'peticion-lenta', `${peticion.method()} ${new URL(peticion.url()).pathname}: ${ms} ms`);
      }
    });
    this.page.on('requestfailed', (peticion) => { this.enCurso.delete(peticion); });
    // Al cambiar de documento, las peticiones de la página anterior ya no avisan.
    this.page.on('framenavigated', (marco) => {
      if (marco === this.page.mainFrame()) this.enCurso.clear();
    });
    this.page.on('response', (respuesta) => {
      const url = respuesta.url();
      if (respuesta.status() >= 400 && url.includes('/api/')) {
        this.errores.push({ tipo: 'api', estado: respuesta.status(), url: url.replace(WEB, '').split('?')[0], metodo: respuesta.request().method() });
      }
    });
    this.page.on('console', (mensaje) => {
      if (mensaje.type() === 'error' && !/status of 4\d\d|Failed to load resource/.test(mensaje.text())) {
        this.errores.push({ tipo: 'consola', texto: mensaje.text().slice(0, 240) });
      }
    });
    this.page.on('pageerror', (error) => this.errores.push({ tipo: 'excepcion', texto: String(error).slice(0, 240) }));
  }

  async cerrar() {
    await this.contexto.close();
  }

  // networkidle solo sirve para la carga de la página: las peticiones que salen al pulsar algo no las espera.
  async quieto(milisegundos = 20000) {
    await this.page.waitForLoadState('networkidle', { timeout: milisegundos }).catch(() => {});
    const limite = Date.now() + milisegundos;
    let tranquilo = 0;
    while (tranquilo < 3 && Date.now() < limite) {
      await this.page.waitForTimeout(100);
      tranquilo = this.enCurso.size === 0 ? tranquilo + 1 : 0;
    }
    await this.page.waitForTimeout(350);
  }

  async iniciarSesion(email, clave) {
    await this.page.goto(`${WEB}/login`, { waitUntil: 'domcontentloaded', timeout: 90000 });
    await this.page.locator('#login-email').waitFor({ timeout: 60000 });
    await this.page.fill('#login-email', email);
    await this.page.fill('#login-password', clave);
    await this.page.click('button[type=submit]');
    await Promise.race([
      this.page.waitForURL((url) => !url.pathname.startsWith('/login'), { timeout: 60000 }).catch(() => {}),
      this.page.locator('[role=alert], .text-danger, .text-red-600').first().waitFor({ timeout: 60000 }).catch(() => {}),
    ]);
    await this.quieto();
    return !new URL(this.page.url()).pathname.startsWith('/login');
  }

  async menu() {
    return this.page.evaluate(() => [...new Set([...document.querySelectorAll('aside a[href], nav a[href]')]
      .map((a) => a.getAttribute('href')).filter((h) => h && h.startsWith('/') && !h.startsWith('/perfil')))]);
  }

  async medir() {
    return this.page.evaluate(() => {
      const visible = (el) => { const r = el.getBoundingClientRect(); return r.width > 0 && r.height > 0; };
      const partido = (boton) => {
        const andador = document.createTreeWalker(boton, NodeFilter.SHOW_TEXT);
        for (let nodo = andador.nextNode(); nodo; nodo = andador.nextNode()) {
          if (!nodo.textContent.trim()) continue;
          const rango = document.createRange();
          rango.selectNodeContents(nodo);
          if (new Set([...rango.getClientRects()].map((r) => Math.round(r.top))).size > 1) return true;
        }
        return false;
      };
      const principal = document.querySelector('main') ?? document.body;
      const texto = principal.innerText ?? '';
      const titulo = [...principal.querySelectorAll('h1, h2')].find(visible)?.innerText?.trim() ?? document.title;
      return {
        titulo: titulo.slice(0, 80),
        // La fila con colspan es el mensaje de tabla vacía, no un dato
        filas: [...principal.querySelectorAll('tbody tr')].filter(visible).filter((tr) => !tr.querySelector('td[colspan]')).length,
        tarjetas: [...principal.querySelectorAll('article, li')].filter(visible).length,
        graficos: [...principal.querySelectorAll('canvas, svg[role=img], .p-chart')].filter(visible).length,
        // <main> es el único contenedor con desplazamiento: ahí se ve el desborde, no en el documento.
        desborde: Math.max(document.documentElement.scrollWidth - window.innerWidth, principal.scrollWidth - principal.clientWidth),
        tablaCortada: Math.max(0, ...[...principal.querySelectorAll('.p-datatable-table-container, .overflow-x-auto')]
          .filter(visible).map((el) => el.scrollWidth - el.clientWidth)),
        // Las tarjetas que son botones pueden tener dos líneas; un botón de acción, no.
        botonesPartidos: [...principal.querySelectorAll('button')].filter(visible)
          .filter((boton) => boton.getBoundingClientRect().height <= 48 && partido(boton))
          .map((boton) => boton.innerText.replace(/\s+/g, ' ').trim().slice(0, 40)),
        // Una etiqueta corta partida en dos líneas se ve rota, aunque la tabla quepa.
        etiquetasPartidas: [...new Set([...principal.querySelectorAll('span')].filter(visible)
          .filter((el) => {
            const estilo = getComputedStyle(el);
            return estilo.backgroundColor !== 'rgba(0, 0, 0, 0)' && parseFloat(estilo.borderTopLeftRadius) > 0
              && el.innerText.trim().length <= 30 && partido(el);
          })
          .map((el) => el.innerText.replace(/\s+/g, ' ').trim()))],
        largo: texto.length,
        texto: texto.slice(0, 20000),
      };
    });
  }

  async revisar(pantalla, sufijo, capturar = true) {
    const medida = await this.medir();
    const { texto, ...resumen } = medida;
    if (TEXTOS_VACIO.test(texto) && !resumen.filas) {
      resumen.vacia = texto.match(TEXTOS_VACIO)?.[0];
    }
    for (const prohibido of TEXTOS_PROHIBIDOS) {
      const hallado = texto.match(prohibido);
      if (hallado) {
        const contexto = texto.slice(Math.max(0, hallado.index - 40), hallado.index + 60).replace(/\s+/g, ' ');
        anotar(this.etiqueta, pantalla, 'texto', `«${hallado[0]}» en: ${contexto}`);
      }
    }
    const ancho = this.page.viewportSize().width;
    if (resumen.desborde > 1) {
      anotar(this.etiqueta, pantalla, 'desborde', `${resumen.desborde}px de más a ${ancho}px`);
    }
    if (resumen.tablaCortada > 8 && ancho >= ESCRITORIO.width) {
      anotar(this.etiqueta, `${pantalla} (${sufijo})`, 'tabla-cortada', `${resumen.tablaCortada}px por fuera a ${ancho}px`);
    }
    if (resumen.botonesPartidos.length && ancho >= ESCRITORIO.width) {
      anotar(this.etiqueta, `${pantalla} (${sufijo})`, 'boton-partido', resumen.botonesPartidos.join(' · '));
    }
    if (resumen.etiquetasPartidas.length && ancho >= ESCRITORIO.width) {
      anotar(this.etiqueta, `${pantalla} (${sufijo})`, 'etiqueta-partida', resumen.etiquetasPartidas.slice(0, 5).join(' · '));
    }
    if (capturar) {
      numeroCaptura += 1;
      const archivo = `${String(numeroCaptura).padStart(3, '0')}-${nombreArchivo(`${this.etiqueta}-${pantalla}-${sufijo}`)}.png`;
      await this.page.screenshot({ path: path.join(CAPTURAS, archivo), fullPage: false }).catch(() => {});
      resumen.captura = archivo;
    }
    return { pantalla, ancho, sufijo, ...resumen };
  }

  /** Vacía los errores acumulados y los anota contra la pantalla que los produjo. */
  volcarErrores(pantalla, esperados = []) {
    for (const error of this.errores.splice(0)) {
      if (error.tipo === 'api' && esperados.includes(error.estado)) continue;
      const detalle = error.tipo === 'api' ? `${error.metodo} ${error.url} -> ${error.estado}` : error.texto;
      anotar(this.etiqueta, pantalla, error.tipo, detalle);
    }
  }

  async recorrer(ruta, { pestanas = true, formularios = false, celular = false, esperados = [] } = {}) {
    const comienzo = Date.now();
    try {
      await this.page.goto(`${WEB}${ruta}`, { waitUntil: 'domcontentloaded', timeout: 60000 });
      await this.quieto();
      const filas = [await this.revisar(ruta, 'inicio')];
      filas[0].ms = Date.now() - comienzo;
      if (filas[0].ms > 15000) {
        anotar(this.etiqueta, ruta, 'lenta', `${filas[0].ms} ms en cargar`);
      }
      if (new URL(this.page.url()).pathname !== ruta) {
        filas[0].redirigida = new URL(this.page.url()).pathname;
      }
      if (pestanas) {
        filas.push(...await this.recorrerPestanas(ruta));
      }
      if (celular) {
        await this.page.setViewportSize(CELULAR);
        await this.page.waitForTimeout(400);
        filas.push(await this.revisar(ruta, 'celular'));
        await this.page.setViewportSize(ESCRITORIO);
        await this.page.waitForTimeout(200);
      }
      if (formularios) {
        const dialogo = await this.abrirFormulario(ruta);
        if (dialogo) filas.push(dialogo);
      }
      this.volcarErrores(ruta, esperados);
      this.pantallas.push(...filas);
    } catch (error) {
      anotar(this.etiqueta, ruta, 'fallo', error.message);
      this.volcarErrores(ruta, esperados);
    }
  }

  async recorrerPestanas(ruta) {
    const filas = [];
    const pestanas = this.page.locator('main [role=tab]:visible');
    const cantidad = Math.min(await pestanas.count(), 8);
    for (let i = 1; i < cantidad; i += 1) {
      const pestana = pestanas.nth(i);
      const nombre = ((await pestana.innerText().catch(() => '')) || `pestana-${i}`).trim().slice(0, 40);
      await pestana.click({ timeout: 8000 }).catch(() => {});
      await this.quieto(12000);
      filas.push(await this.revisar(ruta, nombre));
    }
    return filas;
  }

  async abrirFormulario(ruta) {
    const boton = this.page.locator('main button:visible', { hasText: /^\s*(Nuevo|Nueva|Registrar|Agregar|Crear)\b/ }).first();
    if (!(await boton.count())) return null;
    await boton.click({ timeout: 8000 }).catch(() => {});
    const dialogo = this.page.locator('[role=dialog]:visible, [role=alertdialog]:visible').first();
    await dialogo.waitFor({ timeout: 6000 }).catch(() => {});
    await this.page.waitForTimeout(400);
    const fila = await this.revisar(ruta, 'formulario');
    await this.page.keyboard.press('Escape');
    await this.page.waitForTimeout(250);
    if (await dialogo.isVisible().catch(() => false)) {
      await this.page.locator('[role=dialog] button', { hasText: /Cancelar|Cerrar/ }).first().click({ timeout: 4000 }).catch(() => {});
    }
    return fila;
  }

  resumen() {
    return { cuenta: this.etiqueta, ...this.opciones.datos, pantallas: this.pantallas };
  }
}

function credencial(fila) {
  return { email: fila.email, clave: fila.clave };
}

function cuenta(empresa, rol, indice = 0) {
  const fila = CUENTAS.filter((c) => c.empresa.startsWith(empresa) && c.rol === rol)[indice];
  if (!fila) throw new Error(`No existe la cuenta ${rol} de ${empresa}`);
  return fila;
}

async function recorridoPublico(navegador) {
  if (SOLO && !SOLO.test('publico')) return;
  for (const [esquema, sufijo] of [['light', 'claro'], ['dark', 'oscuro']]) {
    const sesion = new Sesion(navegador, `publico-${sufijo}`, { esquema });
    await sesion.abrir();
    for (const ruta of ['/', '/login', '/recuperar-password']) {
      await sesion.recorrer(ruta, { pestanas: false, celular: true });
    }
    await sesion.cerrar();
    resultado.cuentas.push(sesion.resumen());
  }
  // Credenciales que no existen: la pantalla avisa y no entra (401 esperado)
  const sesion = new Sesion(navegador, 'login-invalido');
  await sesion.abrir();
  const entro = await sesion.iniciarSesion('nadie.existe@empresa-inexistente.test', 'ClaveQueNoExiste-123');
  if (entro) anotar('login-invalido', '/login', 'fallo', 'Entró con una cuenta que no existe');
  sesion.pantallas.push(await sesion.revisar('/login', 'credenciales-invalidas'));
  sesion.volcarErrores('/login', [401]);
  await sesion.cerrar();
  resultado.cuentas.push(sesion.resumen());
}

async function recorridoCuenta(navegador, etiqueta, datos, opciones = {}) {
  if (SOLO && !SOLO.test(etiqueta)) return;
  const sesion = new Sesion(navegador, etiqueta, { datos, esquema: opciones.esquema });
  await sesion.abrir();
  const entro = await sesion.iniciarSesion(opciones.email, opciones.clave);
  if (!entro) {
    anotar(etiqueta, '/login', 'fallo', 'No pudo iniciar sesión');
    sesion.pantallas.push(await sesion.revisar('/login', 'no-entro'));
    sesion.volcarErrores('/login', [401, 403]);
    await sesion.cerrar();
    resultado.cuentas.push(sesion.resumen());
    return;
  }
  const inicio = new URL(sesion.page.url()).pathname;
  const menu = await sesion.menu();
  sesion.opciones.datos = { ...datos, inicio, menu };
  const conCelular = opciones.celular ?? [];
  for (const ruta of menu) {
    await sesion.recorrer(ruta, {
      pestanas: opciones.pestanas ?? true,
      formularios: opciones.formularios ?? false,
      celular: conCelular === true || conCelular.includes(ruta),
      esperados: opciones.esperados ?? [],
    });
  }
  // Un paso adicional que falla se anota; no debe cortar el recorrido de las demás cuentas
  await opciones.extra?.(sesion)?.catch((error) => anotar(etiqueta, 'pasos adicionales', 'fallo', error.message));
  await sesion.cerrar();
  resultado.cuentas.push(sesion.resumen());
}

/** Empresa que no puede operar: entra (o no) y queda en la pantalla que le explica qué hacer. */
async function recorridoBloqueada(navegador, etiqueta, datos, email, clave, debeEntrar = true) {
  if (SOLO && !SOLO.test(etiqueta)) return;
  const sesion = new Sesion(navegador, etiqueta, { datos });
  await sesion.abrir();
  const entro = await sesion.iniciarSesion(email, clave);
  await sesion.page.waitForTimeout(800);
  sesion.opciones.datos = { ...datos, entro, destino: new URL(sesion.page.url()).pathname };
  if (entro !== debeEntrar) anotar(etiqueta, '/login', 'fallo', `Se esperaba ${debeEntrar ? 'que entrara' : 'que no entrara'}`);
  sesion.pantallas.push(await sesion.revisar(new URL(sesion.page.url()).pathname, 'estado'));
  if (entro) {
    await sesion.recorrer('/articulos', { pestanas: false, esperados: [402, 403] });
    await sesion.recorrer('/administracion/suscripcion', { pestanas: false, celular: true, esperados: [402] });
  }
  sesion.volcarErrores('/login', [401, 402, 403]);
  await sesion.cerrar();
  resultado.cuentas.push(sesion.resumen());
}

/** Abre un reporte tras otro en cada pestaña del Centro de Reportes. */
async function recorrerReportes(sesion) {
  await sesion.page.goto(`${WEB}/reportes`, { waitUntil: 'domcontentloaded' });
  await sesion.quieto();
  const tarjetas = ['Inventario Proyectado', 'Faltantes Críticos', 'Catálogo de Artículos', 'Kárdex de Movimientos', 'Programa Maestro', 'Cartera de Pedidos'];
  for (const nombre of tarjetas) {
    const tarjeta = sesion.page.locator('main button, main [role=button]', { hasText: nombre }).first();
    if (!(await tarjeta.count())) continue;
    await tarjeta.click({ timeout: 8000 }).catch(() => {});
    await sesion.quieto();
    const fila = await sesion.revisar('/reportes', nombre);
    sesion.pantallas.push(fila);
    if (!fila.filas) anotar(sesion.etiqueta, `/reportes ${nombre}`, 'sin-filas', 'El reporte no muestra filas');
    if (nombre.startsWith('Catálogo')) {
      const capital = await sesion.page.getByText(/Capital Total:/).first().innerText({ timeout: 3000 }).catch(() => '');
      sesion.opciones.datos = { ...sesion.opciones.datos, capitalTotal: capital.trim() };
      if (!/^Capital Total: [A-Z]{3} /.test(capital.trim())) anotar(sesion.etiqueta, `/reportes ${nombre}`, 'fallo', `Capital sin moneda: ${capital}`);
    }
    for (const formato of ['Excel', 'PDF']) {
      await sesion.page.locator('main button', { hasText: new RegExp(`^\\s*${formato}\\s*$`) }).first().click({ timeout: 3000 }).catch(() => {});
      await sesion.quieto();
    }
  }
  for (const pestana of [/Consultas QBE/, /Tablero BI/, /Asistente/]) {
    const boton = sesion.page.locator('main button', { hasText: pestana }).first();
    if (!(await boton.count())) continue;
    await boton.click({ timeout: 8000 }).catch(() => {});
    await sesion.quieto();
    sesion.pantallas.push(await sesion.revisar('/reportes', String(pestana.source)));
    if (String(pestana.source) === 'Tablero BI') {
      const conjuntos = sesion.page.getByText('Conjunto de Datos:').locator('xpath=following-sibling::button');
      for (let i = 1; i < await conjuntos.count(); i += 1) {
        const nombre = (await conjuntos.nth(i).innerText()).trim().slice(0, 40);
        await conjuntos.nth(i).click({ timeout: 8000 }).catch(() => {});
        await sesion.quieto();
        sesion.pantallas.push(await sesion.revisar('/reportes', `Tablero BI ${nombre}`));
      }
    }
  }
  sesion.volcarErrores('/reportes');
}

/** Elige la primera opción de la lista desplegable con ese rótulo (las de PrimeNG no son <select>). */
async function elegirPrimera(sesion, posicion) {
  await sesion.page.locator('main p-select').nth(posicion).click({ timeout: 8000 });
  await sesion.page.locator('.p-select-overlay [role=option]').first().click({ timeout: 8000 });
  await sesion.quieto(8000);
}

/** Detalle de la última corrida MRP (matriz, órdenes y excepciones), su pegging y la promesa de entrega. */
async function recorrerMrp(sesion) {
  await sesion.page.goto(`${WEB}/mrp/ejecucion`, { waitUntil: 'domcontentloaded' });
  await sesion.quieto();
  const detalle = sesion.page.locator('main tbody tr').first();
  const abrir = detalle.locator('button, a').first();
  await abrir.click({ timeout: 8000 }).catch(() => detalle.click({ timeout: 4000 }).catch(() => {}));
  await sesion.quieto();
  sesion.pantallas.push(await sesion.revisar('/mrp/ejecucion', 'detalle-corrida'));
  for (const pestana of [/Órdenes Planificadas/, /Mensajes de Excepción/]) {
    const boton = sesion.page.locator('main button', { hasText: pestana }).first();
    if (!(await boton.count())) continue;
    await boton.click({ timeout: 8000 }).catch(() => {});
    await sesion.quieto();
    const fila = await sesion.revisar('/mrp/ejecucion', pestana.source);
    sesion.pantallas.push(fila);
    if (!fila.filas) anotar(sesion.etiqueta, `/mrp/ejecucion ${pestana.source}`, 'sin-filas', 'La corrida no muestra filas');
  }
  sesion.volcarErrores('/mrp/ejecucion detalle');

  await sesion.page.goto(`${WEB}/mrp/pegging`, { waitUntil: 'domcontentloaded' });
  await sesion.quieto();
  await elegirPrimera(sesion, 0).catch((e) => anotar(sesion.etiqueta, '/mrp/pegging', 'fallo', e.message));
  await sesion.page.locator('main button', { hasText: /Consultar/ }).first().click({ timeout: 8000 }).catch(() => {});
  await sesion.quieto();
  // Las filas de datos están dentro de cada pedido: se despliega el primero.
  await sesion.page.locator('main tbody tr[aria-expanded]').first().click({ timeout: 8000 }).catch(() => {});
  await sesion.page.waitForTimeout(200);
  const pegging = await sesion.revisar('/mrp/pegging', 'consulta');
  sesion.pantallas.push(pegging);
  if (!pegging.filas) anotar(sesion.etiqueta, '/mrp/pegging', 'sin-filas', 'El pegging no muestra filas');
  sesion.volcarErrores('/mrp/pegging');

  await sesion.page.goto(`${WEB}/produccion/mps/atp`, { waitUntil: 'domcontentloaded' });
  await sesion.quieto();
  await elegirPrimera(sesion, 0).catch((e) => anotar(sesion.etiqueta, '/produccion/mps/atp', 'fallo', e.message));
  await sesion.page.locator('main button:has(.pi-search), main button[aria-label*="onsultar"], main button[title*="onsultar"]').first().click({ timeout: 8000 }).catch(() => {});
  await sesion.quieto();
  sesion.pantallas.push(await sesion.revisar('/produccion/mps/atp', 'consulta'));
  sesion.volcarErrores('/produccion/mps/atp');
}

async function extrasAdministrador(sesion) {
  await recorrerReportes(sesion);
  await recorrerMrp(sesion);

  // Kardex de un artículo desde los saldos
  await sesion.page.goto(`${WEB}/inventario/saldos`, { waitUntil: 'domcontentloaded' });
  await sesion.quieto();
  await sesion.page.locator('main button[aria-label="Ver Kardex"]').first().click({ timeout: 8000 }).catch((e) => anotar(sesion.etiqueta, 'kardex', 'fallo', e.message));
  await sesion.quieto();
  sesion.pantallas.push(await sesion.revisar('/inventario/saldos', 'kardex'));
  await sesion.page.keyboard.press('Escape');
  sesion.volcarErrores('kardex');

  // Asistente de reportes: una pregunta hablada debe dar su reporte, traducida por el modelo.
  await sesion.page.goto(`${WEB}/reportes`, { waitUntil: 'domcontentloaded' });
  await sesion.quieto();
  await sesion.page.locator('main button', { hasText: /Asistente/ }).first().click({ timeout: 8000 })
    .catch((e) => anotar(sesion.etiqueta, 'reportes-ia', 'fallo', e.message.split('\n')[0]));
  await sesion.quieto();
  const pregunta = sesion.page.locator('app-asistente-voz input[type=text]').first();
  if (await pregunta.count()) {
    await pregunta.fill('¿Qué pedidos están atrasados?');
    await sesion.page.locator('app-asistente-voz').getByRole('button', { name: 'Preguntar' }).click({ timeout: 5000 }).catch(() => {});
    await sesion.page.waitForTimeout(3000);
    await sesion.quieto(25000);
    const respuesta = (await sesion.page.locator('[data-testid="respuesta-asistente"]').innerText().catch(() => '')).trim();
    if (!/encontré/i.test(respuesta)) anotar(sesion.etiqueta, 'reportes-ia', 'sin-reporte', respuesta.slice(0, 160));
    else if (respuesta.startsWith('Resultado')) anotar(sesion.etiqueta, 'reportes-ia', 'sin-modelo', 'Respondió el intérprete local, no el modelo de lenguaje');
    resultado.respuestaIa = respuesta.slice(0, 200);
    sesion.pantallas.push(await sesion.revisar('/reportes', 'asistente-lenguaje-natural'));
  }
  sesion.volcarErrores('reportes-ia');

  // Asistente del manual: una pregunta real
  await sesion.page.goto(`${WEB}/dashboard`, { waitUntil: 'domcontentloaded' });
  await sesion.quieto();
  await sesion.page.locator('button[aria-label^="Ayuda"]').click({ timeout: 8000 }).catch((e) => anotar(sesion.etiqueta, 'asistente', 'fallo', e.message));
  const campo = sesion.page.locator('[aria-labelledby="asistente-titulo"] textarea, [aria-labelledby="asistente-titulo"] input[type=text]').first();
  if (await campo.count()) {
    await campo.fill('¿Cómo registro una entrada de inventario?');
    await sesion.page.locator('button[aria-label="Enviar pregunta"]').click({ timeout: 5000 }).catch(() => {});
    await sesion.page.waitForTimeout(4000);
    await sesion.quieto(25000);
    numeroCaptura += 1;
    const archivo = `${String(numeroCaptura).padStart(3, '0')}-${nombreArchivo(`${sesion.etiqueta}-asistente`)}.png`;
    await sesion.page.screenshot({ path: path.join(CAPTURAS, archivo) });
    sesion.pantallas.push({ pantalla: 'asistente', ancho: 1280, sufijo: 'respuesta', captura: archivo });
  }
  sesion.volcarErrores('asistente');

  // Exportaciones de reportes: el archivo descarga con datos
  const pruebas = ['/api/reportes/catalogo/exportar?codigoReporte=KARDEX_MOVIMIENTOS&formato=EXCEL',
                   '/api/reportes/catalogo/exportar?codigoReporte=PEDIDOS_CLIENTES&formato=PDF'];
  for (const url of pruebas) {
    const estado = await sesion.page.evaluate(async (ruta) => {
      const token = sessionStorage.getItem('nexomrp.accessToken') ?? localStorage.getItem('nexomrp.accessToken');
      const respuesta = await fetch(ruta, { headers: { Authorization: `Bearer ${token}` } });
      const cuerpo = await respuesta.arrayBuffer();
      return { estado: respuesta.status, bytes: cuerpo.byteLength };
    }, url);
    sesion.pantallas.push({ pantalla: url, ancho: 0, sufijo: 'exportar', ...estado });
    if (estado.estado !== 200 || estado.bytes < 500) anotar(sesion.etiqueta, url, 'exportar', JSON.stringify(estado));
  }
  sesion.volcarErrores('exportar', [400]);
}

async function extrasSuperAdmin(sesion) {
  // Ficha de cada empresa de la lista
  await sesion.page.goto(`${WEB}/saas-admin/tenants`, { waitUntil: 'domcontentloaded' });
  await sesion.quieto();
  const enlaces = await sesion.page.evaluate(() => [...new Set([...document.querySelectorAll('a[href*="/saas-admin/empresas/"]')].map((a) => a.getAttribute('href')))]);
  sesion.opciones.datos = { ...sesion.opciones.datos, empresasEnLista: enlaces.length };
  for (const enlace of enlaces) {
    await sesion.recorrer(enlace, { pestanas: false, celular: enlace === enlaces[0] });
  }
  // Bitácoras con clave: se abre solo si la corrida tiene la clave; no se fotografía el campo lleno
  const clave = process.env.E2E_BITACORA_CLAVE;
  await sesion.page.goto(`${WEB}/saas-admin/bitacoras`, { waitUntil: 'domcontentloaded' });
  await sesion.quieto();
  await sesion.page.locator('main button', { hasText: 'Muebles Chiquitanos' }).first().click({ timeout: 8000 });
  await sesion.quieto();
  sesion.pantallas.push(await sesion.revisar('/saas-admin/bitacoras', 'empresa-sin-clave'));
  if (clave) {
    const campo = sesion.page.locator('main input[type=password]').first();
    await campo.fill(clave);
    await sesion.page.locator('main button[type=submit]', { hasText: /Abrir/ }).first().click();
    await campo.waitFor({ state: 'detached', timeout: 20000 }).catch(() => anotar(sesion.etiqueta, 'bitacoras', 'fallo', 'La clave no abrió la bitácora'));
    await sesion.quieto();
    sesion.pantallas.push(await sesion.revisar('/saas-admin/bitacoras', 'empresa-abierta'));
    const verificar = sesion.page.locator('main button', { hasText: /Verificar/ }).first();
    await verificar.click({ timeout: 8000 }).catch(() => {});
    await sesion.quieto(40000);
    sesion.pantallas.push(await sesion.revisar('/saas-admin/bitacoras', 'integridad'));
    await sesion.page.locator('main [role=tab]', { hasText: /Caja negra/ }).first().click({ timeout: 8000 }).catch(() => {});
    const comienzo = Date.now();
    const descifrando = sesion.page.getByText(/Descifrando/);
    await descifrando.waitFor({ state: 'visible', timeout: 5000 }).catch(() => {});
    await descifrando.waitFor({ state: 'hidden', timeout: 240000 }).catch(() => anotar(sesion.etiqueta, 'caja negra', 'fallo', 'Sigue descifrando después de 240 s'));
    const segundos = Math.round((Date.now() - comienzo) / 1000);
    sesion.opciones.datos = { ...sesion.opciones.datos, cajaNegraSegundos: segundos };
    if (segundos > 30) anotar(sesion.etiqueta, 'caja negra', 'lenta', `${segundos} s en descifrar`);
    await sesion.quieto();
    sesion.pantallas.push(await sesion.revisar('/saas-admin/bitacoras', 'caja-negra'));
  }
  sesion.volcarErrores('/saas-admin/bitacoras');
}

async function main() {
  const navegador = await chromium.launch({ args: ['--no-sandbox'] });
  try {
    await recorridoPublico(navegador);

    await recorridoCuenta(navegador, 'super-admin', { nivel: 'Super Admin' }, {
      email: process.env.SUPER_ADMIN_EMAIL, clave: process.env.SUPER_ADMIN_PASSWORD, formularios: false,
      celular: ['/saas-admin/tenants', '/saas-admin/bitacoras'], extra: extrasSuperAdmin });

    const muebles = 'Muebles Chiquitanos';
    const rutasCelular = ['/dashboard', '/articulos', '/inventario/saldos', '/produccion/pedidos-clientes', '/produccion/mps', '/mrp/ejecucion', '/reportes', '/users', '/compras/proveedores', '/notificaciones'];
    const admin = cuenta(muebles, 'ADMINISTRADOR');
    await recorridoCuenta(navegador, 'muebles-admin', { empresa: muebles, rol: 'Admin' }, {
      ...credencial(admin), formularios: true, celular: rutasCelular, extra: extrasAdministrador });
    for (const [etiqueta, rol, esquema] of [['muebles-almacenero', 'ALMACENERO'], ['muebles-planificadora-oscuro', 'PLANIFICADOR', 'dark'],
      ['muebles-compradora', 'COMPRADOR'], ['muebles-jefe-produccion', 'JEFE_PRODUCCION'], ['muebles-asistente-ventas', 'ASISTENTE_DE_VENTAS'],
      ['muebles-supervisor-calidad', 'SUPERVISOR_DE_CALIDAD'], ['muebles-auditora', 'AUDITOR_INTERNO'], ['muebles-imagen-marca', 'IMAGEN_Y_MARCA']]) {
      await recorridoCuenta(navegador, etiqueta, { empresa: muebles, rol }, {
        ...credencial(cuenta(muebles, rol)), esquema, pestanas: rol === 'PLANIFICADOR', celular: ['/dashboard'] });
    }

    const otras = [['confecciones-intermedio', 'Confecciones', 'ADMINISTRADOR'], ['lacteos-basico-mejora-pendiente', 'Lácteos', 'ADMINISTRADOR'],
      ['metalurgica-avanzado-jefe', 'Metalúrgica', 'JEFE_PRODUCCION'], ['ceramica-basico-por-vencer', 'Cerámica', 'ADMINISTRADOR'],
      ['cafe-gratis', 'Café', 'ADMINISTRADOR'], ['chocolates-mejora-rechazada', 'Chocolates', 'ADMINISTRADOR'], ['bebidas-avanzado-planificadora', 'Bebidas', 'PLANIFICADOR']];
    for (const [etiqueta, empresa, rol] of otras) {
      await recorridoCuenta(navegador, etiqueta, { empresa, rol }, { ...credencial(cuenta(empresa, rol)), pestanas: false, celular: ['/dashboard'] });
    }

    const claveDemo = CUENTAS[0].clave;
    await recorridoBloqueada(navegador, 'imprenta-suspendida', { estado: 'SUSPENDIDA' }, credencial(cuenta('Imprenta', 'ADMINISTRADOR')).email, claveDemo);
    await recorridoBloqueada(navegador, 'plasticos-vencida', { estado: 'VENCIDA' }, credencial(cuenta('Plásticos', 'ADMINISTRADOR')).email, claveDemo);
    await recorridoBloqueada(navegador, 'panificadora-pago-pendiente', { estado: 'PENDIENTE_VERIFICACION' }, 'jorge.cespedes@laespiga.test', claveDemo);
    await recorridoBloqueada(navegador, 'calzados-pago-rechazado', { estado: 'CANCELADA' }, 'wilson.limachi@calzadosillimani.test', claveDemo);
    await recorridoBloqueada(navegador, 'muebles-exempleado-inactivo', { estado: 'cuenta inactiva' }, cuenta(muebles, 'COMPRADOR', 2).email, claveDemo, false);
  } finally {
    await navegador.close();
    resultado.fin = new Date().toISOString();
    fs.writeFileSync(path.join(SALIDA, 'resumen.json'), JSON.stringify(resultado, null, 1));
    escribirResumen();
  }
}

function escribirResumen() {
  const lineas = [`# Recorrido de ${WEB}`, '', `${resultado.inicio} a ${resultado.fin}`, ''];
  lineas.push('| Cuenta | Inicio | Pantallas | Con tabla | Filas totales |', '|---|---|---:|---:|---:|');
  for (const c of resultado.cuentas) {
    const filas = c.pantallas.reduce((total, p) => total + (p.filas ?? 0), 0);
    const conTabla = new Set(c.pantallas.filter((p) => p.filas).map((p) => p.pantalla)).size;
    lineas.push(`| ${c.cuenta} | ${c.inicio ?? c.destino ?? '-'} | ${new Set(c.pantallas.map((p) => p.pantalla)).size} | ${conTabla} | ${filas} |`);
  }
  lineas.push('', `## Problemas (${resultado.problemas.length})`, '');
  for (const p of resultado.problemas) {
    lineas.push(`- **${p.cuenta}** ${p.pantalla} [${p.tipo}]: ${p.detalle}`);
  }
  lineas.push('', '## Pantallas sin datos', '');
  for (const c of resultado.cuentas) {
    for (const p of c.pantallas) {
      if (p.vacia) lineas.push(`- ${c.cuenta} ${p.pantalla} (${p.sufijo}): «${p.vacia}»`);
    }
  }
  const texto = lineas.join('\n');
  fs.writeFileSync(path.join(SALIDA, 'resumen.md'), texto);
  console.log(texto.slice(0, 12000));
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});

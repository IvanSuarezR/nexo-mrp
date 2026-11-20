/**
 * Comprueba la ruta de presentación (docs/entregables/ruta-sprint-2-y-especial.md): entra con la cuenta de cada paso, abre
 * su pantalla y verifica que se vea lo que la ruta promete. Solo mira: no crea ni cambia datos.
 *
 * Uso: E2E_WEB_URL=https://... E2E_CUENTAS=cuentas.json E2E_SALIDA=salida node ruta.mjs
 * Con SUPER_ADMIN_EMAIL y SUPER_ADMIN_PASSWORD revisa también la consola de la plataforma.
 */
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';

const { chromium } = createRequire(path.join(process.cwd(), 'noop.js'))('playwright');

const WEB = (process.env.E2E_WEB_URL ?? 'http://localhost:4200').replace(/\/$/, '');
const CUENTAS = JSON.parse(fs.readFileSync(process.env.E2E_CUENTAS ?? 'cuentas.json', 'utf8'));
const SALIDA = path.join(process.env.E2E_SALIDA ?? 'e2e-salida', 'ruta');
fs.mkdirSync(SALIDA, { recursive: true });

const cuenta = (empresa, rol) => CUENTAS.find((c) => c.empresa.startsWith(empresa) && c.rol === rol);
const navegador = await chromium.launch();
const filas = [];

async function conSesion(quien, credenciales, recorrido) {
  const contexto = await navegador.newContext({ viewport: { width: 1280, height: 800 } });
  const page = await contexto.newPage();
  const errores = [];
  page.on('response', (r) => {
    if (r.status() >= 500) errores.push(`${r.status()} ${r.url().replace(WEB, '')}`);
  });

  const anotar = async (paso, faltan, sobran) => {
    const archivo = `${String(filas.length + 1).padStart(3, '0')}-${paso.normalize('NFD').replace(/[^a-zA-Z0-9]+/g, '-').toLowerCase()}.png`;
    await page.screenshot({ path: path.join(SALIDA, archivo) });
    const problemas = [...faltan.map((f) => `falta ${f}`), ...sobran.map((f) => `sobra ${f}`), ...errores.splice(0)];
    filas.push({ quien, paso, ok: !problemas.length, problemas, archivo });
    console.log(`${problemas.length ? 'NO' : 'ok'} | ${quien} | ${paso}${problemas.length ? ` | ${problemas.join('; ')}` : ''}`);
  };

  const sesion = {
    page,
    /** Espera a que la pantalla diga lo esperado (hasta 20 s) y anota lo que falte o lo que no debería estar. */
    async comprobar(paso, esperados = [], prohibidos = []) {
      const limite = Date.now() + 20000;
      let texto = '';
      let faltan = esperados;
      do {
        await page.waitForTimeout(400);
        texto = await page.locator('body').innerText().catch(() => '');
        faltan = esperados.filter((e) => !e.test(texto));
      } while (faltan.length && Date.now() < limite);
      await anotar(paso, faltan.map(String), prohibidos.filter((p) => p.test(texto)).map(String));
    },
    async abrir(ruta) {
      await page.goto(`${WEB}${ruta}`, { waitUntil: 'domcontentloaded', timeout: 90000 });
      await page.waitForLoadState('networkidle', { timeout: 8000 }).catch(() => {});
    },
    async ver(paso, ruta, esperados, prohibidos) {
      await sesion.abrir(ruta);
      await sesion.comprobar(paso, esperados, prohibidos);
    },
    async pulsar(texto, ambito = 'main') {
      // Las pestañas de Reportes quedan en la página, ocultas: solo cuenta lo que se ve.
      await page.locator(`${ambito} button:visible, ${ambito} [role=tab]:visible`, { hasText: texto }).first().click({ timeout: 10000 });
      await page.waitForLoadState('networkidle', { timeout: 8000 }).catch(() => {});
    },
    /** Elige en una lista de PrimeNG, por su posición en la pantalla, la opción que diga el texto. */
    async elegir(posicion, texto) {
      await page.locator('main p-select').nth(posicion).click({ timeout: 10000 });
      const opciones = page.locator('.p-select-overlay [role=option]');
      await (texto ? opciones.filter({ hasText: texto }).first() : opciones.first()).click({ timeout: 10000 });
      await page.waitForLoadState('networkidle', { timeout: 8000 }).catch(() => {});
    },
    menu: async () => (await page.locator('aside').first().innerText().catch(() => '')).replace(/\s+/g, ' '),
  };

  try {
    if (credenciales) {
      await page.goto(`${WEB}/login`, { waitUntil: 'domcontentloaded', timeout: 120000 });
      await page.locator('#login-email').waitFor({ timeout: 90000 });
      await page.fill('#login-email', credenciales.email);
      await page.fill('#login-password', credenciales.clave);
      await page.click('button[type=submit]');
      if (credenciales.activo !== false) await page.waitForFunction(() => !location.pathname.startsWith('/login'), null, { timeout: 60000 });
    }
    await recorrido(sesion);
  } catch (e) {
    await anotar('interrumpido', [e.message.split('\n')[0]], []);
  }
  await contexto.close();
}

const MUEBLES = 'Muebles';

// ------------------------------------------------ Sprint Especial 1: sin sesión ------------------------------------------
await conSesion('Visitante', null, async (s) => {
  await s.ver('Portada', '/', [/Comenzar gratis/, /Planes/]);
  await s.ver('Planes', '/planes', [/Gratis/i, /Básico/i, /Intermedio/i, /Avanzado/i, /Comparar planes/], [/\bBASICO\b/]);
  await s.ver('Registro de empresa', '/registro-empresa', [/Crear mi cuenta gratis|Continuar con los datos/]);
});

// ------------------------------------------------ Sprint 2, en el orden del ciclo MRP -------------------------------------
await conSesion('Verónica, ventas', cuenta(MUEBLES, 'ASISTENTE_DE_VENTAS'), async (s) => {
  await s.ver('Pedidos de clientes', '/produccion/pedidos-clientes', [/Nuevo pedido/, /PED-2026-\d+/, /Completado/i]);
  const menu = await s.menu();
  console.log('   menú de ventas:', menu.slice(0, 220));
});

await conSesion('Marco, jefe de producción', cuenta(MUEBLES, 'JEFE_PRODUCCION'), async (s) => {
  await s.ver('Plan maestro', '/produccion/mps', [/Consolidar pedidos firmes/, /Nuevo período/, /PT-[A-Z]{3}-\d+/]);
  await s.abrir('/produccion/mps/atp');
  await s.elegir(0, 'Silla tapizada');
  await s.page.getByRole('button', { name: 'Consultar', exact: true }).click({ timeout: 10000 });
  await s.comprobar('ATP de la silla tapizada', [/ATP/, /S\d+|Semana \d+/, /stock inicial/i]);
});

await conSesion('Ana, planificación', cuenta(MUEBLES, 'PLANIFICADOR'), async (s) => {
  await s.ver('Plan maestro solo lectura', '/produccion/mps', [/PT-[A-Z]{3}-\d+/], [/Nuevo período/]);
  await s.ver('Políticas de lote', '/mrp/politicas-lote', [/Lote a Lote/, /Cantidad Fija/, /Período Orden|POQ/, /Stock\s+Seg/i]);
  await s.ver('Corridas del MRP', '/mrp/ejecucion', [/Ejecutar MRP/, /MRP-2026/, /Completada/i]);
  await s.page.getByRole('button', { name: 'Explorar corrida' }).first().click({ timeout: 10000 });
  await s.page.waitForLoadState('networkidle', { timeout: 8000 }).catch(() => {});
  await s.pulsar(/Órdenes Planificadas/);
  await s.comprobar('Órdenes planificadas', [/Órdenes Planificadas/i, /Liberación/i, /Requerida/i, /Planificada/i, /Compra|Producción/i]);
  const liberar = await s.page.locator('main button[aria-label^="Liberar la orden"]').count();
  await s.comprobar(`Botón Liberar (${liberar})`, liberar ? [] : [/ningún botón Liberar/]);
  await s.pulsar(/Matriz MRP por Artículo/);
  await s.comprobar('Matriz APICS', [/Bruta/i, /Proyectado/i, /Neta/i]);
  await s.pulsar(/Mensajes de Excepción/);
  await s.comprobar('Excepciones', [/requiere liberación el \d{2}\/\d{2}\/\d{4}/], [/\b20\d{2}-\d{2}-\d{2}\b/]);
  await s.abrir('/mrp/pegging');
  await s.elegir(0);
  await s.elegir(1, 'Silla tapizada');
  await s.pulsar(/Consultar/);
  await s.comprobar('Pegging de la silla tapizada', [/PED-2026-\d+/]);
});

await conSesion('Carla, compras', cuenta(MUEBLES, 'COMPRADOR'), async (s) => {
  await s.ver('Proveedores', '/compras/proveedores', [/Nuevo proveedor/, /Aserradero San Ignacio/]);
  await s.page.locator('main tbody tr', { hasText: 'Aserradero San Ignacio' }).locator('button[aria-label*="rtículos suministrados"]').first().click({ timeout: 10000 });
  await s.comprobar('Artículos del proveedor', [/Precio/i, /Predeterminado/i]);
});

await conSesion('Luis, almacén', cuenta(MUEBLES, 'ALMACENERO'), async (s) => {
  await s.ver('Saldos de inventario', '/inventario/saldos', [/Almacén de/, /PT-|MP-|CP-/]);
  await s.ver('Artículos sin poder crear', '/articulos', [/PT-|MP-|CP-/], [/Nuevo artículo/]);
});

await conSesion('Rosa, Admin', cuenta(MUEBLES, 'ADMINISTRADOR'), async (s) => {
  await s.ver('Alertas', '/notificaciones', [/Excepción MRP/], [/\b20\d{2}-\d{2}-\d{2}\b/]);
  await s.abrir('/reportes');
  await s.comprobar('Pestañas de reportes', [/Catálogo de Reportes/, /Consultas QBE/, /Tablero BI/, /Asistente/]);
  await s.pulsar(/Inventario Proyectado/);
  await s.comprobar('Inventario proyectado', [/Excel/, /PDF/, /Quiebres/i]);
  await s.pulsar(/Faltantes Críticos/);
  await s.comprobar('Faltantes críticos', [/Sem \d+/, /\d{2}\/\d{2}\/\d{4}/], [/\b20\d{2}-\d{2}-\d{2}\b/]);
  await s.pulsar(/Catálogo de Artículos/);
  await s.comprobar('Artículos valorizados', [/Capital Total: BOB/]);

  // Sprint Especial 4: los cuatro niveles de reportes
  await s.pulsar(/Consultas QBE/);
  await s.page.locator('main input[placeholder^="Escribe tu consulta"]').fill('qué pedidos hay que entregar en noviembre');
  await s.pulsar('Consultar');
  await s.page.waitForLoadState('networkidle', { timeout: 15000 }).catch(() => {});
  await s.comprobar('Consulta en palabras', [/Así lo entendimos/i, /Fecha Comprometida entre/i, /Descargar/i]);
  // Con el proveedor en su límite responde el intérprete local: la consulta sale igual, sin la marca.
  console.log('   la tradujo:', /Traducido con IA/i.test(await s.page.locator('main').innerText()) ? 'el modelo' : 'el intérprete local');
  await s.page.locator('main input[placeholder^="Escribe tu consulta"]').fill('receta de cocina');
  await s.pulsar('Consultar');
  await s.comprobar('Una frase sin sentido no inventa', [/No entendimos la pregunta/i]);
  await s.page.locator('main input[placeholder^="Escribe tu consulta"]').fill('qué pedidos hay que entregar en noviembre');
  await s.pulsar('Consultar');
  await s.page.waitForLoadState('networkidle', { timeout: 15000 }).catch(() => {});
  await s.pulsar(/Tablero BI/);
  await s.comprobar('Tablero BI', [/Tipo de Visualización/i, /Registros analizados/i]);
  await s.pulsar(/Asistente/);
  await s.page.locator('app-asistente-voz input[type=text]').first().fill('¿Qué pedidos están atrasados?');
  await s.page.locator('app-asistente-voz').getByRole('button', { name: 'Preguntar' }).click();
  await s.comprobar('Asistente en lenguaje natural', [/Encontré \d+/i, /Ver y exportar en Consultas/]);

  // Sprint Especial 2, 3, 5 y 6
  await s.ver('Usuarios', '/users', [/Nuevo usuario/, /Luis/, /Ana/]);
  await s.ver('Roles y permisos', '/roles-permisos', [/Nuevo rol/, /Planificador/, /Auditor interno/]);
  await s.ver('Bitácora', '/bitacora', [/Verificar integridad/, /LOGIN|Inicio de sesión|Iniciar sesión/i]);
  await s.pulsar(/Verificar integridad/);
  await s.comprobar('Integridad de la bitácora', [/Cadena íntegra/i]);
  await s.ver('Respaldos', '/respaldos', [/Respaldar todo/, /Configuración y personalización/, /Respaldar automáticamente/]);
  await s.ver('Personalización', '/personalizacion', [/Color|Tema/, /Logo/, /Menú/]);
  await s.ver('Suscripción', '/administracion/suscripcion', [/Avanzado|AVANZADO/]);
  await s.abrir('/dashboard');
  await s.page.locator('button[aria-label^="Ayuda"]').click({ timeout: 10000 });
  await s.page.locator('[aria-labelledby="asistente-titulo"] textarea, [aria-labelledby="asistente-titulo"] input[type=text]').first().fill('¿Cómo registro una entrada?');
  await s.page.locator('button[aria-label="Enviar pregunta"]').click({ timeout: 5000 });
  await s.comprobar('Asistente del manual', [/Movimiento|movimiento/, /Ir a la pantalla/]);
});

await conSesion('Gabriela, auditoría (rol propio)', cuenta(MUEBLES, 'AUDITOR_INTERNO'), async (s) => {
  await s.ver('Solo consulta', '/articulos', [/PT-|MP-|CP-/], [/Nuevo artículo/]);
  console.log('   menú de auditoría:', (await s.menu()).slice(0, 260));
});

await conSesion('Mónica, imagen y marca (rol propio)', cuenta(MUEBLES, 'IMAGEN_Y_MARCA'), async (s) => {
  await s.ver('Personalización con rol propio', '/personalizacion', [/Logo/], []);
});

// ------------------------------------------------ Sprint 3: compras, producción, inventario e IA -------------------------
await conSesion('Carla, órdenes de compra', cuenta(MUEBLES, 'COMPRADOR'), async (s) => {
  await s.ver('Órdenes de compra', '/compras/ordenes', [/Generar desde el MRP/, /OC-2026-\d+/, /Por aprobar|Recibida en parte|Aprobada/]);
  await s.pulsar(/Evaluación de proveedores/);
  await s.comprobar('Evaluación de proveedores', [/Puntaje/i]);
});

await conSesion('Marco, órdenes de producción', cuenta(MUEBLES, 'JEFE_PRODUCCION'), async (s) => {
  await s.ver('Órdenes de producción', '/produccion/ordenes', [/Generar desde el MRP/, /OP-2026-\d+/]);
  await s.ver('Versiones de la BOM', '/bom', [/Versión/]);
});

await conSesion('Luis, lotes e inventario físico', cuenta(MUEBLES, 'ALMACENERO'), async (s) => {
  await s.ver('Lotes y vencimientos', '/inventario/saldos?pestana=lotes', [/Lotes y vencimientos/, /vence/i, /En \d+ días|Vencido/i]);
  await s.ver('Inventario físico', '/inventario/fisico', [/Nueva toma/, /TI-2026-\d+/]);
});

await conSesion('Ana, simulación e IA', cuenta(MUEBLES, 'PLANIFICADOR'), async (s) => {
  await s.abrir('/mrp/ejecucion');
  await s.page.locator('main tr', { hasText: 'SIM-2026' }).getByRole('button', { name: 'Explorar corrida' }).first().click({ timeout: 10000 });
  await s.page.waitForLoadState('networkidle', { timeout: 8000 }).catch(() => {});
  await s.pulsar(/Comparar con la oficial/);
  await s.comprobar('Simulación frente a la oficial', [/Simulación frente a la corrida oficial/, /Costo total de las órdenes/]);
  await s.ver('Inteligencia artificial', '/ia', [/Pronóstico de demanda/, /Parámetros sugeridos/, /Anomalías/]);
});

await conSesion('Rosa, indicadores y consultas', cuenta(MUEBLES, 'ADMINISTRADOR'), async (s) => {
  await s.abrir('/reportes');
  await s.pulsar(/Tablero BI/);
  await s.comprobar('Indicadores clave', [/Indicadores clave/, /Rotación de inventario/, /Nivel de servicio/]);
  await s.pulsar(/Consultas QBE/);
  await s.page.locator('main input[placeholder^="Escribe tu consulta"]').fill('stock por almacén');
  await s.pulsar('Consultar');
  await s.page.waitForLoadState('networkidle', { timeout: 15000 }).catch(() => {});
  await s.comprobar('Resumen por almacén', [/Resumen por/i, /Almacén de/]);
});

// ------------------------------------------------ Otras empresas: planes y estados ----------------------------------------
await conSesion('Delfín, plan Gratis', cuenta('Café', 'ADMINISTRADOR'), async (s) => {
  await s.ver('MRP en el plan Gratis', '/mrp/ejecucion', [/Ejecutar MRP/, /MRP-/]);
  await s.ver('Plan maestro en el plan Gratis', '/produccion/mps', [/Consolidar pedidos firmes/]);
  const menu = await s.menu();
  await s.comprobar('El menú de Gratis no tiene Reportes', /Reportes/.test(menu) ? [/Reportes fuera del menú/] : []);
});

await conSesion('Elena, plan Intermedio', cuenta('Confecciones', 'ADMINISTRADOR'), async (s) => {
  await s.ver('Reportes sin asistente por voz', '/reportes', [/Consultas QBE/, /Tablero BI/], [/4\. Asistente/]);
});

await conSesion('Teresa, empresa suspendida', cuenta('Imprenta', 'ADMINISTRADOR'), async (s) => {
  await s.comprobar('Aviso de empresa bloqueada', [/suspend/i]);
});

const inactiva = CUENTAS.find((c) => c.activo === false);
await conSesion('Daniel, cuenta desactivada', { ...inactiva, activo: false }, async (s) => {
  await s.page.waitForTimeout(2500);
  await s.comprobar('No puede entrar', [/desactivad|incorrect|inválid|no (se )?pudo/i]);
});

// ------------------------------------------------ Consola de la plataforma ------------------------------------------------
if (process.env.SUPER_ADMIN_EMAIL) {
  await conSesion('Super Admin', { email: process.env.SUPER_ADMIN_EMAIL, clave: process.env.SUPER_ADMIN_PASSWORD }, async (s) => {
    await s.ver('Consola de empresas', '/saas-admin/tenants', [/Nueva empresa/, /Muebles Chiquitanos/, /Pagos por verificar/]);
    await s.ver('Planes', '/saas-admin/planes', [/Nuevo plan/, /Gratis/, /Avanzado/]);
    await s.ver('Pagos', '/saas-admin/pagos', [/La tarjeta se cobra/, /Pago aprobado/], [/\b20\d{2}-\d{2}-\d{2}\b/, /SUPER_ADMIN/]);
    await s.ver('Bitácoras', '/saas-admin/bitacoras', [/Plataforma/, /Abrir bitácoras|Muebles Chiquitanos/]);
    await s.ver('Usuarios de plataforma', '/users', [/Nuevo usuario|Nueva cuenta/]);
    await s.ver('Ajustes', '/saas-admin/ajustes', [/Aprobar QR y transferencia/, /Banco/, /Servicios conectados/]);
    await s.abrir('/articulos');
    await s.comprobar('Sin datos de las empresas', [/Empresas|Consola/], [/PT-[A-Z]{3}-\d+/]);
  });
}

await navegador.close();
const fallos = filas.filter((f) => !f.ok);
const resumen = [`# Ruta de presentación: ${filas.length - fallos.length} de ${filas.length} pasos bien`, '',
  '| Cuenta | Paso | Resultado |', '|---|---|---|',
  ...filas.map((f) => `| ${f.quien} | ${f.paso} | ${f.ok ? 'bien' : f.problemas.join('; ').replaceAll('|', '/')} |`)].join('\n');
fs.writeFileSync(path.join(SALIDA, 'resumen.md'), `${resumen}\n`);
console.log(`\n${filas.length - fallos.length} de ${filas.length} pasos bien`);
process.exit(fallos.length ? 1 : 0);

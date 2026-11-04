// Las acciones "en vivo" de la ruta de presentación (docs/entregables/ruta-sprint-2-y-especial.md), en cadena y en una web
// local, porque crean datos: un pedido entra, llega al plan maestro, el MRP lo calcula, se libera una orden y se rastrea.
// Después, un rol nuevo le da permiso a Luis, y un respaldo devuelve los colores sin volver a entrar.
// Uso: WEB=http://localhost:4200 node ruta_en_vivo.mjs carpeta-de-capturas (desde una carpeta con Playwright, ver README).
import { abrir } from './sesion.mjs';

const SALIDA = process.argv[2] ?? '.';
const CLAVE = '12345678';
const correo = (usuario) => `${usuario}@muebleschiquitanos.test`;
const marca = String(Date.now()).slice(-6);
const CLIENTE = `Hotel Los Tajibos ${marca}`;
let fallos = 0;

function comprobar(nombre, ok, detalle = '') {
  if (!ok) fallos += 1;
  console.log(`${ok ? 'ok' : 'NO'} | ${nombre}${detalle ? ` | ${detalle}` : ''}`);
}

const conSesion = async (usuario, recorrido) => {
  const s = await abrir({ email: correo(usuario), clave: CLAVE });
  try {
    await recorrido(s);
  } finally {
    const errores = s.errores.filter((e) => !/\b40[34]\b/.test(e));
    if (errores.length) comprobar(`${usuario}: sin errores`, false, errores.join(' ; ').slice(0, 300));
    await s.navegador.close();
  }
};

const elegir = async (page, campo, texto) => {
  await campo.click();
  await page.locator('.p-select-overlay [role=option], .p-autocomplete-overlay [role=option]').filter({ hasText: texto }).first().click();
};

// Semana que empieza dentro de unos 25 días, con la fecha del pedido en el formato del campo.
const entrega = new Date(Date.now() + 25 * 86400000).toISOString().slice(0, 10);

// ------- Empresa nueva: se registra sola, empieza vacía y mejora su plan ------------------------------------------------
{
  const s = await abrir();
  const { page, ir } = s;
  await ir('/registro-empresa');
  await page.locator('[formcontrolname=adminNombre]').fill('Paula');
  await page.locator('[formcontrolname=adminApellido]').fill('Rivero');
  await page.locator('[formcontrolname=adminEmail]').fill(`paula.${marca}@carpinteriaruta.test`);
  await page.locator('[formcontrolname=adminPassword]').fill(CLAVE);
  await page.locator('button', { hasText: 'Crear mi cuenta gratis' }).click();
  await page.waitForTimeout(500);
  await page.locator('[formcontrolname=razonSocial]').fill(`Carpintería Ruta ${marca}`);
  await page.locator('[formcontrolname=nit]').fill(`77${marca}`);
  await page.locator('[formcontrolname=ciudad]').fill('Santa Cruz de la Sierra');
  await page.locator('[formcontrolname=correoEmpresa]').fill(`ventas.${marca}@carpinteriaruta.test`);
  await page.locator('[formcontrolname=telefonoEmpresa]').fill('+591 3 3456789');
  await page.locator('[formcontrolname=rubro]').selectOption({ index: 2 });
  await page.screenshot({ path: `${SALIDA}/vivo-0-registro.png` });
  await page.locator('button', { hasText: 'Crear mi espacio de trabajo' }).click();
  await page.waitForFunction(() => !location.pathname.startsWith('/registro'), null, { timeout: 30000 });
  await page.waitForTimeout(2000);

  await ir('/articulos');
  comprobar('La empresa nueva empieza vacía', !/PT-[A-Z]{3}-\d+/.test(await page.locator('main').innerText()));
  await ir('/mrp/ejecucion');
  comprobar('El plan Gratis trae el MRP', await page.locator('main button', { hasText: 'Ejecutar MRP' }).count() > 0);
  comprobar('El plan Gratis no trae Reportes', !/Reportes/.test(await page.locator('aside').first().innerText()));

  await ir('/administracion/suscripcion');
  await page.locator('main button', { hasText: 'Mejorar plan' }).click();
  await page.waitForTimeout(800);
  await page.locator('[role=dialog] button', { hasText: 'Elegir Intermedio' }).click();
  await page.waitForTimeout(500);
  await page.locator('[data-testid="metodo-QR"]').click();
  await page.locator('[data-testid="numero-comprobante"]').fill(`RUTA${marca}`);
  await page.screenshot({ path: `${SALIDA}/vivo-0-pago.png` });
  await page.locator('[role=dialog] button', { hasText: 'Enviar comprobante' }).click();
  await page.waitForTimeout(3000);
  await ir('/dashboard');
  const menu = await page.locator('aside').first().innerText();
  comprobar('El comprobante activa el plan y aparece Reportes', /Reportes/.test(menu));
  await page.screenshot({ path: `${SALIDA}/vivo-0-mejorado.png` });
  const errores = s.errores.filter((e) => !/\b40[134]\b/.test(e));
  if (errores.length) comprobar('Empresa nueva: sin errores', false, errores.join(' ; ').slice(0, 300));
  await s.navegador.close();
}

// ------- Pedido ----------------------------------------------------------------------------------------------------
await conSesion('veronica.salvatierra', async ({ page, ir }) => {
  await ir('/produccion/pedidos-clientes');
  await page.locator('main button', { hasText: 'Nuevo pedido' }).click();
  await page.waitForTimeout(800);
  await page.locator('[formcontrolname=cliente]').first().fill(CLIENTE);
  await page.locator('[formcontrolname=fechaComprometida]').first().fill(entrega);
  await elegir(page, page.locator('[formcontrolname=idArticulo]').first(), 'Silla tapizada');
  const cantidad = page.locator('[formcontrolname=cantidad] input, input[formcontrolname=cantidad]').first();
  await cantidad.click();
  await cantidad.pressSequentially('20');
  await cantidad.blur();
  await page.waitForTimeout(300);
  await page.screenshot({ path: `${SALIDA}/vivo-1-pedido.png` });
  await page.locator('main button:visible', { hasText: 'Guardar y Confirmar Pedido' }).click();
  await page.waitForTimeout(1500);
  await page.locator('main input[placeholder^="Buscar por cliente"]').fill(CLIENTE);
  await page.waitForTimeout(1200);
  const fila = (await page.locator('main tbody tr').first().innerText()).replace(/\s+/g, ' ');
  comprobar('Pedido creado y confirmado', fila.includes(CLIENTE) && /confirmado/i.test(fila), fila.slice(0, 120));
});

// ------- Plan maestro y promesa ---------------------------------------------------------------------------------------
await conSesion('marco.gutierrez', async ({ page, ir }) => {
  await ir('/produccion/mps');
  await page.locator('main button', { hasText: 'Consolidar pedidos firmes' }).click();
  await page.waitForTimeout(500);
  const dialogo = page.locator('[role=dialog]').last();
  await dialogo.locator('button', { hasText: /^\s*Consolidar\s*$/ }).click();
  await page.waitForTimeout(2500);
  const aviso = await page.locator('.p-toast').innerText().catch(() => '');
  comprobar('Consolidar pedidos firmes', /consolid|actualiz|period/i.test(aviso), aviso.replace(/\s+/g, ' ').slice(0, 140));
  await page.screenshot({ path: `${SALIDA}/vivo-2-mps.png` });

  await ir('/produccion/mps/atp');
  await elegir(page, page.locator('main p-select').first(), 'Silla tapizada');
  await page.getByRole('button', { name: 'Consultar', exact: true }).click();
  await page.waitForTimeout(1500);
  const texto = await page.locator('main').innerText();
  comprobar('ATP con los pedidos firmes', /pedidos firmes/i.test(texto) && /stock inicial/i.test(texto));
  await page.screenshot({ path: `${SALIDA}/vivo-3-atp.png` });
});

// ------- MRP, liberar, matriz, excepciones y pegging --------------------------------------------------------------------
await conSesion('ana.suarez', async ({ page, ir }) => {
  await ir('/mrp/ejecucion');
  await page.locator('main button', { hasText: 'Ejecutar MRP' }).click();
  await page.waitForTimeout(500);
  const dialogo = page.locator('[role=dialog]').last();
  await dialogo.locator('textarea, input[type=text]').last().fill(`Corrida de la presentación ${marca}`);
  await page.screenshot({ path: `${SALIDA}/vivo-4-ejecutar.png` });
  await dialogo.locator('button', { hasText: 'Iniciar Cálculo' }).click();
  await page.waitForTimeout(9000);
  const primera = (await page.locator('main tbody tr').first().innerText()).replace(/\s+/g, ' ');
  comprobar('Corrida nueva en el historial', primera.includes(marca) || /completada/i.test(primera), primera.slice(0, 130));

  await page.getByRole('button', { name: 'Explorar corrida' }).first().click();
  await page.waitForTimeout(2000);
  await page.locator('main button:visible', { hasText: 'Órdenes Planificadas' }).click();
  await page.waitForTimeout(1200);
  const liberar = page.locator('main button[aria-label^="Liberar la orden"]').first();
  const nombre = await liberar.getAttribute('aria-label');
  await liberar.click();
  await page.waitForTimeout(1500);
  const fila = page.locator('main tbody tr', { has: page.locator(`button[aria-label="${nombre.replace('Liberar', 'Cancelar')}"]`) }).first();
  comprobar('Liberar una orden', /liberada/i.test(await fila.innerText()), nombre);
  await page.screenshot({ path: `${SALIDA}/vivo-5-liberar.png` });

  await page.locator('main button:visible', { hasText: 'Matriz MRP por Artículo' }).click();
  await page.waitForTimeout(1000);
  await elegir(page, page.locator('main p-select:visible').last(), 'PT-SIL-002');
  await page.waitForTimeout(800);
  await page.screenshot({ path: `${SALIDA}/vivo-6-matriz.png` });
  comprobar('Matriz de la silla', /PT-SIL-002/.test(await page.locator('main').innerText()));

  await page.locator('main a:visible', { hasText: 'Ver Pegging' }).click();
  await page.waitForTimeout(2000);
  await elegir(page, page.locator('main p-select').nth(1), 'Silla tapizada');
  await page.locator('main button:visible', { hasText: 'Consultar' }).click();
  await page.waitForTimeout(2000);
  const rastreo = await page.locator('main').innerText();
  comprobar('El pegging llega al pedido nuevo', rastreo.includes(CLIENTE), rastreo.includes(CLIENTE) ? '' : rastreo.slice(0, 300).replace(/\s+/g, ' '));
  await page.screenshot({ path: `${SALIDA}/vivo-7-pegging.png` });
});

// ------- Rol propio: Luis gana un permiso -----------------------------------------------------------------------------
const ROL = `Catalogador ${marca}`;
await conSesion('rosa.justiniano', async ({ page, ir }) => {
  await ir('/roles-permisos');
  await page.locator('main button', { hasText: 'Nuevo rol' }).click();
  await page.waitForTimeout(500);
  const dialogo = page.locator('[role=dialog]').last();
  await dialogo.locator('input[type=text]').first().fill(ROL);
  const modulo = dialogo.locator('.space-y-3 > div', { hasText: 'Productos y Artículos' });
  await modulo.getByText('Consultar', { exact: true }).click();
  await modulo.getByText('Crear', { exact: true }).click();
  await page.screenshot({ path: `${SALIDA}/vivo-8-rol.png` });
  await dialogo.locator('button', { hasText: 'Crear rol' }).click();
  await page.waitForTimeout(1500);

  await ir('/users');
  const persona = page.locator('main tbody tr', { hasText: 'luis.vaca@' }).first();
  await persona.locator('button[aria-label="Editar usuario"]').click();
  await page.waitForTimeout(600);
  const edicion = page.locator('[role=dialog]').last();
  await edicion.getByText(new RegExp(ROL, 'i')).first().click();
  await page.screenshot({ path: `${SALIDA}/vivo-9-usuario.png` });
  await edicion.locator('button', { hasText: /Guardar/ }).last().click();
  await page.waitForTimeout(1500);
});

await conSesion('luis.vaca', async ({ page, ir }) => {
  await ir('/articulos');
  comprobar('Con el rol nuevo, Luis ya puede crear artículos', await page.locator('main button', { hasText: 'Nuevo artículo' }).count() > 0);
});

await conSesion('rosa.justiniano', async ({ page, ir }) => {
  await ir('/users');
  await page.locator('main tbody tr', { hasText: 'luis.vaca@' }).first().locator('button[aria-label="Editar usuario"]').click();
  await page.waitForTimeout(600);
  const edicion = page.locator('[role=dialog]').last();
  await edicion.getByText(new RegExp(ROL, 'i')).first().click();
  await edicion.locator('button', { hasText: /Guardar/ }).last().click();
  await page.waitForTimeout(1200);
});

// ------- Respaldo: el color vuelve sin volver a entrar -----------------------------------------------------------------
await conSesion('rosa.justiniano', async ({ page, ir }) => {
  await ir('/respaldos');
  await page.getByText('Configuración y personalización', { exact: true }).first().click();
  await page.locator('main button', { hasText: 'Respaldar módulos elegidos' }).click();
  await page.waitForTimeout(2500);

  const color = () => page.evaluate(() => getComputedStyle(document.documentElement).getPropertyValue('--tenant-primary').trim());
  const antes = await color();
  await ir('/personalizacion');
  await page.locator('main button', { hasText: antes.toLowerCase() === '#0f766e' ? 'Vino' : 'Turquesa' }).first().click();
  await page.waitForTimeout(400);
  await page.locator('button', { hasText: 'Guardar cambios' }).first().click();
  await page.waitForTimeout(1800);
  const cambiado = await color();
  comprobar('Cambiar el color de la empresa', cambiado !== antes, `${antes} → ${cambiado}`);

  await ir('/respaldos');
  await page.getByRole('button', { name: 'Restaurar' }).first().click();
  await page.waitForTimeout(600);
  await page.screenshot({ path: `${SALIDA}/vivo-10-restaurar.png` });
  await page.getByRole('dialog').getByRole('button', { name: 'Restaurar' }).click();
  await page.waitForTimeout(500);
  await page.locator('.p-confirmdialog, [role=alertdialog]').getByRole('button', { name: 'Restaurar' }).click();
  await page.waitForTimeout(3000);
  const devuelto = await color();
  comprobar('Restaurar devuelve el color sin recargar', devuelto === antes, `${cambiado} → ${devuelto}`);
  await page.screenshot({ path: `${SALIDA}/vivo-11-restaurado.png` });
});

console.log(fallos ? `\n${fallos} comprobaciones fallaron` : '\nTodo bien');
process.exit(fallos ? 1 : 0);

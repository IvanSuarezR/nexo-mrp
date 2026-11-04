// Usa la consola del Super Admin como una persona, en local: crea una empresa, sus miembros, un plan, y
// comprueba que todo llega a la empresa. También la restauración de la personalización con la pantalla.
import { abrir, WEB } from './sesion.mjs';
const SALIDA = process.argv[2];
const n = Date.now().toString().slice(-6);
const CLAVE = '12345678';
const correoAdmin = `admin${n}@flujo.test`;
const ok = (nombre, cond, extra = '') => console.log(cond ? 'OK   ' : 'FALLA', nombre, extra);
const SA = await abrir({ email: process.env.SUPER_ADMIN_EMAIL, clave: process.env.SUPER_ADMIN_PASSWORD });
const p = SA.page;

// 1. Nueva empresa
await SA.ir('/saas-admin/tenants', 2000);
await p.getByRole('button', { name: 'Nueva empresa' }).click();
await p.waitForTimeout(500);
const dlg = p.getByRole('dialog');
await dlg.getByLabel('Razón social').fill(`Flujo ${n} S.R.L.`);
await dlg.getByLabel('NIT').fill(`NIT${n}`);
await dlg.getByLabel('Ciudad').fill('Sucre');
await dlg.getByRole('button', { name: 'Crear empresa' }).click();
await p.waitForTimeout(300);
ok('avisa lo que falta', (await dlg.getByText('Elige el plan.').count()) === 1 && (await dlg.getByText('Escribe el nombre.').count()) === 1);
await dlg.locator('#nueva-plan').click();
await p.locator('li[role=option]').filter({ hasText: /Gratis/ }).first().click();
await dlg.getByLabel('Nombre', { exact: true }).fill('Ana');
await dlg.getByLabel('Apellido').fill('Prueba');
await dlg.getByLabel('Correo', { exact: true }).fill(correoAdmin);
await dlg.getByLabel('Contraseña inicial').fill(CLAVE);
await dlg.getByLabel('Motivo').fill('Prueba del flujo');
await dlg.getByRole('button', { name: 'Crear empresa' }).click();
await p.waitForURL(/saas-admin\/empresas\/\d+/, { timeout: 30000 });
await p.waitForTimeout(1200);
ok('creó la empresa y abrió su ficha', (await p.locator('h1').innerText()).includes(`Flujo ${n}`));
await p.screenshot({ path: `${SALIDA}/ficha.png` });

// 2. Editar datos
await p.getByRole('button', { name: 'Editar datos' }).click();
await p.waitForTimeout(500);
await p.getByRole('dialog').getByLabel('Ciudad').fill('Potosí');
await p.getByRole('dialog').getByRole('button', { name: 'Guardar datos' }).click();
await p.waitForTimeout(1000);
ok('editó los datos', (await p.locator('main header').innerText()).includes('Potosí'));

// 3. Miembros
await p.getByRole('tab', { name: /Miembros/ }).click();
await p.waitForTimeout(500);
await p.getByRole('button', { name: 'Nuevo miembro' }).click();
await p.waitForTimeout(800);
const m = p.getByRole('dialog');
await m.getByLabel('Nombre').fill('Luis');
await m.getByLabel('Apellido').fill('Almacén');
await m.getByLabel('Correo').fill(`luis${n}@flujo.test`);
await m.getByLabel('Contraseña inicial').fill(CLAVE);
await m.getByRole('checkbox', { name: /Almacenero/ }).check();
await p.screenshot({ path: `${SALIDA}/miembro.png` });
await m.getByRole('button', { name: 'Crear miembro' }).click();
await p.waitForTimeout(1500);
ok('creó el miembro', (await p.locator('main ul').innerText()).includes(`luis${n}@flujo.test`));
await p.getByRole('button', { name: 'Editar a Luis Almacén' }).click();
await p.waitForTimeout(800);
const e = p.getByRole('dialog');
ok('el rol viene marcado', await e.getByRole('checkbox', { name: /Almacenero/ }).isChecked());
await e.getByLabel('Nombre').fill('Lucho');
await e.getByRole('checkbox', { name: /Planificador/ }).check();
await e.getByRole('button', { name: 'Guardar cambios' }).click();
await p.waitForTimeout(1500);
const lista = await p.locator('main ul').innerText();
ok('editó el miembro y sus roles', lista.includes('Lucho') && /Planificador/i.test(lista));
await p.screenshot({ path: `${SALIDA}/miembros.png` });

// 4. Plan nuevo
await SA.ir('/saas-admin/planes', 1500);
await p.getByRole('button', { name: 'Nuevo plan' }).click();
await p.waitForTimeout(500);
const pl = p.getByRole('dialog');
await pl.getByLabel('Nombre').fill(`Corporativo ${n}`);
await pl.getByLabel('Precio mensual (USD)').fill('199');
await pl.getByRole('checkbox', { name: /Cálculo MRP/ }).check();
await pl.getByRole('button', { name: 'Guardar plan' }).click();
await p.waitForTimeout(800);
ok('no deja un MRP sin plan maestro', await pl.isVisible());
await pl.getByRole('checkbox', { name: /Cálculo MRP/ }).uncheck();
await pl.getByRole('button', { name: 'Guardar plan' }).click();
await p.waitForTimeout(1500);
ok('creó el plan', (await p.locator('main').innerText()).toLowerCase().includes(`corporativo_${n}`));
await p.getByRole('button', { name: new RegExp(`Editar Corporativo_${n}`, 'i') }).click();
await p.waitForTimeout(500);
await p.getByRole('dialog').getByRole('switch', { name: 'Visible en el catálogo' }).click();
await p.getByRole('dialog').getByRole('button', { name: 'Guardar plan' }).click();
await p.waitForTimeout(1500);
ok('lo retiró del catálogo', (await p.locator('main').innerText()).includes('Retirado'));
const publico = await (await fetch(`${process.env.API ?? 'http://localhost:8080'}/api/saas/planes`)).json();
ok('no aparece en el catálogo público', !publico.some((x) => x.nombre.includes(n)));

// 5. Aviso para todos
await SA.ir('/saas-admin/ajustes', 1500);
await p.getByLabel('Texto').fill(`Aviso de prueba ${n}`);
await p.getByRole('button', { name: 'Guardar ajustes' }).click();
await p.waitForTimeout(1000);

// 6. El Admin de la empresa nueva
const A = await abrir({ email: correoAdmin, clave: CLAVE });
const q = A.page;
ok('el Admin nuevo entra con su clave', !q.url().includes('/login'), q.url().replace(WEB, ''));
await q.waitForTimeout(1500);
ok('ve el aviso', (await q.locator('[role=status]').allInnerTexts()).join(' ').includes(`Aviso de prueba ${n}`));
await q.screenshot({ path: `${SALIDA}/aviso.png` });
await q.getByRole('button', { name: 'Cerrar aviso' }).click();
await q.waitForTimeout(200);
ok('se puede cerrar', !(await q.locator('[role=status]').allInnerTexts()).join(' ').includes(`Aviso de prueba ${n}`));
const enlaces = await q.locator('aside a').evaluateAll((els) => els.map((x) => x.getAttribute('href')));
console.log('menú del plan Gratis', enlaces.join(' '));
ok('el plan Gratis tiene plan maestro y MRP', enlaces.some((h) => h?.includes('/produccion/mps')) && enlaces.some((h) => h?.includes('/mrp')));
ok('el plan Gratis no tiene proveedores ni reportes', !enlaces.some((h) => h?.includes('proveedores')) && !enlaces.some((h) => h?.includes('reportes')));
console.log('errores admin', A.errores.join(' | ').slice(0, 300));

// 7. Restauración de la personalización, mirando la pantalla
const color = () => q.evaluate(() => getComputedStyle(document.documentElement).getPropertyValue('--tenant-primary').trim().toUpperCase());
await A.ir('/respaldos', 2000);
await q.screenshot({ path: `${SALIDA}/respaldos.png` });
const marcas = await q.getByRole('group', { name: 'Módulos del respaldo' }).getByRole('checkbox').count();
ok('cada módulo dice qué guarda', marcas === 8, `módulos ${marcas}`);
await q.getByRole('group', { name: 'Módulos del respaldo' }).getByRole('checkbox', { name: /Configuración y personalización/ }).check();
await q.getByRole('button', { name: 'Respaldar módulos elegidos' }).click();
await q.waitForTimeout(1500);
const antes = await color();
console.log('color al respaldar', antes);
// Cambia la personalización desde su pantalla, como lo haría una persona.
await A.ir('/personalizacion', 2500);
await q.screenshot({ path: `${SALIDA}/personalizacion.png` });
await q.getByRole('radio', { name: /Morado/ }).click();
await q.waitForTimeout(300);
await q.getByRole('button', { name: 'Guardar cambios' }).click();
await q.waitForTimeout(1500);
const cambiado = await color();
ok('la personalización cambió el color', cambiado !== antes, `${antes} -> ${cambiado}`);
await A.ir('/respaldos', 2000);
ok('el color sigue cambiado antes de restaurar', (await color()) === cambiado);
await q.getByRole('button', { name: 'Restaurar' }).first().click();
await q.waitForTimeout(600);
await q.screenshot({ path: `${SALIDA}/restaurar.png` });
await q.getByRole('dialog').getByRole('button', { name: 'Restaurar' }).click();
await q.waitForTimeout(600);
await q.locator('.p-confirmdialog, [role=alertdialog]').getByRole('button', { name: 'Restaurar' }).click();
await q.waitForTimeout(2500);
const despues = await color();
ok('al restaurar la pantalla vuelve al color del respaldo sin recargar', despues === antes, `${cambiado} -> ${despues}`);
const textoMain = await q.locator('main').innerText();
ok('el resultado habla de módulos, no de tablas', textoMain.includes('Configuración y personalización:') && !textoMain.includes('tenant_ui_config'));
await q.screenshot({ path: `${SALIDA}/restaurado.png` });
console.log('errores admin', A.errores.join(' | ').slice(0, 300));
await A.navegador.close();

await SA.ir('/saas-admin/ajustes', 1500);
await p.getByLabel('Texto').fill('');
await p.getByRole('button', { name: 'Guardar ajustes' }).click();
await p.waitForTimeout(800);
console.log('errores SA', SA.errores.join(' | ').slice(0, 300));
await SA.navegador.close();

# Ruta para explicar y probar NexoMRP: Sprint 2, Sprint Especial y Sprint 3

Módulo por módulo: con qué cuenta entrar, qué pantalla abrir, qué hacer, qué debe verse y qué decir. Son unos 45 minutos.

**Web:** <https://nexomrp-frontend-fetez4wexa-uc.a.run.app>  
**Clave de todas las cuentas de ejemplo:** `12345678`. Las empresas y las personas son ficticias. La cuenta del Super Admin no usa esta clave.

## Antes de presentar

1. Abre la web unos minutos antes: la primera carga puede tardar unos 20 segundos porque el servidor despierta.
2. Usa **Chrome o Edge**: el dictado por voz depende del navegador.
3. Ten una ventana normal y otra privada, para pasar de una cuenta a otra sin cerrar sesión.
4. Instala la app en un teléfono Android: casi todos usan el APK `arm64-v8a`.
5. La **Clave de la bitácora** para presentar es `bitacora-demo-2026` (abre las bitácoras desde la cuenta del Super Admin). La **cuenta del Super Admin** se pide a quien administra el proyecto: no usa la clave de ejemplo.
6. Si alguien cambió los datos, el flujo **Actions › Datos de demostración** completa lo que falte. No borra lo que se haya creado.

## Cuentas

| Persona | Para qué | Correo |
|---|---|---|
| Rosa Justiniano | Admin de Muebles Chiquitanos | `rosa.justiniano@muebleschiquitanos.test` |
| Verónica Salvatierra | Asistente de ventas (rol propio) | `veronica.salvatierra@muebleschiquitanos.test` |
| Marco Gutiérrez | Jefe de producción | `marco.gutierrez@muebleschiquitanos.test` |
| Ana Suárez | Planificador, usa modo oscuro | `ana.suarez@muebleschiquitanos.test` |
| Carla Rojas | Comprador | `carla.rojas@muebleschiquitanos.test` |
| Luis Vaca | Almacenero | `luis.vaca@muebleschiquitanos.test` |
| Gabriela Ribera | Auditor interno (rol propio, solo consulta) | `gabriela.ribera@muebleschiquitanos.test` |
| Mónica Flores | Imagen y marca (rol propio) | `monica.flores@muebleschiquitanos.test` |
| Daniel Chávez | Cuenta desactivada: no entra, a propósito | `daniel.chavez@muebleschiquitanos.test` |
| Delfín Mamani | Admin de Café de los Yungas, plan Gratis | `delfin.mamani@cafeyungas.test` |
| Elena Quispe | Admin de Confecciones Andinas, plan Intermedio | `elena.quispe@confeccionesandinas.test` |
| Teresa Calvo | Admin de Imprenta Gráfica Sucre, empresa suspendida | `teresa.calvo@graficasucre.test` |

Todas las demás, en [datos-de-demostracion.md](../sprint-especial/datos-de-demostracion.md).

## Sprint 2: del pedido a la orden (20 minutos)

Sigue un solo caso: **un hotel pide 20 sillas tapizadas**. Cada persona de Muebles Chiquitanos hace su parte, con su rol. Rosa (Admin) puede hacerlo todo, si prefieres no cambiar de cuenta.

`Pedido del cliente → Plan maestro → ATP → Cálculo MRP → Órdenes → Excepciones → Pegging → Reportes`

### 0. Qué se va a fabricar (Base del Sprint 1)

- **Cuenta:** Rosa Justiniano (Admin de Muebles Chiquitanos), `rosa.justiniano@muebleschiquitanos.test`
- **Pantalla:** Productos y BOM › Estructuras (BOM)

**Haz**

1. Busca **Silla tapizada para comedor** (`PT-SIL-002`) y despliega su fila.
2. Abre **Inventarios › Saldos de inventario** para mostrar lo que hay en cada almacén.

**Debe verse**

- La silla lleva Asiento tapizado, Respaldo tapizado y 4 patas rectas de tajibo, entre otros.
- El Asiento tapizado tiene su propia estructura: espuma, tela y tablero. Por eso el MRP calcula por niveles.

**Di:** Sin estructuras no hay MRP: de aquí sale qué materiales lleva cada producto.

### 1. Pedidos de clientes (HU-16)

- **Cuenta:** Verónica Salvatierra (Asistente de ventas (rol propio)), `veronica.salvatierra@muebleschiquitanos.test`
- **Pantalla:** Producción › Pedidos Clientes

**Haz**

1. Muestra la lista: hay pedidos en todos los estados. Busca **Hotel** en el buscador.
2. Pulsa **Nuevo pedido**. Cliente: *Hotel Los Tajibos*. **Fecha Comprometida de Entrega**: dentro de cuatro semanas.
3. En **Líneas de Producto** elige *Silla tapizada para comedor* y escribe **20**. Pulsa **Guardar y Confirmar Pedido**.

**Debe verse**

- El pedido aparece **Confirmado**, con un código como `PED-2026-0082` que se generó solo.
- En su fila: **Ver detalle del pedido**, **Editar pedido** y **Cancelar pedido**.

**Di:** Confirmado es demanda firme: entra al plan maestro. Un borrador no cuenta.

### 2. Plan maestro de producción (HU-17)

- **Cuenta:** Marco Gutiérrez (Jefe de producción), `marco.gutierrez@muebleschiquitanos.test`
- **Pantalla:** Producción › Demanda y MPS, pestaña Grilla MPS

**Haz**

1. Pulsa **Consolidar pedidos firmes** y luego **Consolidar**, sin fechas: toma las próximas 12 semanas.
2. Filtra por *Silla tapizada para comedor* y busca la semana del pedido.

**Debe verse**

- Un aviso dice cuántos períodos se actualizaron.
- En esa semana, **Pedidos Firmes** suma las 20 sillas y **MPS Final** las cubre.

**Di:** El plan maestro dice cuánto producir cada semana. Lo edita producción: Ana, de planificación, solo lo consulta. Eso es un permiso, no un descuido.

### 3. Disponible para prometer (HU-18)

- **Cuenta:** Marco Gutiérrez (Jefe de producción), `marco.gutierrez@muebleschiquitanos.test`
- **Pantalla:** Producción › ATP (Promesa)

**Haz**

1. Elige *Silla tapizada para comedor* y pulsa **Consultar**.

**Debe verse**

- Arriba: **Stock inicial**, **Recepción MPS**, **Pedidos firmes** y **ATP total**.
- Abajo, el ATP de cada semana con su barra de disponibilidad.

**Di:** Responde "¿cuánto le puedo prometer a un cliente nuevo y para cuándo?". Un ATP negativo es sobreventa.

### 4. Políticas de lote (HU-20)

- **Cuenta:** Ana Suárez (Planificador, usa modo oscuro), `ana.suarez@muebleschiquitanos.test`
- **Pantalla:** Motor MRP › Políticas de lote

**Haz**

1. Muestra las tarjetas de arriba y busca `CP-PAT-001`, Pata torneada de madera.

**Debe verse**

- Hay artículos con **Lote a Lote**, **Cantidad Fija** y **Período Orden (POQ)**.
- Cada fila tiene su mínimo y múltiplo, o sus períodos, además de stock de seguridad y punto de reorden.

**Di:** La política decide cuánto pedir: lo justo, en cajas completas o juntando varias semanas.

### 5. Cálculo MRP (HU-19)

- **Cuenta:** Ana Suárez (Planificador, usa modo oscuro), `ana.suarez@muebleschiquitanos.test`
- **Pantalla:** Motor MRP › Ejecución MRP

**Haz**

1. Pulsa **Ejecutar MRP**, deja el tipo **Oficial** y escribe en **Observaciones** *Corrida de la presentación*.
2. Pulsa **Iniciar Cálculo**.

**Debe verse**

- El aviso **Cálculo completado** y una fila nueva en el historial, con artículos procesados y órdenes generadas.

**Di:** Baja del plan maestro por las estructuras, nivel por nivel, y descuenta inventario y stock de seguridad. Un juego de herrajes "fantasma" no se fabrica aparte: pasa su necesidad a sus componentes.

### 6. Órdenes planificadas (HU-21)

- **Cuenta:** Ana Suárez (Planificador, usa modo oscuro), `ana.suarez@muebleschiquitanos.test`
- **Pantalla:** Motor MRP › Ejecución MRP, consola de la corrida

**Haz**

1. En la corrida, pulsa **Explorar corrida** (el primer ícono de **Acciones**). Se abre la consola debajo de la tabla.
2. Abre **Órdenes Planificadas** y pulsa **Liberar** (el ícono ▷) en una orden de compra.

**Debe verse**

- Cada orden con su tipo, cantidad, fecha de **Liberación** y fecha **Requerida**.
- La orden pasa a **Liberada** al momento. El ícono ✕ la cancela y en una cancelada aparece **Reabrir**.

**Di:** Liberación es cuándo pedir o empezar a fabricar para llegar a tiempo. Liberar dice que ya se puede comprar o fabricar.

### 7. Matriz MRP (HU-37)

- **Cuenta:** Ana Suárez (Planificador, usa modo oscuro), `ana.suarez@muebleschiquitanos.test`
- **Pantalla:** Consola de la corrida, pestaña Matriz MRP por Artículo

**Haz**

1. En **Filtrar por Artículo** elige `PT-SIL-002`.

**Debe verse**

- Por semana: necesidades brutas, recepciones programadas, inventario proyectado, necesidades netas, recepción y liberación de órdenes.

**Di:** Es la tabla clásica de APICS, con los números que explican cada orden.

### 8. Mensajes de excepción (HU-22)

- **Cuenta:** Ana Suárez (Planificador, usa modo oscuro), `ana.suarez@muebleschiquitanos.test`
- **Pantalla:** Consola de la corrida, pestaña Mensajes de Excepción

**Haz**

1. Abre la pestaña y lee una excepción.

**Debe verse**

- Textos como "requiere liberación el 28/10/2026, fecha vencida respecto a hoy", con su acción recomendada.

**Di:** El MRP no solo calcula: avisa lo que ya llegó tarde, para acelerarlo o negociar.

### 9. Pegging (rastreo) (HU-23)

- **Cuenta:** Ana Suárez (Planificador, usa modo oscuro), `ana.suarez@muebleschiquitanos.test`
- **Pantalla:** Motor MRP › Pegging (rastreo), o Ver Pegging en la consola

**Haz**

1. Elige la corrida y el artículo *Silla tapizada para comedor*. Pulsa **Consultar**.

**Debe verse**

- Grupos por pedido de origen, con su cliente: ahí aparece **Hotel Los Tajibos**, con la cantidad asignada.
- Al desplegar un grupo se ve el artículo padre, la semana y la orden.

**Di:** Responde "¿por qué el MRP me pide esto?": desde el cliente hasta el componente.

### 10. Proveedores (HU-25)

- **Cuenta:** Carla Rojas (Comprador), `carla.rojas@muebleschiquitanos.test`
- **Pantalla:** Compras › Proveedores

**Haz**

1. Muestra **Aserradero San Ignacio S.R.L.** y abre **Artículos suministrados** en su fila.

**Debe verse**

- Precio unitario, entrega en días y proveedor **Predeterminado** de cada artículo.
- Con el filtro de estado se ve un proveedor **Inactivo**: conserva su historial.

**Di:** De estos precios sale el valor del inventario y la clase ABC. Carla no ve el MRP: su rol es comprar.

### 11. Alertas (HU-42)

- **Cuenta:** Ana Suárez (Planificador, usa modo oscuro), `ana.suarez@muebleschiquitanos.test`
- **Pantalla:** General › Notificaciones, o la campana

**Haz**

1. Abre una alerta **Excepción MRP** y pulsa **Ver detalle**.

**Debe verse**

- La campana con el contador sin leer, los filtros y **Preferencias** por categoría.
- **Ver detalle** lleva a la pantalla donde se resuelve.

**Di:** Cada excepción del MRP y cada stock bajo llega como alerta a quien corresponde.

### 12. Inventario proyectado, faltantes y exportación (HU-38 y HU-40)

- **Cuenta:** Rosa Justiniano (Admin de Muebles Chiquitanos), `rosa.justiniano@muebleschiquitanos.test`
- **Pantalla:** Informes › Reportes, 1. Catálogo de Reportes

**Haz**

1. Elige **Inventario Proyectado MRP** y activa **Mostrar solo quiebres**.
2. Elige **Faltantes Críticos & Quiebres**.
3. Descarga los dos con **Excel** y **PDF**.

**Debe verse**

- Por artículo: semana del primer quiebre, fecha, cuánto falta y si se compra o se produce.
- Los archivos usan el mismo formato que la pantalla: 02/11/2026 y 1.505,00.

**Di:** El inventario se proyecta contando las órdenes planificadas. Sin esas órdenes faltaría lo que indica Faltantes.

## Sprint Especial: los siete requisitos (25 minutos)

En el orden del enunciado del docente. Cada estación dice con qué cuenta entrar y qué responder.

### 1. Solución universal: SaaS para muchas empresas (Requisito 1 · HU-48)

- **Cuenta:** Sin sesión al empezar; luego la cuenta que indica cada paso
- **Pantalla:** Sin sesión: la portada, Planes y Comenzar gratis

**Haz**

1. Abre **Planes** y cambia a **Facturación Anual**, con 20 % menos.
2. Pulsa **Comenzar gratis**, crea una cuenta y un espacio de trabajo con datos inventados.
3. Ya dentro, abre **Productos y BOM › Artículos**: está vacío.
4. En **Administración › Suscripción** pulsa **Mejorar plan**, elige **Intermedio**, **Transferencia Bancaria / QR**, escribe un número de transacción y pulsa **Enviar comprobante**.

**Debe verse**

- Cuatro planes. **Gratis** no vence y trae el ciclo MRP completo, con 3 usuarios, 2 almacenes y 100 artículos.
- La empresa nueva no ve nada de Muebles Chiquitanos.
- El plan cambia al momento y **Reportes** aparece en el menú.

**Di:** Una sola base compartida con la columna `id_empresa` (`@TenantId` de Hibernate). La empresa sale del token firmado: la cabecera `X-Tenant-Id` se ignora. La competencia limita lo gratis por volumen, no por función: Katana, Odoo y Zoho lo hacen así. La tarjeta se confirma sola; QR y transferencia se aprueban solos porque el banco no avisa, y el Super Admin los revisa después en Pagos.

### 2. Tres niveles de usuario (Requisito 2 · HU-49)

- **Cuenta:** Rosa Justiniano (Admin de Muebles Chiquitanos), `rosa.justiniano@muebleschiquitanos.test`
- **Pantalla:** Administración › Usuarios, y Roles y permisos

**Haz**

1. Muestra la columna **Nivel** en **Usuarios** y los roles del sistema frente a los propios en **Roles y permisos**.
2. En vivo: **Nuevo rol** *Catalogador*, con **Consultar** y **Crear** en Productos y Artículos.
3. En **Usuarios › Editar usuario**, suma ese rol a Luis Vaca. Luis vuelve a entrar y ve **Nuevo artículo**.
4. Entra con Gabriela Ribera y con Daniel Chávez.

**Debe verse**

- Gabriela, con un rol propio de solo consulta, ve las pantallas sin botones de crear.
- Daniel recibe "El usuario está desactivado: contacte al administrador".
- El Super Admin solo tiene el grupo **Plataforma** y, si escribe `/articulos`, vuelve a su consola.

**Di:** Super Admin es la plataforma y no entra a los datos de las empresas. Admin administra su empresa. Usuario hace lo que sus roles permiten. El servidor lo vuelve a validar en cada petición.

### 3. Datos inalterables, bitácora y caja negra (Requisito 3 · HU-50)

- **Cuenta:** Rosa Justiniano (Admin de Muebles Chiquitanos), `rosa.justiniano@muebleschiquitanos.test`
- **Pantalla:** Administración › Bitácora

**Haz**

1. Filtra por usuario `luis.vaca` y abre un registro.
2. Pulsa **Verificar integridad**.
3. Con el Super Admin: **Plataforma › Bitácoras**. La de la plataforma se ve sin clave. Elige una empresa, escribe la **Clave de la bitácora** y abre **Caja negra**.

**Debe verse**

- Quién, cuándo, IP, operación, petición y resultado. Las contraseñas salen enmascaradas.
- El aviso de que la cadena de hashes está íntegra.
- La caja negra compara la copia cifrada con la base: **Coinciden**.

**Di:** Triggers de PostgreSQL rechazan `UPDATE`, `DELETE` y `TRUNCATE`. Cada registro guarda el hash SHA-256 del anterior. La copia va cifrada con AES-256-GCM a Cloud Storage, y `scripts/leer-bitacora.py` la lee sin pasar por la web.

### 4. Reportes en cuatro niveles (Requisito 4 · HU-51)

- **Cuenta:** Rosa Justiniano (Admin de Muebles Chiquitanos), `rosa.justiniano@muebleschiquitanos.test`
- **Pantalla:** Informes › Reportes

**Haz**

1. **1. Catálogo de Reportes**: Kárdex de Movimientos, con filtros.
2. **2. Consultas QBE**: escribe *qué pedidos hay que entregar en noviembre* y pulsa **Consultar**. Prueba también *receta de cocina*.
3. **3. Tablero BI**: el gráfico de esa misma consulta.
4. **4. Asistente por voz**: pulsa **Hablar** y di *¿Qué me falta comprar esta semana?*. Otras: *¿Cuánto hay de barniz?*, *¿Quién me vende pino?*, *¿Qué pedidos están atrasados?*, *¿Cuánto vale mi inventario?*.
5. Entra con Elena Quispe y con Delfín Mamani.

**Debe verse**

- **Así lo entendimos** con cada criterio y, si respondió el modelo, la marca **Traducido con IA**. La frase sin sentido responde **No entendimos la pregunta**.
- El asistente responde con texto, tabla y **Ver y exportar en Consultas**. **Escuchar** lo lee en voz alta.
- Elena (Intermedio) no tiene la pestaña 4. Delfín (Gratis) no tiene Reportes.

**Di:** El modelo de lenguaje traduce la frase a una consulta validada; nunca genera SQL. Si no responde, contesta un intérprete local. La librería de Python para análisis (`scripts/analitica/`) lee la misma API y usa la corrida oficial vigente.

### 5. Personalización (Requisito 5 · HU-52)

- **Cuenta:** Mónica Flores (Imagen y marca (rol propio)), `monica.flores@muebleschiquitanos.test`
- **Pantalla:** Administración › Personalización

**Haz**

1. Elige un **Tema de color** y mira la **Vista previa**. Pulsa **Guardar cambios**.
2. Arrastra una opción en **Elementos del menú** y apaga otra.
3. Con cualquier cuenta: **General › Configuración**, modo oscuro y voz del asistente.

**Debe verse**

- El control de texto legible en cada color, y el cambio aplicado sin volver a entrar.
- El menú reordenado para toda la empresa.
- Ana Suárez ya usa modo oscuro: cada persona elige el suyo.

**Di:** Es por empresa, y Mónica lo hace con un rol propio: no hace falta ser Admin. Con **English** toda la web se ve en inglés (2.388 de 2.394 textos); los datos de la empresa quedan como se escribieron.

### 6. Copias de seguridad (Requisito 6 · HU-53)

- **Cuenta:** Rosa Justiniano (Admin de Muebles Chiquitanos), `rosa.justiniano@muebleschiquitanos.test`
- **Pantalla:** Administración › Respaldos

**Haz**

1. Marca **Configuración y personalización** y pulsa **Respaldar módulos elegidos**.
2. En **Personalización** cambia el color y guarda.
3. Vuelve a **Respaldos**, pulsa **Restaurar** en ese respaldo, deja **Por módulos** y confirma.
4. Muestra **Respaldos automáticos**: frecuencia, hora y cuántos conservar.

**Debe verse**

- Cada módulo dice qué guarda.
- El color vuelve al del respaldo al momento, sin recargar la página.
- Tipos **Manual** y **Automático** en la lista, con registros, tamaño y autor.

**Di:** Con una base y muchas empresas, un respaldo de toda la base no sirve para restaurar a un cliente sin pisar a los demás. Cada respaldo guarda solo las filas de la empresa, y restaurar reemplaza solo esas. Manuales en todos los planes; automáticos desde el Básico, como beneficio de pago.

### 7. Manual, agente de guía y celular (Requisito 7 · HU-54)

- **Cuenta:** Luis Vaca (Almacenero), `luis.vaca@muebleschiquitanos.test`
- **Pantalla:** Web: Ayuda, en la barra superior. Celular: la app

**Haz**

1. En la web, pulsa **Ayuda** y pregunta *¿Cómo registro una entrada?*.
2. En la app, con Luis: **Escanear y registrar**. Escanea o toca **Escribir**, elige almacén, **Entrada**, cantidad y motivo.
3. Con Rosa en la app: **Preguntar** *¿Qué pedidos están atrasados?*. En **Planificación MRP**, mantén pulsada una orden para liberarla.
4. Con el Super Admin en la app: **Nueva empresa**, **Pagos** y **Planes**.

**Debe verse**

- Los pasos del manual según el rol y el plan, con **Ir a la pantalla**.
- Luis ve Movimientos, Existencias y Artículos. El teléfono vibra al leer un código.
- La guía de **Ayuda** responde también sin conexión.

**Di:** El manual tiene un capítulo por nivel y por módulo. Lo propio del celular es el trabajo en planta: escáner, vibración, formularios táctiles y guía sin conexión.

### 8. Consola del Super Admin (Complemento)

- **Cuenta:** Super Admin, la cuenta de plataforma que entrega quien administra el proyecto
- **Pantalla:** Plataforma › Empresas, Planes, Pagos, Bitácoras, Usuarios de plataforma y Ajustes

**Haz**

1. **Empresas**: **Nueva empresa** con su Admin, sin pago. Abre **Ver empresa** y usa **Miembros**, **Nuevo miembro** y **Ajustar suscripción**.
2. **Planes**: edita precio, límites y módulos, o crea uno.
3. **Pagos**: los cobros de todas las empresas.
4. **Ajustes**: la aprobación automática de comprobantes, el banco, el registro público y un aviso para todas las empresas.

**Debe verse**

- Indicadores, empresas por plan y por estado, y **Pagos por verificar**: Panificadora La Espiga, Lácteos del Valle y Envases Potosí.
- Un cambio de plan vale de inmediato para las empresas que lo tienen.
- Teresa Calvo, de la empresa suspendida, llega a **Mi suscripción** con el aviso **Suscripción inactiva**.

**Di:** Todo lo configurable de la plataforma está aquí, sin desplegar. Lo que vive en secretos, como las claves de Stripe o de la IA, solo se muestra en **Servicios conectados**.

## Sprint 3: compras, producción, inventario e IA (15 minutos)

Los datos de demostración dejan una compra en cada estado, órdenes de producción, un lote por vencer, una toma de inventario
abierta, una versión de BOM en borrador y sugerencias de la IA.

### 1. Órdenes de compra (HU-26 a HU-29)

- **Cuenta:** Carla Rojas (Comprador), `carla.rojas@muebleschiquitanos.test`; para aprobar, Rosa.
- **Pantalla:** Compras › Órdenes de compra

**Haz:** mira los contadores (**Borradores**, **Por aprobar**, **Por recibir**, **Recibidas**); abre la orden en borrador y pulsa
**Enviar a aprobar**; con Rosa, **Aprobar**; abre la que está **Recibida en parte** y mira sus recepciones; **Descargar PDF**;
pestaña **Evaluación de proveedores**.

**Debe verse:** cada orden con su proveedor, total en BOB y estado; el puntaje de cada proveedor.

**Di:** Las órdenes salen del MRP agrupadas por el proveedor predeterminado y su precio. Quien compra no aprueba: lo hace quien
tiene el permiso. La recepción mete la mercadería al almacén con su origen y su lote.

### 2. Recibir en el celular (HU-45) y avisos push (HU-46)

- **Cuenta:** Luis Vaca (Almacenero) en la app; Ana Suárez para el MRP; el Super Admin para la plataforma.

**Haz:** en la app, **Recibir compras**, abre la orden aprobada, **Escanear** (o **Escribir** el código), **Anotar** y
**Registrar recepción**. Luego **Ajustes › Avisos en este teléfono › Enviar un aviso de prueba**, con la app abierta.

**Debe verse:** el aviso de que el código no es de la orden si se escanea otro; cada línea de una orden del MRP con su
fecha (**Para el**); el aviso de prueba arriba de la pantalla y en la bandeja, también con la app abierta; tocarlo abre
**Alertas**.

**Di:** Los avisos se encienden solos al iniciar sesión, con cualquier cuenta, y a cada uno le llega lo de su rol: al
almacén, el stock bajo y los lotes por vencer; a planificación, un solo resumen por corrida del MRP (no una notificación por
excepción); a quien aprueba, las compras por aprobar; al Super Admin, los pagos por verificar y las empresas nuevas.

### 3. Órdenes de producción (HU-30 a HU-33)

- **Cuenta:** Marco Gutiérrez (Jefe de producción), `marco.gutierrez@muebleschiquitanos.test`
- **Pantalla:** Producción › Órdenes de producción

**Haz:** abre una orden **Planificada** y pulsa **Revisar y liberar**; abre la **Liberada** y **Registrar producción**; pestaña
**Merma real vs. teórica**.

**Debe verse:** qué falta de cada componente si no alcanza; al cerrar, la salida de componentes y la entrada del terminado en el
Kárdex con origen *Producción*.

### 4. Lotes, inventario físico y versiones de BOM (HU-14, HU-15, HU-09)

- **Cuentas:** Luis (lotes e inventario físico), Rosa (aprobar el ajuste), Marco (versiones).

**Haz:** **Saldos de inventario › Lotes y vencimientos** con **Solo vencidos o por vencer en 30 días**; **Inventario físico**,
abre la toma, mira la **Diferencia**; con Rosa, **Aprobar ajuste**. En **Estructuras (BOM)**, la versión 2 en borrador y
**Activar desde una fecha**.

**Di:** El lote que vence primero sale primero. El ajuste se calcula contra el saldo de hoy. El MRP explota cada semana con la
versión de la BOM que rige esa semana.

### 5. Simulación, IA e indicadores (HU-24, HU-34 a HU-36, HU-39)

- **Cuentas:** Ana (simulación e IA), Rosa (indicadores y consultas).

**Haz:** en **Ejecución MRP**, explora **SIM-2026-S45** y pulsa **Comparar con la oficial**. En **Inteligencia artificial**, el
**Pronóstico de demanda** de un producto, **Parámetros sugeridos** y **Anomalías**. En **Reportes › Tablero BI**, **Indicadores
clave**; en **Consultas QBE**, *stock por almacén* y *qué compras están atrasadas*.

**Debe verse:** la diferencia de órdenes y costo entre la simulación y la oficial; el pronóstico con su banda y qué lo calculó
(servicio de Python o cálculo local); el semáforo de cada indicador; el **Resumen por almacén** con la suma de cantidad disponible.

**Di:** La IA corre en un servicio de Python aparte; si no responde, el servidor calcula lo mismo. El modelo de lenguaje solo
traduce la pregunta a una consulta validada.

## Lo que no está, y cómo responder

| Si preguntan por | Respuesta |
|---|---|
| Mensajes del servidor en inglés | Con el idioma en inglés, la pantalla entera cambia; los mensajes que arma el servidor (errores de validación, respuestas del asistente) siguen en español. |
| CRP y capacidad de planta (Módulo 7) e integración con otros sistemas (Módulo 11) | Fuera del alcance del semestre, según el documento del grupo. |
| Permisos por componente y RLS de PostgreSQL | Fuera de alcance. Los permisos llegan a módulo y acción; el aislamiento lo hacen `@TenantId` y el token. |
| Renovación automática con tarjeta | No hay cobro recurrente: al vencer, la empresa renueva desde Mi suscripción. |

## Si algo no sale

| Qué pasa | Qué hacer |
|---|---|
| La primera carga tarda | Espera unos 20 segundos: el servidor estaba dormido. En la app, el aviso «El servidor está despertando» dice lo mismo. |
| No aparece Reportes | Depende del plan y del rol. Delfín (Gratis) y Carla (Comprador) no lo tienen: usa a Rosa. |
| No aparece el Asistente por voz | Solo con el plan Avanzado: Rosa lo tiene, Elena no. |
| **Hablar** no hace nada | Usa Chrome o Edge y permite el micrófono. |
| Una empresa dice que está suspendida o vencida | Es a propósito en Imprenta Gráfica Sucre y Plásticos del Sur. |
| El asistente responde sin **Traducido con IA** | El proveedor de IA llegó a su límite de la cuenta gratuita y contestó el intérprete local, que también entiende las frases de esta ruta. Vuelve solo en unos minutos. |
| La app no tiene conexión | La versión publicada apunta a la nube: revisa los datos del teléfono. La guía de Ayuda sigue funcionando. |
| El aviso de prueba no llega al teléfono | Revisa que el teléfono no esté en **No molestar** y que NexoMRP tenga permiso de notificaciones (en Android 13 o más lo pide al entrar). El aviso queda igual en **Alertas** de la web y de la app. |
| Una pantalla dice «No se pudo cargar» justo después de desplegar | Pulsa **Reintentar**: durante un par de minutos Cloud Run puede responder un error suelto mientras retira la versión anterior. |

## Cómo se comprueba esta ruta

- `scripts/e2e-web/ruta.mjs` entra con cada cuenta y verifica lo que esta ruta promete. Solo mira, así que corre también en
  producción: **Actions › Recorrido de la web** la ejecuta al terminar. Deja `ruta/resumen.md` y una captura por paso.
  Con **solo** puesto en un nombre que no es de ninguna cuenta (por ejemplo `solo-la-ruta`), se salta el recorrido completo y
  corre solo la ruta, en unos 4 minutos.
- `scripts/verificacion/ruta_en_vivo.mjs` hace en cadena las acciones en vivo, y por eso solo corre en local: pedido, plan
  maestro, MRP, liberar una orden, pegging hasta ese pedido, rol nuevo para Luis y restaurar un respaldo.

Si cambias un texto o una pantalla de esta ruta, actualiza este archivo y la comprobación.

Detalle: [Sprint 2](../sprint-2/README.md), [Sprint Especial](../sprint-especial/README.md) y
[manual de usuario](../manual-usuario/README.md).

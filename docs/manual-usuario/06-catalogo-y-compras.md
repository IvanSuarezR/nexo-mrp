# 6. Catálogo y compras

## 6.1 Artículos

**Productos y BOM › Artículos** lista los artículos con su código, descripción, tipo, origen, tiempo
de entrega (lead time), consumo anual, clase ABC y estado. En pantallas de menos de 1536 px el origen
se ve debajo de la descripción. Usa el buscador (código o descripción) y **Recargar catálogo** para
volver a cargar la lista.

**Registrar un artículo**

1. Pulsa **Nuevo artículo**.
2. Completa:
   - **Código**: único en tu empresa (por ejemplo, PROD-001). Es el que se imprime en la etiqueta y
     se escanea con el celular.
   - **Descripción**.
   - **Tipo de artículo**: materia prima, componente, subensamble o producto terminado.
   - **Origen**: comprado o fabricado, que decide si el MRP sugiere órdenes de compra o de producción. Un
     **fantasma** es un kit sin stock propio: no genera órdenes y su necesidad pasa directo a sus componentes.
   - **Unidad de medida**. Si no existe, créala con **+ Nueva unidad**.
   - **Lead time**: días que tarda en llegar o en fabricarse.
   - **Consumo anual proyectado**: se usa para la clasificación ABC.
3. Pulsa **Guardar**.

**Otras acciones** (en cada fila)

- **Ver detalle del artículo**: todos sus datos.
- **Editar artículo**: cambia sus datos.
- **Desactivar artículo**: deja de usarse en movimientos, pedidos y estructuras nuevas, sin perder
  su historial.
- La clase ABC de la fila abre **Cambiar clase ABC** para corregirla a mano.

**Calcular la clasificación ABC**

1. Pulsa **Calcular ABC**.
2. Pulsa **Calcular**. NexoMRP clasifica todos los artículos activos según su impacto económico,
   es decir, consumo anual por costo unitario: A concentra el 80 % de ese valor, B el 15 % y C el 5 %.
   El costo sale del precio de proveedor o de la estructura ([10.1](10-reportes.md#101-catálogo-de-reportes)).
   Un artículo sin costo queda en clase C, y si todavía no hay ningún precio registrado se usa el
   consumo en unidades; el aviso al terminar dice cuál se usó.

Los parámetros de planificación de cada artículo (lote, stock de seguridad y punto de reorden) se
definen en **Motor MRP › Políticas de lote** ([9.1](09-mrp.md#91-políticas-de-lote)).

## 6.2 Estructuras (BOM)

Una estructura dice qué componentes y cuántos lleva un artículo fabricado.

**Productos y BOM › Estructuras (BOM)** lista las estructuras con su artículo, fecha, cantidad de
componentes y estado. Busca con **Buscar artículo…** y **Buscar**; al desplegar una fila ves sus
componentes con cantidad y merma.

**Crear una estructura**

1. Pulsa **Nueva estructura**.
2. Elige el **Artículo padre** (lo que se fabrica), la **Fecha de vigencia** y el **Estado**.
3. En **Componentes e insumos**, para cada componente elige el artículo, la **Cantidad** por unidad
   del padre y la **Merma (%)** esperada. **Agregar componente** suma una línea y **Quitar línea**
   la borra.
4. Pulsa **Crear estructura**.

**Explosión e implosión**

- **Explosión**: muestra todos los componentes de la estructura, nivel por nivel, con las
  cantidades necesarias.
- **Implosión**: muestra en qué estructuras se usa un artículo ("dónde se utiliza").

**PDF** y **Excel** exportan las estructuras.

**Versiones de una estructura**

Cambiar la receta no borra la anterior: cada cambio es una versión con su vigencia. La columna
**Versión** muestra el número y el estado (**Activa**, **Programada**, **Borrador** o **Inactiva**).

1. En la fila de la versión activa pulsa el ícono **Nueva versión (copia como borrador)**. Escribe
   **Qué cambia** (por ejemplo, "Cambio de pino a cedro") y pulsa **Crear versión 2** (o el número que
   siga). La copia queda en
   **Borrador**: edítala sin tocar la vigente.
2. Cuando esté lista, pulsa **Activar desde una fecha** en la fila del borrador, elige **Rige desde** y
   pulsa **Activar**. Desde hoy, reemplaza a la activa, que queda inactiva hasta ayer. Con una fecha
   futura queda **Programada** y pasa a activa en la primera corrida del MRP desde esa fecha.
3. El MRP usa en cada semana la versión que rige esa semana: si el cambio empieza en dos semanas, las
   órdenes de las semanas siguientes ya piden los componentes nuevos. Las órdenes de producción usan la
   versión vigente.

## 6.3 Proveedores

**Compras › Proveedores** (planes Básico o superior) lista los proveedores con su contacto,
teléfono, correo, tiempo de entrega y estado.

**Registrar un proveedor**

1. Pulsa **Nuevo proveedor**.
2. Completa la **Razón social** (única en tu empresa) y, si quieres, el **Contacto**, **Teléfono**,
   **Email** y **Tiempo de entrega** en días.
3. Pulsa **Guardar**.

**Artículos que suministra**

1. En la fila del proveedor pulsa **Artículos suministrados**.
2. Elige el artículo, su **Precio unitario** y la **Entrega** en días; marca **Predeterminado** si es
   el proveedor principal de ese artículo.
3. Pulsa **Agregar**. **Editar asociación** y **Quitar artículo** cambian o quitan la relación.

**Ver detalle del proveedor**, **Editar proveedor** y **Desactivar proveedor** están en cada fila.
Un proveedor desactivado conserva su historial.

**Evaluación del proveedor**: el detalle de cada proveedor muestra su puntaje de cumplimiento
([6.4](#64-órdenes-de-compra)).

## 6.4 Órdenes de compra

**Compras › Órdenes de compra** lista las compras con su proveedor, artículos, total, emisión,
entrega y estado, y arriba cuántas hay en **Borradores**, **Por aprobar**, **Por recibir** y
**Recibidas**. Busca por código, proveedor o artículo y filtra por estado.

**Crear una orden**

- **Generar desde el MRP**: elige las órdenes planificadas de compra de la última corrida oficial
  (filtra por plazo de liberación). NexoMRP arma un borrador por proveedor, con el proveedor
  predeterminado de cada artículo y su precio. Las que no tienen proveedor no se pueden elegir:
  asígnale uno en **Proveedores**. Las órdenes convertidas quedan liberadas en el MRP.
- **Nueva orden**: elige el **Proveedor**, la **Fecha de entrega** y agrega los artículos con su
  cantidad y precio (viene el precio del proveedor). Pulsa **Crear borrador**.

**Aprobar y enviar**

1. Abre la orden y pulsa **Enviar a aprobar**. Queda **Por aprobar** y quien aprueba compras recibe
   una alerta (también en el celular).
2. Quien tiene el permiso de aprobar pulsa **Aprobar** o **Rechazar** (con el motivo). Una orden
   rechazada vuelve para que quien la armó la **Corrija** y la envíe de nuevo.
3. **Descargar PDF** baja la orden para mandarla al proveedor. **Cancelar orden** la anula antes de
   recibirla.

**Recibir lo que llegó**

1. En una orden aprobada pulsa **Recibir**.
2. Elige el almacén que recibe y la fecha. Cada línea viene con lo pendiente: corrige lo que llegó.
   En los artículos que se controlan por lote escribe el **Lote** y, si tiene, el vencimiento.
3. Pulsa **Registrar recepción**. Cada artículo entra al almacén (en el Kárdex con origen *Recepción de
   compra* y el código de la orden) y la orden queda **Recibida en parte** o **Recibida**.

En el celular se recibe escaneando cada artículo ([11.11](11-app-movil.md#1111-recibir-compras)).

**Evaluación de proveedores**

La pestaña **Evaluación de proveedores** da a cada proveedor un puntaje de 0 a 100: la mitad por
entregar a tiempo y la mitad por entregar lo pedido. Cuenta las órdenes con recepciones y las aprobadas
cuya fecha de entrega ya pasó. Clase **A** desde 90, **B** desde 75.

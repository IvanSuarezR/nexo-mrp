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

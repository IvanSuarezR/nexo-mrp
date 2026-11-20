# 9. Planificación MRP

El MRP calcula, semana por semana, qué materiales hacen falta para cumplir el plan maestro: parte de
lo que se planea producir, lo baja por las estructuras (BOM), descuenta el inventario y sugiere
órdenes de compra o de producción con su fecha de liberación. Está en el grupo **Motor MRP** del menú
(todos los planes).

Antes de ejecutarlo conviene tener al día el plan maestro ([8.2](08-produccion.md#82-plan-maestro-de-producción-mps)),
las estructuras ([6.2](06-catalogo-y-compras.md#62-estructuras-bom)) y los movimientos de inventario
([7.2](07-inventario.md#72-registrar-un-movimiento)).

## 9.1 Políticas de lote

**Motor MRP › Políticas de lote** muestra, por artículo, la política de lote, sus parámetros, el
stock de seguridad y el punto de reorden. Puedes cambiarlos en la misma fila y guardarlos con su botón
**Guardar**. En pantallas de menos de 1536 px ese botón queda solo con ícono (un disco si hay cambios
por guardar, un visto si ya están guardados) y el tipo de artículo se ve debajo del código.

1. En la fila del artículo pulsa **Configuración avanzada**.
2. Elige la política:
   - **Lote a Lote (Lot-for-Lot)**: pide exactamente lo que falta cada semana.
   - **Cantidad Fija (Mínimo y Múltiplo)**: pide al menos el lote mínimo y en múltiplos del lote de
     empaque.
   - **POQ (Period Order Quantity)**: junta en un solo pedido las necesidades de varias semanas
     (indica cuántas, 1 o más).
3. Escribe el **stock de seguridad** (colchón contra imprevistos) y el **punto de reorden** (nivel
   que dispara la reposición; debe ser mayor o igual al stock de seguridad).
4. Pulsa **Guardar Parámetros**.

## 9.2 Ejecutar el MRP

1. Abre **Motor MRP › Ejecución MRP** y pulsa **Ejecutar MRP**.
2. Elige el tipo de corrida:
   - **OFICIAL**: el cálculo que se usa para comprar y producir.
   - **SIMULACIÓN**: una prueba para analizar escenarios.
3. Escribe **Observaciones** si quieres (por ejemplo, "corrida semanal") y pulsa **Iniciar
   Cálculo**.
4. Al terminar aparece "Cálculo completado" y la corrida se agrega al historial con su código,
   fecha, tipo, estado, artículos procesados y órdenes generadas.

## 9.3 Revisar una corrida

En el historial pulsa **Explorar corrida** (el primer ícono de **Acciones**) o la fila. Debajo se abre la
consola con los artículos procesados, las órdenes planificadas y las excepciones, y tres pestañas:

- **Órdenes Planificadas**: cada orden sugerida con su artículo, tipo (compra o producción),
  cantidad, fecha de **Liberación** (cuándo pedirla o empezar a fabricar), fecha **Requerida** y
  semana. Filtra por tipo y estado.
- **Matriz MRP por Artículo**: por artículo y semana, las necesidades brutas, recepciones programadas,
  inventario proyectado, necesidades netas y recepciones planificadas. Filtra por artículo.
- **Mensajes de Excepción**: avisos que requieren atención; por ejemplo, una orden cuya fecha de liberación ya
  pasó (hay que acelerarla). Cada excepción también queda en las alertas
  ([1.7](01-primeros-pasos.md#17-notificaciones-y-alertas)); al celular llega un solo aviso por corrida oficial
  con cuántas excepciones dejó ([11.12](11-app-movil.md#1112-avisos-en-el-teléfono)).

Un artículo con origen **Fantasma** (por ejemplo, un juego de herrajes que se arma junto con el
producto) no se compra ni se fabrica por separado y no tiene stock. El MRP pasa su necesidad a sus
componentes en la misma semana, con la cantidad y la merma de su estructura, sin usar su lote, su stock
de seguridad ni su tiempo de entrega. Por eso no aparece en las órdenes ni en la matriz y no cuenta entre
los artículos procesados. Si no tiene una estructura activa, su necesidad no llega a ningún componente y
la corrida avisa con la excepción **Fantasma sin estructura**: activa su estructura y vuelve a ejecutar
el MRP.

**Liberar una orden**

En **Órdenes Planificadas**, quien puede ejecutar el MRP tiene en cada orden **Liberar** (pasa a Liberada:
ya se puede comprar o fabricar) y **Cancelar**; en una cancelada, **Reabrir**. Quien solo consulta ve el
estado. El filtro de estado muestra cada grupo.

**Comparar una simulación con la corrida oficial**

Una corrida de tipo **Simulación** sirve para probar un cambio (más demanda, otra política de lote) sin
tocar el plan. En su consola pulsa **Comparar con la oficial**: verás lado a lado las órdenes planificadas
(de compra y de producción), la cantidad total, las alertas del MRP, las liberaciones vencidas, el costo de
las compras y el costo total, con la diferencia. Debajo, **Artículos que cambian** lista lo que pide de más o
de menos cada artículo y cuánto cuesta. El costo usa el precio del proveedor predeterminado o el costo de la
lista de materiales.

## 9.4 Pegging (rastreo)

El pegging responde "¿por qué el MRP pide este material?": muestra la cadena desde el pedido del
cliente hasta el producto terminado y sus componentes.

1. Abre **Motor MRP › Pegging (rastreo)**.
2. Elige la **Corrida MRP** y, si quieres, un **Artículo**.
3. Pulsa **Consultar**.

Cada grupo es un pedido, con su código y su cliente. Lo que no viene de un pedido sale del pronóstico del
plan maestro. Un artículo fantasma no aparece en el rastreo: sus componentes muestran como **Artículo
padre** el producto que lo usa.

## 9.5 Inventario proyectado y faltantes

Los reportes de inventario proyectado y de faltantes críticos de cada corrida están en
**Informes › Reportes** ([10.1](10-reportes.md#101-catálogo-de-reportes)).

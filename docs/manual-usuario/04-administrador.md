# 4. Administrador de la empresa

El Admin tiene todos los permisos de los módulos que incluye el plan de su empresa y, además,
administra la cuenta: plan y pagos ([capítulo 2](02-registro-y-plan.md)), usuarios, roles,
configuración, bitácora y respaldos. Estas opciones están en el grupo **Administración** del menú.

## 4.1 Usuarios

**Administración › Usuarios** lista las personas de tu empresa con su nivel, roles y estado. Usa el
buscador (nombre, correo, teléfono o rol) o el filtro de roles para encontrar a alguien.

**Crear un usuario**

1. Pulsa **Nuevo usuario**.
2. Completa **Nombre**, **Apellido**, **Correo electrónico**, **Contraseña** y **Confirmar
   contraseña** (mínimo 8 caracteres). El **Teléfono** es opcional.
3. Marca uno o más **Roles asignados**. Con **Administrador** la persona será Admin; con cualquier
   otro rol, Usuario ([capítulo 5](05-usuario.md)).
4. Pulsa **Crear usuario** y entrégale su correo y contraseña por un medio seguro. Puede cambiar la
   contraseña en **Mi Perfil**.

Si la empresa llegó al límite de usuarios de su plan, aparece "Límite de usuarios del plan
alcanzado" y **Ver Plan** lleva a mejorarlo.

**Editar, desactivar o activar**

- **Editar usuario**: cambia sus datos, su correo, sus roles o su contraseña.
- **Desactivar usuario**: la persona deja de poder usar NexoMRP de inmediato, también en el
  celular. No puedes desactivar tu propia cuenta, y la empresa debe conservar al menos un Admin
  activo.
- **Activar usuario**: le devuelve el acceso.

**Si alguien olvidó su contraseña**

1. En su fila pulsa **Generar enlace de recuperación** (ícono de enlace; solo en cuentas activas).
2. En **Enlace de recuperación** pulsa **Copiar enlace** y envíaselo por un medio seguro, por ejemplo
   un mensaje directo.
3. La persona abre el enlace y define su contraseña nueva. Sirve una sola vez y vence a la hora que
   indica el diálogo (30 minutos).

Úsalo cuando tu empresa no recibe los correos de recuperación ([1.3](01-primeros-pasos.md#13-recuperar-la-contraseña)).
Si el Admin es quien olvidó la contraseña, el enlace lo genera el equipo de NexoMRP.

## 4.2 Roles y permisos

**Administración › Roles y permisos** lista los roles con su descripción y la cantidad de usuarios.

- Los **roles del sistema** (Administrador, Planificador, Comprador, Almacenero y Jefe de producción)
  son de solo lectura: puedes ver sus permisos, no cambiarlos.
- Los **roles propios** los crea tu empresa con los permisos exactos que necesita.

**Crear un rol propio**

1. Pulsa **Nuevo rol**.
2. Escribe el **Nombre del rol** (por ejemplo, SUPERVISOR_PLANTA) y, si quieres, una **Descripción**.
3. Marca los permisos de cada módulo: **Consultar** muestra la opción en el menú y sus datos;
   **Crear**, **Editar** y **Desactivar** habilitan esos botones; **Ejecutar** corre el MRP;
   **Cancelar** anula pedidos; **Exportar** descarga reportes. **Todo** marca todas las acciones de un
   módulo. **Personalización de la empresa › Editar** deja a ese rol cambiar los colores, el logotipo
   y el menú de la empresa ([4.5](#45-personalización)).
4. Pulsa **Crear rol**.
5. Asígnalo en **Usuarios › Editar usuario**. Puede ser el único rol de la persona o sumarse a otros.

Para cambiar los permisos de un rol propio pulsa **Permisos**, marca o desmarca y pulsa **Guardar
cambios**. Quien tenga ese rol ve los cambios al volver a iniciar sesión.

**Eliminar un rol propio**: pulsa el ícono de la papelera en su fila y confirma con **Eliminar rol**. Solo
se puede si nadie lo tiene; si alguien lo usa, el botón queda inactivo: cámbiale el rol en **Usuarios ›
Editar usuario** y vuelve a intentarlo. Los roles del sistema no se eliminan.

## 4.3 Parámetros del sistema

**Administración › Parámetros** define:

- **Horizonte de planificación**: cuántas semanas hacia adelante calcula el MRP (botones − y +).
- **Unidad de tiempo por defecto** y **Moneda**.

Pulsa **Guardar cambios**. **Restablecer valores por defecto** vuelve a los valores iniciales.

## 4.4 Calendario de fábrica

**Administración › Calendario** muestra los días laborables de la planta en vistas **Mes**,
**Semana** y **Lista** (**Hoy** vuelve a la fecha actual).

1. Pulsa **Registrar día especial**.
2. Elige la fecha y si es **No laborable** (feriado, mantenimiento, vacaciones colectivas) o
   **Laborable especial** (un sábado de trabajo, por ejemplo).
3. Pulsa **Guardar**.

Los usuarios con permiso de consulta ven el calendario; solo quien tiene permiso de edición registra
días especiales.

## 4.5 Personalización

**Administración › Personalización** adapta NexoMRP a tu empresa. La ven el Admin y los roles con el
permiso **Personalización de la empresa** ([4.2](#42-roles-y-permisos)). Los cambios se ven al
momento en la **Vista previa**; al pulsar **Guardar cambios** (al pie de la página) se aplican a
todos los usuarios de la empresa, también en la app móvil (colores, logotipo y modo). **Descartar**
deshace lo que no guardaste.

- **Tema de color**: Azul Nexo, Esmeralda, Índigo, Vino, Naranja industrial, Grafito, Turquesa o
  Morado. **Menú claro** cambia el fondo del menú y **Ajustar colores** permite elegir colores
  propios.
- **Apariencia predeterminada**: **Claro** u **Oscuro**. Es el modo de quien elige **Como la
  empresa**; cada persona puede elegir otro en su **Configuración** ([1.10](01-primeros-pasos.md#110-configuración-y-modo-oscuro)).
- **Logotipo de empresa**: arrastra tu logotipo (PNG, JPG o SVG) o haz clic para elegirlo.
- **Idioma y menú**: **Idioma predeterminado** (Español o English), **Disposición del menú**
  (lateral izquierdo o superior) e **Iniciar con el menú contraído**. Con **English**, toda la web
  (menús, pantallas, botones, avisos y calendarios) se ve en inglés para el equipo; los datos de la
  empresa (artículos, clientes, roles propios) y los mensajes que arma el servidor quedan como se
  escribieron, y las fechas y números siguen el formato de Bolivia.
- **Elementos del menú**: arrastra cada opción por su asa (los seis puntos) para cambiar su lugar
  dentro del grupo, o usa las flechas. Apaga el interruptor de una opción para ocultarla a toda la
  empresa; **Mostrar todas** las vuelve a mostrar.

**Restablecer valores por defecto** vuelve a la apariencia original.

## 4.6 Bitácora de auditoría

**Administración › Bitácora** registra cada operación: quién la hizo, cuándo, desde qué IP, qué hizo
y con qué resultado. Los registros no se pueden editar ni borrar.

1. Filtra por **Usuario** (correo o parte de él), **Operación**, **Resultado**, fechas **Desde** y
   **Hasta**, o **IP**.
2. Pulsa **Buscar** (**Limpiar** quita los filtros).
3. Pulsa un registro para ver su detalle completo: usuario, IP, petición, datos enviados y hash.
4. Pulsa **Verificar integridad** para comprobar que ningún registro fue alterado. Si alguno lo fue,
   NexoMRP indica cuál.

## 4.7 Respaldos

**Administración › Respaldos** guarda copias de los datos de tu empresa. Solo se respaldan y
restauran los datos de tu empresa: las demás empresas no se ven afectadas.

**Respaldo manual**

1. En **Nuevo respaldo** marca los módulos que quieres guardar: Catálogo de artículos, Listas de
   materiales, Almacenes e inventario, Pedidos de clientes, Plan maestro de producción, Proveedores,
   Configuración y personalización o Corridas y resultados MRP. Sin marcar ninguno se respalda todo.
2. Pulsa **Respaldar todo** o **Respaldar módulos elegidos**.

Cada respaldo aparece en la lista con su fecha, tipo, módulos, registros, tamaño y autor. Sus
acciones son **Descargar**, **Restaurar** y **Eliminar**.

**Restaurar**

1. Pulsa **Restaurar** en el respaldo.
2. Elige el tipo:
   - **Por módulos**: los registros respaldados vuelven a su estado del respaldo; lo creado después
     se conserva.
   - **Completa**: todos los datos de la empresa vuelven al momento del respaldo. Requiere un
     respaldo de todo.
3. Pulsa **Restaurar**.

Por módulos, **Configuración y personalización** (parámetros, calendario, colores, logo y menú de la empresa
y consultas guardadas) queda igual a como estaba en el respaldo, y los colores, el logo y el menú se aplican
al momento, sin volver a entrar. No incluye la apariencia personal de cada usuario (modo oscuro, voz): esa es
de cada persona, se elige en **Configuración** y se mantiene. Cada módulo dice qué guarda al elegirlo.

**Respaldos automáticos** (plan Básico o superior)

1. Activa **Respaldar automáticamente**.
2. Elige la **Frecuencia** (todos los días o cada lunes), la **Hora** y cuántos respaldos
   **Conservar**.
3. Pulsa **Guardar**.

## 4.8 Suscripción

El plan, los pagos y el cambio de plan se explican en el [capítulo 2](02-registro-y-plan.md).

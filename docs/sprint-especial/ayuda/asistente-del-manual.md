# Asistente del manual (web y app móvil) (30/10/2026)

Pedido: que el manual de usuario funcione como un asistente con IA (al estilo del de BoutiqueCruz),
que responda por módulo y por rol, y que **no** repita el error de BoutiqueCruz, donde el Super Admin
o una persona con el rol correcto recibía "no tiene el rol o permiso". Punto 7 del Sprint Especial
(manual y agente de guía). Manual de usuario: [1.11](../../manual-usuario/01-primeros-pasos.md#111-ayuda-el-asistente-del-manual)
y [11.9](../../manual-usuario/11-app-movil.md#119-ayuda-el-asistente-de-la-app).

## Cómo responde

1. **Perfil** (`PerfilAyuda`): nivel (Super Admin, Admin o Usuario), roles y permisos del token sin
   prefijos (`ROLE_`, `PERMISO_`) y en mayúsculas, y los **módulos vigentes del plan** leídos de la
   base (`SaasService.obtenerModulosPorEmpresa`), no los del token: tras un cambio de plan responde con
   el plan nuevo sin volver a iniciar sesión. El Admin tiene todos los permisos de su plan.
2. **Temas** (`BaseConocimientoAyuda`): `resources/ayuda/web.json` (~60 temas de la web, también los del
   Super Admin) y `resources/ayuda/movil.json` (copia exacta de `mobile/assets/guia.json`). Cada tema
   tiene título, preguntas de ejemplo, claves, pasos, ruta o pantalla, permisos, módulo y alcance
   (`empresa`, `admin`, `gestion`, `plataforma` o `todos`).
3. **Búsqueda**: palabras sin tildes ni signos, por raíz ("registro" ≈ "registrar"; dos palabras de
   cuatro letras del mismo largo, como "logo" y "logs", no). Gana el tema que **explica más palabras
   de la pregunta**; a igual cobertura, el de más puntaje (una clave rara vale más que una común, y un
   punto más si la palabra está en el título o en las preguntas de ejemplo; +10 si la pregunta es una
   de ejemplo).
4. **Bloqueo**: se busca entre todos los temas y entre los de la persona. Si el más pertinente no está
   a su alcance y lo suyo apenas se parece, se explica el motivo (`NIVEL`, `PERMISO` o `PLAN`) y a
   quién pedirlo, en vez de responder con otra cosa. Lo suyo gana si explica tantas palabras como el
   tema bloqueado y está a un punto o menos.
5. **Otro ámbito**: al elegir qué explicar, los temas del otro lado pierden 3 puntos (los de la
   plataforma para alguien de una empresa; los del trabajo en las empresas para el Super Admin) y en
   un empate gana el propio. Quien pregunta casi siempre habla de su lado: "¿cómo creo un usuario para
   mi equipo?" es **Crear un usuario** para el Admin y **Dar acceso a otra persona del equipo de
   NexoMRP** para el Super Admin.
6. **Redacción** (`RedactorAyudaIa`): con un proveedor compatible con OpenAI (`ASISTENTE_IA_ENDPOINT`,
   `ASISTENTE_IA_API_KEY`, `ASISTENTE_IA_MODELO`; el mismo de las consultas QBE) el modelo redacta
   **solo** con los bloques `MANUAL` (temas permitidos) y `NO_DISPONIBLE` (el bloqueo y su motivo), con
   temperatura 0,2, 15 s de tiempo máximo y los últimos 6 turnos de la conversación. Sin clave, si
   tarda o falla, responde con los pasos del manual (`motor: LOCAL`) y nadie ve un error.

## API

| Método y ruta | Qué |
|---|---|
| `GET /api/ayuda?canal=web\|movil&ruta=/...` | Temas que la persona puede consultar y preguntas sugeridas (primero las de la pantalla abierta) y `conIa` |
| `POST /api/ayuda/preguntar` | `{pregunta, canal, historial}` → `{respuesta, motor (IA\|LOCAL), temas, sugerencias, bloqueado {tema, motivo, explicacion}}` |

Disponible para los tres niveles: `PlataformaAccesoInterceptor` deja pasar `/api/ayuda` al Super Admin
y `SuscripcionInterceptor` no la bloquea a una empresa sin suscripción activa (así puede preguntar
cómo pagar).

## Pantallas

- **Web**: botón **Ayuda** de la barra superior → panel `layout/asistente/asistente-ayuda.ts` con el
  servicio `core/ayuda/asistente-ayuda.service.ts` (la conversación se olvida al cerrar sesión). El
  ejemplo del campo es la primera pregunta sugerida para esa persona. La etiqueta de una respuesta
  bloqueada dice el motivo (`textoBloqueo`): **No disponible para tu nivel**, **Tu rol no tiene este
  permiso** o **No incluido en tu plan**. **Ir a la pantalla** lleva a la ruta del tema.
- **App**: pestaña **Ayuda** (`mobile/lib/pantallas/ayuda.dart`): pregunta al servidor con
  `canal: movil` y, sin conexión, responde la guía local (`lib/guia.dart`, mismo criterio de búsqueda).
  Muestra **Respuesta con IA** o el motivo del bloqueo y el botón **Abrir…** cuando la tarea tiene
  pantalla en la app.

## Revisión por rol (30/10/2026)

Con un script que imita la búsqueda se barrieron unas 50 preguntas escritas como las haría una
persona ("¿cómo agrego un miembro a mi empresa?", "¿cómo cambio el logo?", "¿quién hizo un
cambio?"…) para Super Admin, Admin, Admin con plan Gratis, Almacenero y Planificador, en web y en
celular. Se corrigieron estos errores (el primero se vio en el teléfono):

| Pregunta | Quién | Antes | Ahora |
|---|---|---|---|
| ¿Cómo creo un usuario para mi equipo? (celular) | Admin | "No disponible para tu nivel" con el tema del Super Admin | **Crear un usuario** |
| ¿Cómo agrego un miembro a mi empresa? | Admin | Bloqueo con un tema del Super Admin | **Crear un usuario** |
| ¿Cómo cambio el logo? | Almacenero, Planificador | **Bitácora** ("logo" se confundía con "logs") o **Cambiar contraseña** | **Tu rol no tiene este permiso** (personalizar) |
| ¿Cómo veo la bitácora? | Usuarios de una empresa | "Lo hace el equipo de NexoMRP" | "Lo hace el Admin de tu empresa" |
| ¿Quién hizo un cambio? | Super Admin | Bloqueo | Sus bitácoras de empresas |
| ¿Cómo cambio el plan de mi empresa? | Admin | Tema del Super Admin | **Mejorar el plan** |
| ¿Cómo cambio los colores? (celular) | Rol con permiso de personalizar | "Lo hace el Admin" | Los pasos (el tema pedía el nivel Admin en vez del permiso) |
| ¿Cómo registro un proveedor? / ¿cómo creo una lista de materiales? / ¿cómo ordeno el menú? (celular) | Todos | Movimientos, buscar artículo u órdenes MRP | Temas nuevos **En la web** |
| ¿Cómo le cambio el rol a alguien? | Todos | **Cambiar contraseña** | **Crear un rol** (se asigna en **Editar usuario**) |

## Mantener los temas

- Si cambia una pantalla, un botón o un flujo: actualiza el capítulo del manual y el tema en
  `web.json` (web) o en `mobile/assets/guia.json` (celular), y copia `guia.json` sobre
  `backend/src/main/resources/ayuda/movil.json`.
- Un tema solo responde si una de sus claves lo distingue: evita claves que usan muchos temas
  ("crear", "empresa") y agrega preguntas de ejemplo con la forma en que la gente pregunta.
- Comprueba que cada tema responda sus propias preguntas (`BaseConocimientoAyudaTest` y
  `guia_test.dart` lo hacen con todos).

## Pruebas

- `AsistenteAyudaIntegrationTest` (13): pasos para el Admin; rol propio según sus permisos; tarea del
  Admin explicada a un usuario; módulo fuera del plan con los planes que lo traen; módulos vigentes
  tras cambiar de plan; Super Admin con sus tareas y con tareas de empresa; el Admin y "su equipo";
  una palabra común no gana; un rol con permiso de personalizar; canal móvil; catálogo por pantalla y
  rol; validaciones.
- `BaseConocimientoAyudaTest` (6): cada tema responde sus preguntas, temas bien formados, raíces
  ("logo" ≠ "logs"), cobertura, perfil sin prefijos y ámbito de cada nivel.
- Web: `asistente-ayuda.service.spec.ts` (historial, olvido al cerrar sesión, formato y motivo del
  bloqueo). App: `guia_test.dart`, `guia_sincronizada_test.dart`.

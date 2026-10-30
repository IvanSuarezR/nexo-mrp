package bo.edu.uagrm.nexomrp.ayuda;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import bo.edu.uagrm.nexomrp.ayuda.AyudaDtos.Bloqueado;
import bo.edu.uagrm.nexomrp.ayuda.AyudaDtos.CatalogoAyuda;
import bo.edu.uagrm.nexomrp.ayuda.AyudaDtos.PreguntaRequest;
import bo.edu.uagrm.nexomrp.ayuda.AyudaDtos.RespuestaAyuda;
import bo.edu.uagrm.nexomrp.ayuda.AyudaDtos.TemaRespuesta;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.PlanSuscripcionResponse;
import bo.edu.uagrm.nexomrp.saas.service.SaasService;

/**
 * Asistente del manual de usuario (punto 7 del Sprint Especial), en la web y en el celular.
 *
 * <p>Busca en el manual las tareas que responden la pregunta y solo usa las que la persona puede hacer:
 * su nivel, los permisos de su sesión y los módulos que el plan de su empresa tiene hoy (no los del
 * token, que pueden ser de antes de un cambio de plan). Si la tarea existe pero no está a su alcance,
 * explica por qué y a quién pedirla en vez de decir "no tienes permiso" sin más. Con un modelo de
 * lenguaje configurado, el texto lo redacta el modelo sobre esos mismos temas; sin él, se responde con
 * los pasos del manual.
 */
@Service
public class AsistenteAyudaService {

    /** Puntos que pierde una tarea del otro lado (ver {@link PerfilAyuda#esDeOtroAmbito}). */
    private static final int DISTANCIA_OTRO_AMBITO = 3;

    private static final Set<String> SALUDOS = Set.of("hola", "buenas", "buenos dias", "buenas tardes",
            "buenas noches", "gracias", "muchas gracias", "ok", "listo", "dale", "genial");

    private static final Map<String, String> NOMBRE_MODULO = Map.ofEntries(
            Map.entry("CATALOGO", "el catálogo de artículos"),
            Map.entry("PRODUCCION_BASICA", "las estructuras (BOM)"),
            Map.entry("INVENTARIOS", "el inventario"),
            Map.entry("NOTIFICACIONES", "las alertas"),
            Map.entry("RESPALDOS", "los respaldos"),
            Map.entry("DEMANDA_PEDIDOS", "los pedidos de clientes"),
            Map.entry("PROVEEDORES", "los proveedores"),
            Map.entry("MPS", "el plan maestro de producción"),
            Map.entry("MOTOR_MRP", "el cálculo MRP"),
            Map.entry("REPORTES", "los reportes"),
            Map.entry("REPORTES_IA", "el asistente de reportes por voz"));

    private final BaseConocimientoAyuda base;
    private final RedactorAyudaIa redactor;
    private final SaasService saasService;

    public AsistenteAyudaService(BaseConocimientoAyuda base, RedactorAyudaIa redactor, SaasService saasService) {
        this.base = base;
        this.redactor = redactor;
        this.saasService = saasService;
    }

    /** Perfil de la sesión actual con los módulos vigentes del plan de su empresa. */
    public PerfilAyuda perfilActual() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        Long empresa = TenantContext.getTenantId();
        return PerfilAyuda.de(autenticacion, empresa == null ? List.of() : saasService.obtenerModulosPorEmpresa(empresa));
    }

    public CatalogoAyuda catalogo(String canal, String ruta, PerfilAyuda perfil) {
        Set<String> sugerencias = new LinkedHashSet<>();
        base.dePantalla(canal, perfil, ruta).forEach(t -> sugerencias.add(t.preguntas().getFirst()));
        sugerencias.addAll(base.sugerencias(canal, perfil, 4));
        List<TemaRespuesta> temas = base.disponibles(canal, perfil).stream().map(TemaRespuesta::de).toList();
        return new CatalogoAyuda(temas, sugerencias.stream().limit(6).toList(), redactor.habilitado());
    }

    public RespuestaAyuda preguntar(PreguntaRequest request, PerfilAyuda perfil) {
        String canal = BaseConocimientoAyuda.MOVIL.equals(request.canal())
                ? BaseConocimientoAyuda.MOVIL : BaseConocimientoAyuda.WEB;
        String pregunta = request.pregunta().trim();
        List<String> inicio = base.sugerencias(canal, perfil, 4);

        if (SALUDOS.contains(BaseConocimientoAyuda.normalizar(pregunta))) {
            return new RespuestaAyuda(
                    "¡Hola! Pregúntame cómo hacer algo en NexoMRP, por ejemplo: «" + inicio.stream().findFirst()
                            .orElse("¿Cómo cambio mi contraseña?") + "». Te respondo con los pasos según lo que tu "
                            + "rol y el plan de tu empresa permiten.",
                    "LOCAL", List.of(), inicio, null);
        }

        List<BaseConocimientoAyuda.Coincidencia> enTodos = base.coincidencias(pregunta, canal, null, 5);
        List<BaseConocimientoAyuda.Coincidencia> suyas = base.coincidencias(pregunta, canal, perfil, 3);
        List<TemaAyuda> permitidos = suyas.stream().map(BaseConocimientoAyuda.Coincidencia::tema).toList();
        // Si la tarea más pertinente no está a su alcance y lo que sí puede hacer apenas se parece, se explica
        // el motivo en vez de responder con otra cosa. Un tema propio casi tan pertinente gana: así el Super
        // Admin que pregunta por "la bitácora" recibe la de la plataforma y no "no puedes".
        BaseConocimientoAyuda.Coincidencia mejor = masPertinente(enTodos, perfil);
        boolean propioCercano = !suyas.isEmpty() && mejor != null
                && suyas.getFirst().cubiertas() >= mejor.cubiertas()
                && suyas.getFirst().puntaje() >= mejor.puntaje() - 1;
        Bloqueado bloqueado = mejor == null || perfil.puede(mejor.tema()) || propioCercano
                ? null : bloqueo(mejor.tema(), perfil);
        List<TemaAyuda> temas = bloqueado == null ? permitidos : List.of();
        List<String> noDisponibles = bloqueado == null ? List.of()
                : List.of("«" + bloqueado.tema() + "»: " + bloqueado.explicacion());

        List<String> sugerencias = temas.isEmpty()
                ? (bloqueado == null ? inicio : permitidos.stream().map(t -> t.preguntas().getFirst()).limit(3).toList())
                : temas.stream().skip(1).map(t -> t.preguntas().getFirst()).limit(3).toList();

        // No se sugiere de nuevo lo que se acaba de preguntar ni el tema ya respondido.
        String preguntada = BaseConocimientoAyuda.normalizar(pregunta);
        Set<String> respondidas = temas.stream().limit(1).flatMap(t -> t.preguntas().stream())
                .map(BaseConocimientoAyuda::normalizar).collect(Collectors.toSet());
        java.util.function.Predicate<String> nueva = s -> !BaseConocimientoAyuda.normalizar(s).equals(preguntada)
                && !respondidas.contains(BaseConocimientoAyuda.normalizar(s));
        sugerencias = sugerencias.stream().filter(nueva).toList();
        List<String> otrasPreguntas = inicio.stream().filter(nueva).toList();

        String local = respuestaLocal(canal, temas, bloqueado);
        Optional<String> redactada = redactor.redactar(pregunta, canal, perfil, temas, noDisponibles,
                request.historial());
        return new RespuestaAyuda(
                redactada.orElse(local),
                redactada.isPresent() ? "IA" : "LOCAL",
                temas.stream().limit(2).map(TemaRespuesta::de).toList(),
                sugerencias.isEmpty() ? otrasPreguntas : sugerencias,
                bloqueado);
    }

    /**
     * La tarea que mejor responde la pregunta, entre todas. Las del otro lado (la plataforma para alguien de
     * una empresa, el trabajo de las empresas para el Super Admin) pesan menos: el Admin que pregunta "¿cómo
     * creo un usuario para mi equipo?" habla de su empresa, no del equipo de NexoMRP. Como al buscar, primero
     * cuenta cuántas palabras de la pregunta explica; a igual puntaje gana la del propio lado y, entre esas, la
     * que aparece antes en el manual.
     */
    private static BaseConocimientoAyuda.Coincidencia masPertinente(List<BaseConocimientoAyuda.Coincidencia> enTodos,
            PerfilAyuda perfil) {
        BaseConocimientoAyuda.Coincidencia mejor = null;
        boolean mejorEsDeOtroAmbito = false;
        for (BaseConocimientoAyuda.Coincidencia candidata : enTodos) {
            boolean otroAmbito = perfil.esDeOtroAmbito(candidata.tema());
            int puntaje = candidata.puntaje() - (otroAmbito ? DISTANCIA_OTRO_AMBITO : 0);
            boolean gana = mejor == null || candidata.cubiertas() > mejor.cubiertas()
                    || (candidata.cubiertas() == mejor.cubiertas() && (puntaje > mejor.puntaje()
                            || (puntaje == mejor.puntaje() && mejorEsDeOtroAmbito && !otroAmbito)));
            if (gana) {
                mejor = new BaseConocimientoAyuda.Coincidencia(candidata.tema(), puntaje, candidata.cubiertas());
                mejorEsDeOtroAmbito = otroAmbito;
            }
        }
        return mejor;
    }

    private String respuestaLocal(String canal, List<TemaAyuda> temas, Bloqueado bloqueado) {
        if (bloqueado != null) {
            return bloqueado.explicacion();
        }
        if (temas.isEmpty()) {
            return "No encontré eso en el manual. Prueba con otras palabras, por ejemplo el nombre de la pantalla o "
                    + "del botón, o elige una de las preguntas sugeridas.";
        }
        TemaAyuda tema = temas.getFirst();
        StringBuilder texto = new StringBuilder("**").append(tema.titulo()).append("**\n");
        for (int i = 0; i < tema.pasos().size(); i++) {
            texto.append(tema.vinetas() ? "• " : (i + 1) + ". ").append(tema.pasos().get(i)).append('\n');
        }
        if (tema.enLaWeb() && BaseConocimientoAyuda.MOVIL.equals(canal)) {
            texto.append("Esta tarea se hace en la web.");
        }
        return texto.toString().trim();
    }

    /** Por qué la persona no puede hacer la tarea y a quién pedirla, en palabras de todos los días. */
    private Bloqueado bloqueo(TemaAyuda tema, PerfilAyuda perfil) {
        PerfilAyuda.Bloqueo motivo = perfil.bloqueo(tema);
        String explicacion = switch (motivo) {
            case NIVEL -> {
                if (perfil.esSuperAdmin()) {
                    yield "Como Super Admin administras la plataforma y no trabajas dentro de las empresas: «"
                            + tema.titulo() + "» lo hace un usuario de la empresa con el permiso que corresponde. "
                            + "Desde tu consola puedes ver la empresa y su bitácora, ajustar su suscripción y "
                            + "activar, desactivar o enviar un enlace de recuperación a sus miembros.";
                }
                if ("plataforma".equals(tema.alcance())) {
                    yield "«" + tema.titulo() + "» lo hace el equipo de NexoMRP (Super Admin), no las empresas.";
                }
                yield "«" + tema.titulo() + "» lo hace el Admin de tu empresa. Pídeselo a él o pídele que te "
                        + "asigne ese nivel.";
            }
            case PLAN -> {
                String modulo = NOMBRE_MODULO.getOrDefault(tema.modulo(), "ese módulo");
                String planes = planesCon(tema.modulo());
                yield "El plan de tu empresa no incluye " + modulo + ", así que «" + tema.titulo()
                        + "» no está disponible" + (planes.isEmpty() ? "." : ": viene en " + planes + ".")
                        + (perfil.esAdmin()
                                ? " Puedes mejorar el plan en **Administración › Suscripción** › **Mejorar plan**."
                                : " El Admin de tu empresa puede mejorar el plan.");
            }
            case PERMISO -> "Tu rol no tiene el permiso para «" + tema.titulo() + "». Pide al Admin de tu "
                    + "empresa que te asigne un rol con ese permiso (en **Administración › Roles y permisos**) y "
                    + "vuelve a iniciar sesión para que se aplique.";
        };
        return new Bloqueado(tema.titulo(), motivo.name(), explicacion);
    }

    /** "el plan Avanzado" o "los planes Intermedio y Avanzado", según los planes que existen hoy. */
    private String planesCon(String modulo) {
        if (modulo == null) {
            return "";
        }
        List<String> nombres = new ArrayList<>();
        try {
            for (PlanSuscripcionResponse plan : saasService.obtenerPlanesDisponibles()) {
                if (plan.modulos() != null && plan.modulos().contains(modulo)) {
                    nombres.add(nombrePlan(plan.nombre()));
                }
            }
        } catch (RuntimeException e) {
            return "";
        }
        if (nombres.isEmpty()) {
            return "";
        }
        if (nombres.size() == 1) {
            return "el plan " + nombres.getFirst();
        }
        String ultimos = nombres.getLast();
        return "los planes " + nombres.subList(0, nombres.size() - 1).stream().collect(Collectors.joining(", "))
                + " y " + ultimos;
    }

    private static String nombrePlan(String nombre) {
        String limpio = nombre == null ? "" : nombre.trim().toLowerCase(Locale.ROOT);
        return switch (limpio) {
            case "basico" -> "Básico";
            case "gratis" -> "Gratis";
            default -> limpio.isEmpty() ? limpio : Character.toUpperCase(limpio.charAt(0)) + limpio.substring(1);
        };
    }
}

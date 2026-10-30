package bo.edu.uagrm.nexomrp.ayuda;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.ayuda.AyudaDtos.CatalogoAyuda;
import bo.edu.uagrm.nexomrp.ayuda.AyudaDtos.PreguntaRequest;
import bo.edu.uagrm.nexomrp.ayuda.AyudaDtos.RespuestaAyuda;
import jakarta.validation.Valid;

/**
 * Asistente del manual de usuario. Lo usan todos los niveles (también el Super Admin y una empresa con
 * la suscripción vencida, que necesita saber cómo renovarla); cada uno recibe solo las tareas a su
 * alcance.
 */
@RestController
@RequestMapping("/api/ayuda")
@PreAuthorize("isAuthenticated()")
public class AyudaController {

    private final AsistenteAyudaService asistente;

    public AyudaController(AsistenteAyudaService asistente) {
        this.asistente = asistente;
    }

    /** Temas disponibles y preguntas para empezar; {@code ruta} es la pantalla de la web abierta. */
    @GetMapping
    public CatalogoAyuda catalogo(
            @RequestParam(defaultValue = BaseConocimientoAyuda.WEB) String canal,
            @RequestParam(required = false) String ruta) {
        return asistente.catalogo(canal, ruta, asistente.perfilActual());
    }

    @PostMapping("/preguntar")
    public RespuestaAyuda preguntar(@Valid @RequestBody PreguntaRequest request) {
        return asistente.preguntar(request, asistente.perfilActual());
    }
}

package bo.edu.uagrm.nexomrp.ayuda;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AyudaDtos {

    private AyudaDtos() {
    }

    /**
     * @param canal     {@code web} o {@code movil}: decide con qué pasos se responde.
     * @param historial últimos turnos de la conversación, para entender "¿y para editarlo?".
     */
    public record PreguntaRequest(
            @NotBlank(message = "Escribe tu pregunta")
            @Size(max = 500, message = "La pregunta es muy larga: resúmela en una o dos frases")
            String pregunta,

            @Pattern(regexp = "web|movil", message = "El canal debe ser web o movil")
            String canal,

            @Size(max = 12)
            List<@Valid Turno> historial) {
    }

    /** Turno previo: {@code persona} o {@code asistente}. */
    public record Turno(@Size(max = 20) String rol, @Size(max = 2000) String texto) {
    }

    /**
     * @param motor     IA (lo redactó el modelo de lenguaje) o LOCAL (los pasos del manual tal cual).
     * @param temas     temas del manual en los que se basa la respuesta, con su pantalla.
     * @param bloqueado si la tarea existe pero la persona no puede hacerla, el motivo.
     */
    public record RespuestaAyuda(
            String respuesta,
            String motor,
            List<TemaRespuesta> temas,
            List<String> sugerencias,
            Bloqueado bloqueado) {
    }

    public record TemaRespuesta(
            String id,
            String titulo,
            String ruta,
            String pantalla,
            boolean enLaWeb,
            boolean vinetas,
            List<String> pasos) {

        static TemaRespuesta de(TemaAyuda tema) {
            return new TemaRespuesta(tema.id(), tema.titulo(), tema.ruta(), tema.pantalla(), tema.enLaWeb(),
                    tema.vinetas(), tema.pasos());
        }
    }

    /** @param motivo NIVEL, PERMISO o PLAN. */
    public record Bloqueado(String tema, String motivo, String explicacion) {
    }

    /** Temas que la persona puede consultar y preguntas para empezar (las de la pantalla actual primero). */
    public record CatalogoAyuda(List<TemaRespuesta> temas, List<String> sugerencias, boolean conIa) {
    }
}

package bo.edu.uagrm.nexomrp.notification.push;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import bo.edu.uagrm.nexomrp.notification.push.EnviadorPush.MensajePush;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** HU-46: el mensaje que se manda a la API HTTP v1 de Firebase, sin red. */
class FcmEnviadorPushTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void sinProyectoQuedaApagadoYNoEnvia() {
        FcmEnviadorPush enviador = new FcmEnviadorPush(new PushProperties("", ""), json);

        assertThat(enviador.activo()).isFalse();
        assertThat(enviador.enviar("token-de-prueba-de-veinte-caracteres", new MensajePush("t", "c", null, false)))
                .isEqualTo(EnviadorPush.Resultado.ERROR);
    }

    @Test
    void elMensajeLlevaNotificacionCanalYRutaParaAbrirLaPantalla() {
        FcmEnviadorPush enviador = new FcmEnviadorPush(new PushProperties("grupo-prueba", "token-fijo"), json);

        JsonNode mensaje = json.readTree(enviador.cuerpo("token-del-telefono",
                new MensajePush("Stock bajo: MAT-01", "Quedan 2 unidades", "/articulos?articuloId=4", true)))
                .path("message");

        assertThat(mensaje.path("token").asString()).isEqualTo("token-del-telefono");
        assertThat(mensaje.path("notification").path("title").asString()).isEqualTo("Stock bajo: MAT-01");
        assertThat(mensaje.path("data").path("ruta").asString()).isEqualTo("/articulos?articuloId=4");
        assertThat(mensaje.path("android").path("priority").asString()).isEqualTo("HIGH");
        assertThat(mensaje.path("android").path("notification").path("channel_id").asString())
                .isEqualTo("nexomrp_alertas");
    }

    @Test
    void soloSeBorraElTelefonoCuandoFirebaseDiceQueYaNoExiste() {
        assertThat(FcmEnviadorPush.tokenInvalido(404,
                "{\"error\":{\"status\":\"NOT_FOUND\",\"details\":[{\"errorCode\":\"UNREGISTERED\"}]}}")).isTrue();
        assertThat(FcmEnviadorPush.tokenInvalido(400,
                "{\"error\":{\"message\":\"The registration token is not a valid FCM registration token\"}}")).isTrue();
        // Un proyecto sin Firebase también da 404, pero el teléfono sigue sirviendo.
        assertThat(FcmEnviadorPush.tokenInvalido(404, "{\"error\":{\"status\":\"NOT_FOUND\"}}")).isFalse();
        assertThat(FcmEnviadorPush.tokenInvalido(500, "UNREGISTERED")).isFalse();
    }
}

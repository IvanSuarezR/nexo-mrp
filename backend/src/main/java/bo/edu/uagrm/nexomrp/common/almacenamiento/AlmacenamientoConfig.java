package bo.edu.uagrm.nexomrp.common.almacenamiento;

import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.databind.json.JsonMapper;

@Configuration
public class AlmacenamientoConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(AlmacenamientoConfig.class);

    @Bean
    AlmacenamientoObjetos almacenamientoObjetos(AlmacenamientoProperties propiedades, JsonMapper json) {
        if ("gcs".equalsIgnoreCase(propiedades.proveedor())) {
            LOGGER.info("Bitácora y respaldos en Google Cloud Storage");
            return new AlmacenamientoGcs(json, propiedades.gcsTokenAcceso());
        }
        Path raiz = Path.of(propiedades.directorioLocal());
        LOGGER.info("Bitácora y respaldos en disco local: {}", raiz.toAbsolutePath());
        return new AlmacenamientoLocal(raiz);
    }
}

package bo.edu.uagrm.nexomrp.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    @DisplayName("Una violación de unicidad responde 409 sin detalle SQL y registra el detalle en logs")
    void violacionUnicidad_noExponeSqlYRegistraDetalle() {
        SQLException sqlException = new SQLException(
                "ERROR: duplicate key value violates unique constraint \"uq_usuario_email\" "
                        + "Detail: Key (email)=(admin@example.com) already exists. "
                        + "Column email is character varying(255).",
                "23505");
        DataIntegrityViolationException exception = new DataIntegrityViolationException(
                "could not execute statement", sqlException);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/operacion");

        Logger logger = (Logger) LoggerFactory.getLogger(ApiExceptionHandler.class);
        Level previousLevel = logger.getLevel();
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.setLevel(Level.WARN);
        logger.addAppender(appender);

        ResponseEntity<ApiExceptionHandler.ApiError> response;
        try {
            response = handler.dataIntegrity(exception, request);
        } finally {
            logger.detachAppender(appender);
            logger.setLevel(previousLevel);
        }

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        ApiExceptionHandler.ApiError body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.message())
                .isEqualTo("La operación viola una restricción de unicidad (código o registro duplicado).");
        assertThat(body.details()).isEmpty();
        assertThat(body.toString())
                .doesNotContain("ERROR:")
                .doesNotContain("varying")
                .doesNotContain("uq_usuario_email")
                .doesNotContain("email")
                .doesNotContain("duplicate key");

        assertThat(appender.list)
                .anySatisfy(event -> assertThat(event.getFormattedMessage())
                        .contains("ERROR:")
                        .contains("uq_usuario_email")
                        .contains("varying"));
    }
}

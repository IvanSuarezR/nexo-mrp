package bo.edu.uagrm.nexomrp.common;

import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    ResponseEntity<ApiError> notFound(NotFoundException exception, HttpServletRequest request) {
        return response(HttpStatus.NOT_FOUND, exception.getMessage(), List.of(), request);
    }

    @ExceptionHandler(ConflictException.class)
    ResponseEntity<ApiError> conflict(ConflictException exception, HttpServletRequest request) {
        return response(HttpStatus.CONFLICT, exception.getMessage(), List.of(), request);
    }

    @ExceptionHandler(BadRequestException.class)
    ResponseEntity<ApiError> badRequest(BadRequestException exception, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), List.of(), request);
    }

    @ExceptionHandler(BadCredentialsException.class)
    ResponseEntity<ApiError> badCredentials(HttpServletRequest request) {
        return response(HttpStatus.UNAUTHORIZED, "Correo o contraseña incorrectos", List.of(), request);
    }

    @ExceptionHandler(DisabledException.class)
    ResponseEntity<ApiError> disabled(HttpServletRequest request) {
        return response(HttpStatus.UNAUTHORIZED, "El usuario está desactivado: contacte al administrador", List.of(), request);
    }

    @ExceptionHandler(LockedException.class)
    ResponseEntity<ApiError> locked(HttpServletRequest request) {
        return response(HttpStatus.LOCKED,
                "Acceso bloqueado temporalmente por demasiados intentos fallidos", List.of(), request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> dataIntegrity(DataIntegrityViolationException exception, HttpServletRequest request) {
        Throwable cause = exception.getMostSpecificCause();
        String sqlState = null;
        if (cause instanceof java.sql.SQLException sqlEx) {
            sqlState = sqlEx.getSQLState();
        }

        String rawMessage = cause != null ? cause.getMessage() : exception.getMessage();
        LOGGER.warn("Violación de integridad de datos en {}: {}", request.getRequestURI(), rawMessage, exception);
        String lower = rawMessage != null ? rawMessage.toLowerCase() : "";

        // Violación de Not-Null (SQLState 23502)
        if ("23502".equals(sqlState) || lower.contains("not-null") || lower.contains("null value") || lower.contains("no nulo")) {
            return response(
                    HttpStatus.BAD_REQUEST,
                    "Datos incompletos: violación de restricción no nula en la base de datos.",
                    List.of(),
                    request
            );
        }

        // Violación de Clave Foránea (SQLState 23503)
        if ("23503".equals(sqlState) || lower.contains("foreign key") || lower.contains("foránea") || lower.contains("is still referenced") || lower.contains("fk_")) {
            return response(
                    HttpStatus.CONFLICT,
                    "El registro no puede procesarse porque está referenciado por otros datos o hace referencia a una entidad inexistente.",
                    List.of(),
                    request
            );
        }

        // Violación de Unicidad (SQLState 23505)
        if ("23505".equals(sqlState) || lower.contains("unique") || lower.contains("duplicate key") || lower.contains("duplicad") || lower.contains("uq_")) {
            return response(
                    HttpStatus.CONFLICT,
                    "La operación viola una restricción de unicidad (código o registro duplicado).",
                    List.of(),
                    request
            );
        }

        // Violación de Check Constraint (SQLState 23514)
        if ("23514".equals(sqlState) || lower.contains("check constraint")) {
            return response(
                    HttpStatus.BAD_REQUEST,
                    "Los datos proporcionados no cumplen con las reglas de validación de la base de datos.",
                    List.of(),
                    request
            );
        }

        return response(
                HttpStatus.CONFLICT,
                "La operación viola una restricción de integridad de datos.",
                List.of(),
                request
        );
    }

    @ExceptionHandler({ MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class })
    ResponseEntity<ApiError> malformed(Exception exception, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, "Parámetros o cuerpo de la solicitud inválidos", List.of(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation(MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<String> details = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList();
        return response(HttpStatus.BAD_REQUEST, "Datos de entrada inválidos", details, request);
    }

    @ExceptionHandler(bo.edu.uagrm.nexomrp.saas.exception.LimitePlanExcedidoException.class)
    org.springframework.http.ProblemDetail limitePlanExcedido(bo.edu.uagrm.nexomrp.saas.exception.LimitePlanExcedidoException ex) {
        org.springframework.http.ProblemDetail pd = org.springframework.http.ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("Límite de plan excedido");
        pd.setProperty("codigo", "LIMITE_PLAN_EXCEDIDO");
        pd.setProperty("recurso", ex.getRecurso());
        pd.setProperty("limite", ex.getLimite());
        pd.setProperty("actual", ex.getActual());
        return pd;
    }

    private ResponseEntity<ApiError> response(HttpStatus status, String message, List<String> details,
            HttpServletRequest request) {
        return ResponseEntity.status(status)
                .body(new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), message,
                        request.getRequestURI(), details));
    }

    public record ApiError(Instant timestamp, int status, String error, String message, String path,
            List<String> details) {
    }
}


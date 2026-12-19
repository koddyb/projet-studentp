package fr.iris.formation.common;

import java.time.Instant;
import java.util.List;

import com.mongodb.MongoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiError> handleBusinessException(
            BusinessException exception, HttpServletRequest request) {
        return error(exception.getStatus(), exception.getCode(), exception.getMessage(),
                request.getRequestURI(), List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidationException(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<ApiError.FieldError> fieldErrors = exception.getBindingResult().getAllErrors().stream()
                .map(item -> new ApiError.FieldError(
                        item instanceof org.springframework.validation.FieldError field
                                ? field.getField() : item.getObjectName(),
                        item.getDefaultMessage()))
                .toList();
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "La requête est invalide.",
                request.getRequestURI(), fieldErrors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "La requête est invalide.",
                request.getRequestURI(), List.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleInvalidParameter(HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "La requête est invalide.",
                request.getRequestURI(), List.of());
    }

    /**
     * Everything without a dedicated handler. Left unhandled, an exception goes through the container's /error page,
     * which requires a session and would therefore answer 401 whatever the real problem is.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleOtherException(
            Exception exception, HttpServletRequest request, HttpServletResponse response) throws Exception {
        // Refused access is answered by Spring Security, and a response already being sent cannot be replaced
        if (exception instanceof AccessDeniedException || exception instanceof AuthenticationException
                || response.isCommitted()) {
            throw exception;
        }
        if (exception instanceof ErrorResponse framework && framework.getStatusCode().is4xxClientError()) {
            return frameworkError(framework, request);
        }
        if (isWriteConflict(exception)) {
            return error(HttpStatus.CONFLICT, "CONFLICT", "Modification simultanée, veuillez réessayer.",
                    request.getRequestURI(), List.of());
        }
        LOGGER.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Une erreur inattendue est survenue.",
                request.getRequestURI(), List.of());
    }

    /** Unknown route, method or media type not supported... Keeps the status and headers chosen by Spring. */
    private ResponseEntity<ApiError> frameworkError(ErrorResponse exception, HttpServletRequest request) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        ResponseEntity<ApiError> error = switch (status) {
            case BAD_REQUEST -> error(status, "VALIDATION_ERROR", "La requête est invalide.",
                    request.getRequestURI(), List.of());
            case NOT_FOUND -> error(status, "NOT_FOUND", "Ressource inexistante.",
                    request.getRequestURI(), List.of());
            case METHOD_NOT_ALLOWED -> error(status, status.name(), "Méthode HTTP non autorisée.",
                    request.getRequestURI(), List.of());
            default -> error(status, status.name(), "La requête ne peut pas être traitée.",
                    request.getRequestURI(), List.of());
        };
        HttpHeaders headers = new HttpHeaders(exception.getHeaders());
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new ResponseEntity<>(error.getBody(), headers, status);
    }

    /** Same rule as InscriptionService: never a conflict when the transaction may have been committed. */
    private boolean isWriteConflict(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof MongoException mongo && !mongo.hasErrorLabel("UnknownTransactionCommitResult")
                    && (mongo.getCode() == 112 || mongo.hasErrorLabel("TransientTransactionError"))) {
                return true;
            }
        }
        return false;
    }

    private ResponseEntity<ApiError> error(
            HttpStatus status, String code, String message, String path,
            List<ApiError.FieldError> fieldErrors) {
        ApiError body = new ApiError(Instant.now(), status.value(), code, message, path, fieldErrors);
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(body);
    }
}

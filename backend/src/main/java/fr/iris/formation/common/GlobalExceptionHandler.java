package fr.iris.formation.common;

import java.time.Instant;
import java.util.List;

import com.mongodb.MongoException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.http.converter.HttpMessageNotReadableException;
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

    /** Left to Spring Security, which writes the 401 and 403 responses. */
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    public void handleSecurityException(Exception exception) throws Exception {
        throw exception;
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleOtherException(Exception exception, HttpServletRequest request) {
        if (isWriteConflict(exception)) {
            return error(HttpStatus.CONFLICT, "CONFLICT", "Modification simultanée, veuillez réessayer.",
                    request.getRequestURI(), List.of());
        }
        if (exception instanceof ErrorResponse response && response.getStatusCode().is4xxClientError()) {
            HttpStatus status = HttpStatus.valueOf(response.getStatusCode().value());
            String code = switch (status) {
                case BAD_REQUEST -> "VALIDATION_ERROR";
                default -> status.name();
            };
            String message = switch (status) {
                case NOT_FOUND -> "Ressource inexistante.";
                case METHOD_NOT_ALLOWED -> "Méthode non autorisée.";
                case NOT_ACCEPTABLE -> "Format de réponse non disponible.";
                case UNSUPPORTED_MEDIA_TYPE -> "Type de contenu non pris en charge.";
                default -> "La requête est invalide.";
            };
            return ResponseEntity.status(status).headers(response.getHeaders())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new ApiError(Instant.now(), status.value(), code, message, request.getRequestURI(),
                            List.of()));
        }
        LOGGER.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Une erreur inattendue est survenue.",
                request.getRequestURI(), List.of());
    }

    private boolean isWriteConflict(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof MongoException mongoException
                    && !mongoException.hasErrorLabel("UnknownTransactionCommitResult")
                    && (mongoException.getCode() == 112
                    || mongoException.hasErrorLabel("TransientTransactionError"))) {
                // A transient error is not always a write conflict: keep a trace, without the server message.
                LOGGER.warn("Answering 409 to a transaction error (MongoDB code {})", mongoException.getCode());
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

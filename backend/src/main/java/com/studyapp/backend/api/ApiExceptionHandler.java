package com.studyapp.backend.api;

import com.studyapp.backend.service.AccountEmailSender.SendingLimitException;
import com.studyapp.backend.service.AuthenticationService;
import com.studyapp.backend.service.FlashcardGenerationException;
import com.studyapp.backend.service.NotionConnectionException;
import com.studyapp.backend.service.NotionReconnectRequiredException;
import com.studyapp.backend.service.ResourceNotFoundException;
import com.studyapp.backend.service.SyncService;
import com.studyapp.backend.service.AuthenticationRateLimiter.RateLimitExceededException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.net.URI;
import java.util.stream.Collectors;

@RestControllerAdvice
public class ApiExceptionHandler {
    private static final String INVALID_CREDENTIALS_CODE = "INVALID_CREDENTIALS";

    @ExceptionHandler(FlashcardGenerationException.class)
    ResponseEntity<ProblemDetail> handleGeneration(FlashcardGenerationException exception) {

        HttpStatus status = switch (exception.reason()) {
            case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
            case PROVIDER_FAILURE -> HttpStatus.BAD_GATEWAY;
            case TIMEOUT -> HttpStatus.GATEWAY_TIMEOUT;
            case QUOTA -> HttpStatus.TOO_MANY_REQUESTS;
        };

        var response = ResponseEntity.status(status);

        if (exception.retryAfterSeconds() > 0) {
            response.header(HttpHeaders.RETRY_AFTER, Long.toString(exception.retryAfterSeconds()));
        }

        return response.body(this.problem(status, exception.getMessage()));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    ProblemDetail handleNotFound(ResourceNotFoundException exception) {
        return this.problem(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(NotionReconnectRequiredException.class)
    ProblemDetail handleNotionReconnectRequired(NotionReconnectRequiredException exception) {
        return this.problem(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(NotionConnectionException.class)
    ProblemDetail handleNotionUnavailable(NotionConnectionException exception) {
        return this.problem(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
    }

    @ExceptionHandler(RateLimitExceededException.class)
    ResponseEntity<ProblemDetail> handleAuthenticationRateLimit(RateLimitExceededException exception) {
        ProblemDetail problem = this.problem(HttpStatus.TOO_MANY_REQUESTS,
                "Muitas tentativas. Aguarde antes de tentar novamente.");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(exception.retryAfterSeconds()))
                .body(problem);
    }

    @ExceptionHandler(SendingLimitException.class)
    ResponseEntity<ProblemDetail> handleEmailSendingLimit(SendingLimitException exception) {
        ProblemDetail problem = this.problem(HttpStatus.TOO_MANY_REQUESTS,
                "O envio de códigos por e-mail atingiu o limite temporário. Aguarde antes de tentar novamente.");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(exception.retryAfterSeconds()))
                .body(problem);
    }

    @ExceptionHandler(AuthenticationService.InvalidCredentialsException.class)
    ProblemDetail handleInvalidCredentials(
            AuthenticationService.InvalidCredentialsException exception) {
        // Apps installed before the code existed recognize a wrong password by this exact text.
        ProblemDetail problem = this.problem(HttpStatus.UNAUTHORIZED, "Email or password is incorrect.");
        problem.setProperty("code", INVALID_CREDENTIALS_CODE);
        return problem;
    }

    @ExceptionHandler(AuthenticationService.EmailNotVerifiedException.class)
    ProblemDetail handleUnverifiedEmail(AuthenticationService.EmailNotVerifiedException exception) {
        return this.problem(HttpStatus.FORBIDDEN, "Confirme seu e-mail antes de entrar.");
    }

    @ExceptionHandler(AuthenticationService.InvalidRefreshTokenException.class)
    ProblemDetail handleInvalidRefreshToken(
            AuthenticationService.InvalidRefreshTokenException exception) {
        return this.problem(HttpStatus.UNAUTHORIZED, "Sua sessão expirou. Entre novamente.");
    }

    @ExceptionHandler(AuthenticationService.InvalidActionCodeException.class)
    ProblemDetail handleInvalidActionCode(
            AuthenticationService.InvalidActionCodeException exception) {
        return this.problem(HttpStatus.BAD_REQUEST, "Código inválido ou vencido.");
    }

    @ExceptionHandler(SyncService.InvalidSyncChangeException.class)
    ProblemDetail handleInvalidSyncChange(SyncService.InvalidSyncChangeException exception) {
        ProblemDetail problem = this.problem(HttpStatus.BAD_REQUEST, exception.getMessage());
        problem.setProperty("changeId", exception.changeId());
        return problem;
    }

    @ExceptionHandler(SyncService.SyncConflictException.class)
    ProblemDetail handleSyncConflict(SyncService.SyncConflictException exception) {
        ProblemDetail problem = this.problem(HttpStatus.CONFLICT, exception.getMessage());
        problem.setProperty("entityType", exception.entityType());
        problem.setProperty("entityId", exception.entityId());
        problem.setProperty("submittedVersion", exception.submittedVersion());
        problem.setProperty("currentVersion", exception.currentVersion());
        problem.setProperty("serverOperation", exception.serverOperation());
        problem.setProperty("serverPayload", exception.serverPayload());
        return problem;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail handleInvalidRequest(IllegalArgumentException exception) {
        return this.problem(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleValidation(MethodArgumentNotValidException exception) {

        String detail = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));

        return this.problem(HttpStatus.BAD_REQUEST, detail);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ProblemDetail handleParameterValidation(HandlerMethodValidationException exception) {
        return this.problem(HttpStatus.valueOf(exception.getStatusCode().value()), exception.getReason());
    }

    private ProblemDetail problem(HttpStatus status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("about:blank"));
        return problem;
    }
}

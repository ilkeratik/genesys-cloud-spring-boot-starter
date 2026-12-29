package com.ilkeratik.genesys.sample.infrastructure.web;

import com.ilkeratik.genesys.error.GenesysApiException;
import com.ilkeratik.genesys.error.GenesysBadRequestException;
import com.ilkeratik.genesys.error.GenesysForbiddenException;
import com.ilkeratik.genesys.error.GenesysNotFoundException;
import com.ilkeratik.genesys.error.GenesysRateLimitException;
import com.ilkeratik.genesys.error.GenesysServerException;
import com.ilkeratik.genesys.error.GenesysUnauthorizedException;
import com.ilkeratik.genesys.error.GenesysUnexpectedStatusException;
import com.ilkeratik.genesys.logging.GenesysCorrelation;
import com.ilkeratik.genesys.sample.domain.model.CustomerNotFoundException;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Web-layer RFC 9457 {@link ProblemDetail} translator owned by the sample app.
 * Handles domain {@link CustomerNotFoundException}, sealed {@link GenesysApiException},
 * Resilience4j failures, and request validation errors.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class GenesysProblemDetailAdvice {

    private static final Logger log = LoggerFactory.getLogger(GenesysProblemDetailAdvice.class);
    private static final String PROBLEM_TYPE_PREFIX = "https://ilkeratik.com/problems/genesys/";

    private final Clock clock;

    public GenesysProblemDetailAdvice(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler(CustomerNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleCustomerNotFound(CustomerNotFoundException ex) {
        ProblemDetail detail = createBaseProblem(
                HttpStatus.NOT_FOUND,
                "customer-not-found",
                "Customer Not Found",
                ex.getMessage()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(detail);
    }

    @ExceptionHandler(GenesysApiException.class)
    public ResponseEntity<ProblemDetail> handleGenesysException(GenesysApiException ex) {
        return switch (ex) {
            case GenesysBadRequestException bad ->
                    buildGenesysProblem(HttpStatus.BAD_REQUEST, "bad-request", "Invalid Genesys Request", bad, null);
            case GenesysUnauthorizedException unauth -> {
                log.error("Upstream Genesys OAuth authentication failed (ininCorrelationId={}): {}",
                        unauth.genesysCorrelationId(), unauth.getMessage());
                yield buildGenesysProblem(
                        HttpStatus.BAD_GATEWAY,
                        "upstream-auth-failed",
                        "Genesys Authentication Failed",
                        unauth,
                        "Upstream Genesys Cloud authentication failed; check OAuth client configuration."
                );
            }
            case GenesysForbiddenException forbidden ->
                    buildGenesysProblem(HttpStatus.FORBIDDEN, "forbidden", "Genesys Access Denied", forbidden, null);
            case GenesysNotFoundException notFound ->
                    buildGenesysProblem(HttpStatus.NOT_FOUND, "not-found", "Genesys Resource Not Found", notFound, null);
            case GenesysRateLimitException rateLimit -> buildRateLimitProblem(rateLimit);
            case GenesysServerException server -> {
                log.error("Upstream Genesys Cloud error status={} ininCorrelationId={}: {}",
                        server.httpStatus(), server.genesysCorrelationId(), server.getMessage());
                yield buildGenesysProblem(
                        HttpStatus.BAD_GATEWAY, "upstream-error", "Genesys Cloud Upstream Error", server, null);
            }
            case GenesysUnexpectedStatusException unexpected -> {
                HttpStatus status = HttpStatus.resolve(unexpected.httpStatus());
                yield buildGenesysProblem(
                        status != null ? status : HttpStatus.BAD_GATEWAY,
                        "api-error",
                        "Genesys Cloud API Error",
                        unexpected,
                        null
                );
            }
        };
    }

    @ExceptionHandler(CallNotPermittedException.class)
    public ResponseEntity<ProblemDetail> handleCircuitOpen(CallNotPermittedException ex) {
        log.warn("Genesys Cloud circuit breaker is OPEN: {}", ex.getMessage());
        ProblemDetail detail = createBaseProblem(
                HttpStatus.SERVICE_UNAVAILABLE,
                "circuit-open",
                "Genesys Cloud Circuit Breaker Open",
                "Genesys Cloud circuit breaker is open; requests are temporarily fast-failed."
        );
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(detail);
    }

    @ExceptionHandler(RequestNotPermitted.class)
    public ResponseEntity<ProblemDetail> handleClientRateLimited(RequestNotPermitted ex) {
        ProblemDetail detail = createBaseProblem(
                HttpStatus.TOO_MANY_REQUESTS,
                "client-rate-limited",
                "Client-Side Rate Limit Exceeded",
                "Client-side Genesys rate limit exceeded; retry shortly."
        );
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(detail);
    }

    @ExceptionHandler(BulkheadFullException.class)
    public ResponseEntity<ProblemDetail> handleBulkheadFull(BulkheadFullException ex) {
        ProblemDetail detail = createBaseProblem(
                HttpStatus.SERVICE_UNAVAILABLE,
                "bulkhead-full",
                "Concurrency Limit Reached",
                "Too many concurrent Genesys API requests are currently in flight."
        );
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(detail);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException ex) {
        List<Map<String, String>> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> Map.of(
                        "field", err.getField(),
                        "message", err.getDefaultMessage() != null ? err.getDefaultMessage() : "invalid"
                ))
                .toList();
        ProblemDetail detail = createBaseProblem(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Validation Failed",
                "One or more request fields failed validation."
        );
        detail.setProperty("errors", fieldErrors);
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(detail);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(ConstraintViolationException ex) {
        List<Map<String, String>> violations = ex.getConstraintViolations().stream()
                .map(v -> Map.of(
                        "field", v.getPropertyPath().toString(),
                        "message", v.getMessage()
                ))
                .toList();
        ProblemDetail detail = createBaseProblem(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Validation Failed",
                "One or more request parameters failed validation."
        );
        detail.setProperty("errors", violations);
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(detail);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleUnreadableBody(HttpMessageNotReadableException ex) {
        ProblemDetail detail = createBaseProblem(
                HttpStatus.BAD_REQUEST,
                "malformed-request",
                "Malformed Request Body",
                "Request body could not be parsed as valid JSON."
        );
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(detail);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String message = "Parameter '" + ex.getName() + "' has an invalid value.";
        ProblemDetail detail = createBaseProblem(
                HttpStatus.BAD_REQUEST,
                "invalid-parameter",
                "Invalid Request Parameter",
                message
        );
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(detail);
    }

    private ResponseEntity<ProblemDetail> buildRateLimitProblem(GenesysRateLimitException ex) {
        ProblemDetail detail = createBaseProblem(
                HttpStatus.TOO_MANY_REQUESTS,
                "rate-limited",
                "Genesys Rate Limit Exceeded",
                ex.getMessage()
        );
        attachGenesysMetadata(detail, ex);
        if (ex.limitCount() != null) {
            detail.setProperty("limitCount", ex.limitCount());
        }
        if (ex.limitAllowed() != null) {
            detail.setProperty("limitAllowed", ex.limitAllowed());
        }
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON);
        if (ex.retryAfterSeconds() != null && ex.retryAfterSeconds() > 0) {
            builder.header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.retryAfterSeconds()));
            detail.setProperty("retryAfterSeconds", ex.retryAfterSeconds());
        }
        return builder.body(detail);
    }

    private ResponseEntity<ProblemDetail> buildGenesysProblem(
            HttpStatus status,
            String typeSlug,
            String title,
            GenesysApiException ex,
            String overrideDetail
    ) {
        ProblemDetail detail = createBaseProblem(
                status,
                typeSlug,
                title,
                overrideDetail != null ? overrideDetail : ex.getMessage()
        );
        attachGenesysMetadata(detail, ex);
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(detail);
    }

    private ProblemDetail createBaseProblem(HttpStatus status, String typeSlug, String title, String detailMessage) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detailMessage);
        problem.setType(URI.create(PROBLEM_TYPE_PREFIX + typeSlug));
        problem.setTitle(title);
        problem.setProperty("timestamp", Instant.now(clock).toString());
        String correlationId = MDC.get(GenesysCorrelation.MDC_KEY);
        if (correlationId != null) {
            problem.setProperty("correlationId", correlationId);
        }
        return problem;
    }

    private void attachGenesysMetadata(ProblemDetail detail, GenesysApiException ex) {
        if (ex.errorCode() != null) {
            detail.setProperty("genesysErrorCode", ex.errorCode());
        }
        if (ex.genesysCorrelationId() != null) {
            detail.setProperty("genesysCorrelationId", ex.genesysCorrelationId());
        }
        if (ex.contextId() != null) {
            detail.setProperty("genesysContextId", ex.contextId());
        }
    }
}

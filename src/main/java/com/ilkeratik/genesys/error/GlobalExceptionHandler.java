package com.ilkeratik.genesys.error;

import com.ilkeratik.genesys.logging.CorrelationAndAuditFilter;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String PROBLEM_TYPE_PREFIX = "https://ilkeratik.com/problems/genesys/";

    @ExceptionHandler(GenesysBadRequestException.class)
    public ResponseEntity<ProblemDetail> handleBadRequest(GenesysBadRequestException ex) {
        return buildGenesysProblem(HttpStatus.BAD_REQUEST, "bad-request", "Invalid Genesys Request", ex, null);
    }

    @ExceptionHandler(GenesysUnauthorizedException.class)
    public ResponseEntity<ProblemDetail> handleUnauthorized(GenesysUnauthorizedException ex) {
        log.error("Upstream Genesys OAuth authentication failed (ininCorrelationId={}): {}",
                ex.genesysCorrelationId(), ex.getMessage());
        return buildGenesysProblem(
                HttpStatus.BAD_GATEWAY,
                "upstream-auth-failed",
                "Genesys Authentication Failed",
                ex,
                "Upstream Genesys Cloud authentication failed; check OAuth client configuration."
        );
    }

    @ExceptionHandler(GenesysForbiddenException.class)
    public ResponseEntity<ProblemDetail> handleForbidden(GenesysForbiddenException ex) {
        return buildGenesysProblem(HttpStatus.FORBIDDEN, "forbidden", "Genesys Access Denied", ex, null);
    }

    @ExceptionHandler(GenesysNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(GenesysNotFoundException ex) {
        return buildGenesysProblem(HttpStatus.NOT_FOUND, "not-found", "Genesys Resource Not Found", ex, null);
    }

    @ExceptionHandler(GenesysRateLimitException.class)
    public ResponseEntity<ProblemDetail> handleRateLimit(GenesysRateLimitException ex) {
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

    @ExceptionHandler(GenesysServerException.class)
    public ResponseEntity<ProblemDetail> handleServerError(GenesysServerException ex) {
        log.error("Upstream Genesys Cloud error status={} ininCorrelationId={}: {}",
                ex.httpStatus(), ex.genesysCorrelationId(), ex.getMessage());
        return buildGenesysProblem(HttpStatus.BAD_GATEWAY, "upstream-error", "Genesys Cloud Upstream Error", ex, null);
    }

    @ExceptionHandler(GenesysApiException.class)
    public ResponseEntity<ProblemDetail> handleGenericGenesysError(GenesysApiException ex) {
        HttpStatus status = HttpStatus.resolve(ex.httpStatus());
        if (status == null) {
            status = HttpStatus.BAD_GATEWAY;
        }
        return buildGenesysProblem(status, "api-error", "Genesys Cloud API Error", ex, null);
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
        problem.setProperty("timestamp", Instant.now().toString());
        String correlationId = MDC.get(CorrelationAndAuditFilter.CORRELATION_ID_MDC_KEY);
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

package com.learne.backend.shared.api;

import com.learne.backend.ai.grammar.dto.GrammarCheckFailureResponse;
import com.learne.backend.ai.grammar.service.GrammarCheckFailedException;
import com.learne.backend.ratelimit.RateLimitErrorResponse;
import com.learne.backend.ratelimit.RateLimitErrorResponseFactory;
import com.learne.backend.ratelimit.RateLimitException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(RateLimitException.class)
    ResponseEntity<RateLimitErrorResponse> handleRateLimitException(RateLimitException exception) {
        return RateLimitErrorResponseFactory.response(exception);
    }

    @ExceptionHandler(GrammarCheckFailedException.class)
    ResponseEntity<GrammarCheckFailureResponse> handleGrammarCheckFailedException(
            GrammarCheckFailedException exception) {
        return ResponseEntity.status(exception.getStatus())
                .body(new GrammarCheckFailureResponse(exception.getCheckId(), "FAILED", exception.getMessage()));
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiErrorResponse> handleApiException(ApiException exception) {
        return ResponseEntity.status(exception.getStatus()).body(new ApiErrorResponse(exception.getMessage(),
                exception instanceof CodedApiException coded ? coded.getCode() : null));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ApiErrorResponse> handleResponseStatusException(ResponseStatusException exception) {
        HttpStatusCode status = exception.getStatusCode();
        String message = exception.getReason() != null && !exception.getReason().isBlank()
                ? exception.getReason()
                : "Request failed.";
        String code = status.value() == HttpStatus.TOO_MANY_REQUESTS.value()
                && "AI daily quota reached.".equals(message)
                ? "AI_QUOTA_EXCEEDED"
                : null;
        return ResponseEntity.status(status).body(new ApiErrorResponse(message, code));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiErrorResponse> handleValidationException() {
        return ResponseEntity.badRequest().body(new ApiErrorResponse("Invalid request."));
    }
}

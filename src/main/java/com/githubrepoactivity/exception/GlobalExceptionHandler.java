package com.githubrepoactivity.exception;

import com.githubrepoactivity.model.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;

import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UserNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleUserNotFoundException(UserNotFoundException ex, WebRequest request) {
        return ErrorResponse.builder()
                .message(ex.getMessage())
                .status(HttpStatus.NOT_FOUND.value())
                .error("User Not Found")
                .timestamp(Instant.now().toString())
                .path(request.getDescription(false))
                .build();
    }

    @ExceptionHandler(RateLimitExceededException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public ErrorResponse handleRateLimitExceededException(RateLimitExceededException ex, WebRequest request) {
        return ErrorResponse.builder()
                .message(ex.getMessage() + ". Remaining requests: " + ex.getRemainingRequests() + 
                        ". Reset time: " + ex.getResetTime())
                .status(HttpStatus.TOO_MANY_REQUESTS.value())
                .error("Rate Limit Exceeded")
                .timestamp(Instant.now().toString())
                .path(request.getDescription(false))
                .build();
    }

    @ExceptionHandler(GithubApiException.class)
    public ResponseEntity<ErrorResponse> handleGithubApiException(GithubApiException ex, WebRequest request) {
        // Determine appropriate HTTP status based on GitHub API status
        HttpStatus httpStatus = determineHttpStatus(ex.getStatus());
        
        ErrorResponse errorResponse = ErrorResponse.builder()
                .message(ex.getMessage())
                .status(httpStatus.value())
                .error("GitHub API Error")
                .timestamp(Instant.now().toString())
                .path(request.getDescription(false))
                .build();
                
        return ResponseEntity.status(httpStatus).body(errorResponse);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidationError(MethodArgumentNotValidException ex, WebRequest request) {
        return ErrorResponse.builder()
                .message("Validation failed: " + ex.getBindingResult().getFieldError().getDefaultMessage())
                .status(HttpStatus.BAD_REQUEST.value())
                .error("Validation Error")
                .timestamp(Instant.now().toString())
                .path(request.getDescription(false))
                .build();
    }

    @ExceptionHandler(org.springframework.web.method.annotation.HandlerMethodValidationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleHandlerMethodValidationException(
            org.springframework.web.method.annotation.HandlerMethodValidationException ex, WebRequest request) {
        return ErrorResponse.builder()
                .message("Invalid input parameter")
                .status(HttpStatus.BAD_REQUEST.value())
                .error("Validation Error")
                .timestamp(Instant.now().toString())
                .path(request.getDescription(false))
                .build();
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ErrorResponse handleGenericException(Exception ex, WebRequest request) {
        return ErrorResponse.builder()
                .message(ex.getMessage())
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .error("Internal Server Error")
                .timestamp(Instant.now().toString())
                .path(request.getDescription(false))
                .build();
    }

    /**
     * Determine appropriate HTTP status code based on GitHub API status.
     */
    private HttpStatus determineHttpStatus(int githubStatus) {
        switch (githubStatus) {
            case 401:
                return HttpStatus.UNAUTHORIZED;
            case 403:
                return HttpStatus.FORBIDDEN;
            case 404:
                return HttpStatus.NOT_FOUND;
            case 422:
                return HttpStatus.UNPROCESSABLE_ENTITY;
            case 429:
                return HttpStatus.TOO_MANY_REQUESTS;
            default:
                return githubStatus >= 500 ? HttpStatus.BAD_GATEWAY : HttpStatus.BAD_REQUEST;
        }
    }
}
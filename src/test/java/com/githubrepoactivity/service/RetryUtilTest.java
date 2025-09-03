package com.githubrepoactivity.service;

import com.githubrepoactivity.exception.GithubApiException;
import com.githubrepoactivity.exception.RateLimitExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RetryUtilTest {

    @Mock
    private RateLimitManager rateLimitManager;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void testExecuteWithRetry_SuccessfulExecution() {
        // Given: Successful operation
        Supplier<String> operation = () -> "success";
        when(rateLimitManager.canMakeRequest()).thenReturn(true);

        // When: Execute with retry
        String result = RetryUtil.executeWithRetry(operation, rateLimitManager);

        // Then: Should return successful result
        assertEquals("success", result);
        verify(rateLimitManager).checkRateLimit();
        verify(rateLimitManager).decrementRemainingRequests();
    }

    @Test
    void testExecuteWithRetry_RateLimitExceeded() {
        // Given: Rate limit exceeded
        when(rateLimitManager.canMakeRequest()).thenReturn(false);
        when(rateLimitManager.getWaitTime()).thenReturn(Duration.ofMillis(100));
        doThrow(new RateLimitExceededException(LocalDateTime.now().plusHours(1), 0))
                .when(rateLimitManager).checkRateLimit();

        Supplier<String> operation = () -> "success";

        // When & Then: Should throw RateLimitExceededException after retries
        assertThrows(RateLimitExceededException.class, 
                () -> RetryUtil.executeWithRetry(operation, rateLimitManager));
    }

    @Test
    void testExecuteWithRetry_WebClientResponseException404() {
        // Given: 404 error (should not retry)
        Supplier<String> operation = () -> {
            throw WebClientResponseException.create(404, "Not Found", null, null, null);
        };
        when(rateLimitManager.canMakeRequest()).thenReturn(true);

        // When & Then: Should throw exception immediately without retries
        assertThrows(WebClientResponseException.class, 
                () -> RetryUtil.executeWithRetry(operation, rateLimitManager));
        
        verify(rateLimitManager, times(1)).checkRateLimit();
    }

    @Test
    void testExecuteWithRetry_WebClientResponseException500WithRetry() {
        // Given: 500 error (should retry)
        AtomicInteger attempts = new AtomicInteger(0);
        Supplier<String> operation = () -> {
            attempts.incrementAndGet();
            if (attempts.get() < 3) {
                throw WebClientResponseException.create(500, "Internal Server Error", null, null, null);
            }
            return "success";
        };
        when(rateLimitManager.canMakeRequest()).thenReturn(true);

        // When: Execute with retry
        String result = RetryUtil.executeWithRetry(operation, rateLimitManager);

        // Then: Should succeed after retries
        assertEquals("success", result);
        assertEquals(3, attempts.get());
        verify(rateLimitManager, times(3)).checkRateLimit();
        verify(rateLimitManager, times(1)).decrementRemainingRequests();
    }

    @Test
    void testExecuteWithRetry_WebClientResponseException403RateLimit() {
        // Given: 403 error with rate limit message (should retry)
        AtomicInteger attempts = new AtomicInteger(0);
        Supplier<String> operation = () -> {
            attempts.incrementAndGet();
            if (attempts.get() < 2) {
                throw WebClientResponseException.create(403, "rate limit", null, null, null);
            }
            return "success";
        };
        when(rateLimitManager.canMakeRequest()).thenReturn(true);

        // When: Execute with retry
        String result = RetryUtil.executeWithRetry(operation, rateLimitManager);

        // Then: Should succeed after retry
        assertEquals("success", result);
        assertEquals(2, attempts.get());
    }

    @Test
    void testExecuteWithRetry_WebClientResponseException403NonRateLimit() {
        // Given: 403 error without rate limit message (should retry but eventually fail)
        Supplier<String> operation = () -> {
            throw WebClientResponseException.create(403, "Forbidden", null, null, null);
        };
        when(rateLimitManager.canMakeRequest()).thenReturn(true);

        // When & Then: Should throw GithubApiException after retries
        assertThrows(GithubApiException.class, 
                () -> RetryUtil.executeWithRetry(operation, rateLimitManager));
    }

    @Test
    void testExecuteWithRetry_NetworkError() {
        // Given: Network error (should retry)
        AtomicInteger attempts = new AtomicInteger(0);
        Supplier<String> operation = () -> {
            attempts.incrementAndGet();
            if (attempts.get() < 2) {
                throw new RuntimeException("Connection timeout");
            }
            return "success";
        };
        when(rateLimitManager.canMakeRequest()).thenReturn(true);

        // When: Execute with retry
        String result = RetryUtil.executeWithRetry(operation, rateLimitManager);

        // Then: Should succeed after retry
        assertEquals("success", result);
        assertEquals(2, attempts.get());
    }

    @Test
    void testExecuteWithRetry_NonNetworkError() {
        // Given: Non-network error (should not retry)
        Supplier<String> operation = () -> {
            throw new RuntimeException("Some other error");
        };
        when(rateLimitManager.canMakeRequest()).thenReturn(true);

        // When & Then: Should throw GithubApiException immediately
        assertThrows(GithubApiException.class, 
                () -> RetryUtil.executeWithRetry(operation, rateLimitManager));
        
        verify(rateLimitManager, times(1)).checkRateLimit();
    }

    @Test
    void testExecuteWithRetry_MaxRetriesExceeded() {
        // Given: Operation that always fails with retryable error
        Supplier<String> operation = () -> {
            throw WebClientResponseException.create(500, "Internal Server Error", null, null, null);
        };
        when(rateLimitManager.canMakeRequest()).thenReturn(true);

        // When & Then: Should throw GithubApiException after max retries
        assertThrows(GithubApiException.class, 
                () -> RetryUtil.executeWithRetry(operation, rateLimitManager));
        
        // Should have tried 4 times (initial + 3 retries)
        verify(rateLimitManager, times(4)).checkRateLimit();
    }

    @Test
    void testExecuteWithRetry_WithoutRateLimitManager() {
        // Given: No rate limit manager
        Supplier<String> operation = () -> "success";

        // When: Execute with retry
        String result = RetryUtil.executeWithRetry(operation, null);

        // Then: Should return successful result
        assertEquals("success", result);
    }

    @Test
    void testExecuteWithRetry_InterruptedException() {
        // Given: Operation that causes InterruptedException during sleep
        Supplier<String> operation = () -> {
            throw WebClientResponseException.create(500, "Internal Server Error", null, null, null);
        };
        when(rateLimitManager.canMakeRequest()).thenReturn(true);

        // Interrupt the current thread to simulate interruption during sleep
        Thread.currentThread().interrupt();

        // When & Then: Should throw RuntimeException due to interruption
        assertThrows(RuntimeException.class, 
                () -> RetryUtil.executeWithRetry(operation, rateLimitManager));
        
        // Clear the interrupted status
        Thread.interrupted();
    }
}
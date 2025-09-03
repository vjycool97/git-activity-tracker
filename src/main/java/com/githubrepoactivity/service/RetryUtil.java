package com.githubrepoactivity.service;

import com.githubrepoactivity.exception.GithubApiException;
import com.githubrepoactivity.exception.RateLimitExceededException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Utility class for implementing exponential backoff retry logic.
 *
 */
public class RetryUtil {
    
    private static final int MAX_RETRIES = 3;
    private static final long BASE_DELAY_MS = 1000; // 1 second base delay
    private static final double BACKOFF_MULTIPLIER = 2.0;
    
    /**
     * Execute a supplier with exponential backoff retry logic.
     *
     */
    public static <T> T executeWithRetry(Supplier<T> operation, RateLimitManager rateLimitManager) {
        Exception lastException = null;
        
        for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
            try {
                // Check rate limit before making request
                if (rateLimitManager != null) {
                    rateLimitManager.checkRateLimit();
                }
                
                // Execute the operation
                T result = operation.get();
                
                // Decrement remaining requests on successful call
                if (rateLimitManager != null) {
                    rateLimitManager.decrementRemainingRequests();
                }
                
                return result;
                
            } catch (RateLimitExceededException ex) {
                // For rate limit exceptions, wait for reset time
                lastException = ex;
                if (attempt < MAX_RETRIES) {
                    Duration waitTime = rateLimitManager.getWaitTime();
                    System.out.println("Rate limit exceeded. Waiting " + waitTime.toSeconds() + " seconds before retry...");
                    sleep(waitTime.toMillis());
                } else {
                    throw ex; // Re-throw on final attempt
                }
                
            } catch (WebClientResponseException ex) {
                lastException = ex;
                
                // Handle different HTTP status codes
                if (ex.getRawStatusCode() == 403) {
                    // Could be rate limiting or permissions - check if we should retry
                    if (attempt < MAX_RETRIES && isRetryableError(ex)) {
                        long delay = calculateDelay(attempt);
                        System.out.println("Retrying after " + delay + "ms due to: " + ex.getMessage());
                        sleep(delay);
                    } else {
                        throw new GithubApiException("GitHub API forbidden: " + ex.getMessage(), 403);
                    }
                } else if (ex.getRawStatusCode() == 404) {
                    // Don't retry 404 errors
                    throw ex;
                } else if (isRetryableError(ex) && attempt < MAX_RETRIES) {
                    // Retry network errors and server errors
                    long delay = calculateDelay(attempt);
                    System.out.println("Retrying after " + delay + "ms due to: " + ex.getMessage());
                    sleep(delay);
                } else {
                    throw new GithubApiException("GitHub API error: " + ex.getMessage(), ex.getRawStatusCode());
                }
                
            } catch (com.githubrepoactivity.exception.UserNotFoundException ex) {
                // Don't retry UserNotFoundException - re-throw immediately
                throw ex;
            } catch (GithubApiException ex) {
                // Don't retry GithubApiException - re-throw immediately
                throw ex;
            } catch (Exception ex) {
                lastException = ex;
                
                // For other exceptions, retry if it's a network-related issue
                if (isNetworkError(ex) && attempt < MAX_RETRIES) {
                    long delay = calculateDelay(attempt);
                    System.out.println("Retrying after " + delay + "ms due to network error: " + ex.getMessage());
                    sleep(delay);
                } else {
                    throw new GithubApiException("Unexpected error: " + ex.getMessage(), 500);
                }
            }
        }
        
        // If we've exhausted all retries, throw the last exception
        if (lastException instanceof RuntimeException) {
            throw (RuntimeException) lastException;
        } else {
            throw new GithubApiException("Failed after " + MAX_RETRIES + " retries: " + lastException.getMessage(), 500);
        }
    }
    
    /**
     * Calculate exponential backoff delay.
     */
    private static long calculateDelay(int attempt) {
        return (long) (BASE_DELAY_MS * Math.pow(BACKOFF_MULTIPLIER, attempt));
    }
    
    /**
     * Check if an error is retryable.
     */
    private static boolean isRetryableError(WebClientResponseException ex) {
        int status = ex.getRawStatusCode();
        // Retry on server errors (5xx) and some client errors (429, 403 for rate limiting)
        return status >= 500 || status == 429 || (status == 403 && ex.getMessage().contains("rate limit"));
    }
    
    /**
     * Check if an exception is a network error.
     */
    private static boolean isNetworkError(Exception ex) {
        String message = ex.getMessage();
        if (message == null) return false;
        
        return message.contains("Connection") || 
               message.contains("timeout") || 
               message.contains("network") ||
               message.contains("I/O error");
    }
    
    /**
     * Sleep for the specified duration, handling interruption.
     */
    private static void sleep(long milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Retry interrupted", ex);
        }
    }
}
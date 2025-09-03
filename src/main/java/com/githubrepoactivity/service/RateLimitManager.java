package com.githubrepoactivity.service;

import com.githubrepoactivity.exception.RateLimitExceededException;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class RateLimitManager {
    
    private static final int DEFAULT_RATE_LIMIT = 60; // Unauthenticated rate limit
    private static final int AUTHENTICATED_RATE_LIMIT = 5000; // Authenticated rate limit
    private static final int RATE_LIMIT_BUFFER = 10; // Buffer to avoid hitting exact limit
    
    private final AtomicInteger remainingRequests = new AtomicInteger(DEFAULT_RATE_LIMIT);
    private final AtomicLong resetTimeEpoch = new AtomicLong(System.currentTimeMillis() + 3600000); // Default 1 hour
    private final AtomicInteger totalLimit = new AtomicInteger(DEFAULT_RATE_LIMIT);
    
    /**
     * Check if we can make a request without hitting rate limits.
     *
     */
    public boolean canMakeRequest() {
        int remaining = remainingRequests.get();
        long resetTime = resetTimeEpoch.get();
        long currentTime = System.currentTimeMillis();
        
        // If reset time has passed, we can make requests again
        if (currentTime >= resetTime) {
            remainingRequests.set(totalLimit.get());
            return true;
        }
        
        // Check if we have enough remaining requests (with buffer)
        return remaining > RATE_LIMIT_BUFFER;
    }
    
    /**
     * Update rate limit information from GitHub API response headers.
     *
     */
    public void updateFromHeaders(HttpHeaders headers) {
        try {
            // Update remaining requests
            String remainingHeader = headers.getFirst("X-RateLimit-Remaining");
            if (remainingHeader != null) {
                remainingRequests.set(Integer.parseInt(remainingHeader));
            }
            
            // Update reset time
            String resetHeader = headers.getFirst("X-RateLimit-Reset");
            if (resetHeader != null) {
                long resetEpoch = Long.parseLong(resetHeader) * 1000; // Convert to milliseconds
                resetTimeEpoch.set(resetEpoch);
            }
            
            // Update total limit
            String limitHeader = headers.getFirst("X-RateLimit-Limit");
            if (limitHeader != null) {
                totalLimit.set(Integer.parseInt(limitHeader));
            }
        } catch (NumberFormatException ex) {
            // If headers are malformed, log and continue with current values
            System.err.println("Failed to parse rate limit headers: " + ex.getMessage());
        }
    }
    
    /**
     * Get the duration to wait before making the next request.
     *
     */
    public Duration getWaitTime() {
        long resetTime = resetTimeEpoch.get();
        long currentTime = System.currentTimeMillis();
        
        if (currentTime >= resetTime) {
            return Duration.ZERO;
        }
        
        return Duration.ofMillis(resetTime - currentTime);
    }
    
    /**
     * Get the reset time as LocalDateTime.
     */
    public LocalDateTime getResetTime() {
        return LocalDateTime.ofInstant(
            Instant.ofEpochMilli(resetTimeEpoch.get()), 
            ZoneOffset.UTC
        );
    }
    
    /**
     * Decrement the remaining requests counter.
     */
    public void decrementRemainingRequests() {
        remainingRequests.decrementAndGet();
    }
    
    /**
     * Check if rate limit is exceeded and throw exception if needed.
     *
     */
    public void checkRateLimit() {
        if (!canMakeRequest()) {
            throw new RateLimitExceededException(
                getResetTime(), 
                remainingRequests.get()
            );
        }
    }
    
    /**
     * Get current remaining requests.
     */
    public int getRemainingRequests() {
        return remainingRequests.get();
    }
    
    /**
     * Get current total limit.
     */
    public int getTotalLimit() {
        return totalLimit.get();
    }
}
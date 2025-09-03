package com.githubrepoactivity.service;

import com.githubrepoactivity.exception.RateLimitExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitManagerTest {

    private RateLimitManager rateLimitManager;

    @BeforeEach
    void setUp() {
        rateLimitManager = new RateLimitManager();
    }

    @Test
    void testCanMakeRequest_WithSufficientRequests() {
        // Given: Fresh rate limit manager with default limits
        
        // When & Then: Should be able to make requests initially
        assertTrue(rateLimitManager.canMakeRequest());
    }

    @Test
    void testUpdateFromHeaders_ValidHeaders() {
        // Given: Valid rate limit headers
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-RateLimit-Remaining", "4500");
        headers.add("X-RateLimit-Reset", String.valueOf((System.currentTimeMillis() / 1000) + 3600));
        headers.add("X-RateLimit-Limit", "5000");

        // When: Update from headers
        rateLimitManager.updateFromHeaders(headers);

        // Then: Values should be updated
        assertEquals(4500, rateLimitManager.getRemainingRequests());
        assertEquals(5000, rateLimitManager.getTotalLimit());
        assertTrue(rateLimitManager.canMakeRequest());
    }

    @Test
    void testUpdateFromHeaders_MalformedHeaders() {
        // Given: Malformed headers
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-RateLimit-Remaining", "invalid");
        headers.add("X-RateLimit-Reset", "not-a-number");

        // When: Update from headers (should not crash)
        assertDoesNotThrow(() -> rateLimitManager.updateFromHeaders(headers));

        // Then: Should still be able to make requests with default values
        assertTrue(rateLimitManager.canMakeRequest());
    }

    @Test
    void testCanMakeRequest_NearRateLimit() {
        // Given: Rate limit near exhaustion
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-RateLimit-Remaining", "5"); // Below buffer of 10
        headers.add("X-RateLimit-Reset", String.valueOf((System.currentTimeMillis() / 1000) + 3600));
        headers.add("X-RateLimit-Limit", "5000");

        // When: Update from headers
        rateLimitManager.updateFromHeaders(headers);

        // Then: Should not be able to make requests due to buffer
        assertFalse(rateLimitManager.canMakeRequest());
    }

    @Test
    void testCheckRateLimit_ThrowsException() {
        // Given: Rate limit exhausted
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-RateLimit-Remaining", "0");
        headers.add("X-RateLimit-Reset", String.valueOf((System.currentTimeMillis() / 1000) + 3600));
        headers.add("X-RateLimit-Limit", "5000");

        rateLimitManager.updateFromHeaders(headers);

        // When & Then: Should throw exception
        assertThrows(RateLimitExceededException.class, () -> rateLimitManager.checkRateLimit());
    }

    @Test
    void testGetWaitTime_FutureResetTime() {
        // Given: Reset time in the future
        long futureResetTime = (System.currentTimeMillis() / 1000) + 3600; // 1 hour from now
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-RateLimit-Reset", String.valueOf(futureResetTime));

        rateLimitManager.updateFromHeaders(headers);

        // When: Get wait time
        Duration waitTime = rateLimitManager.getWaitTime();

        // Then: Should have positive wait time
        assertTrue(waitTime.toSeconds() > 0);
        assertTrue(waitTime.toSeconds() <= 3600);
    }

    @Test
    void testGetWaitTime_PastResetTime() {
        // Given: Reset time in the past
        long pastResetTime = (System.currentTimeMillis() / 1000) - 3600; // 1 hour ago
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-RateLimit-Reset", String.valueOf(pastResetTime));

        rateLimitManager.updateFromHeaders(headers);

        // When: Get wait time
        Duration waitTime = rateLimitManager.getWaitTime();

        // Then: Should have zero wait time
        assertEquals(Duration.ZERO, waitTime);
    }

    @Test
    void testDecrementRemainingRequests() {
        // Given: Initial remaining requests
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-RateLimit-Remaining", "100");
        rateLimitManager.updateFromHeaders(headers);

        int initialRemaining = rateLimitManager.getRemainingRequests();

        // When: Decrement remaining requests
        rateLimitManager.decrementRemainingRequests();

        // Then: Should be decremented by 1
        assertEquals(initialRemaining - 1, rateLimitManager.getRemainingRequests());
    }

    @Test
    void testGetResetTime() {
        // Given: Specific reset time (1 hour from now)
        long currentTimeSeconds = System.currentTimeMillis() / 1000;
        long resetTimeEpoch = currentTimeSeconds + 3600; // 1 hour from now
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-RateLimit-Reset", String.valueOf(resetTimeEpoch));

        rateLimitManager.updateFromHeaders(headers);

        // When: Get reset time
        LocalDateTime resetTime = rateLimitManager.getResetTime();
        LocalDateTime expectedResetTime = LocalDateTime.ofInstant(
            Instant.ofEpochSecond(resetTimeEpoch), 
            ZoneOffset.UTC
        );

        // Then: Should match expected time (allowing for small differences due to execution time)
        assertNotNull(resetTime);
        assertTrue(Math.abs(java.time.Duration.between(resetTime, expectedResetTime).toSeconds()) < 2,
            "Reset time should be close to expected. Expected: " + expectedResetTime + ", Actual: " + resetTime);
    }

    @Test
    void testCanMakeRequest_AfterResetTime() {
        // Given: Reset time in the past and low remaining requests
        long pastResetTime = (System.currentTimeMillis() / 1000) - 1; // 1 second ago
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-RateLimit-Remaining", "0");
        headers.add("X-RateLimit-Reset", String.valueOf(pastResetTime));
        headers.add("X-RateLimit-Limit", "5000");

        rateLimitManager.updateFromHeaders(headers);

        // When: Check if can make request
        boolean canMakeRequest = rateLimitManager.canMakeRequest();

        // Then: Should be able to make request since reset time has passed
        assertTrue(canMakeRequest);
    }
}
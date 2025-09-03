package com.githubrepoactivity.exception;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitExceededExceptionTest {

    @Test
    void testConstructorWithMessage() {
        // Given: Exception parameters
        String message = "Custom rate limit message";
        LocalDateTime resetTime = LocalDateTime.now().plusHours(1);
        int remainingRequests = 0;

        // When: Create exception
        RateLimitExceededException exception = new RateLimitExceededException(message, resetTime, remainingRequests);

        // Then: Should have correct properties
        assertEquals(message, exception.getMessage());
        assertEquals(403, exception.getStatus());
        assertEquals(resetTime, exception.getResetTime());
        assertEquals(remainingRequests, exception.getRemainingRequests());
    }

    @Test
    void testConstructorWithoutMessage() {
        // Given: Exception parameters without custom message
        LocalDateTime resetTime = LocalDateTime.now().plusHours(1);
        int remainingRequests = 5;

        // When: Create exception
        RateLimitExceededException exception = new RateLimitExceededException(resetTime, remainingRequests);

        // Then: Should have default message and correct properties
        assertTrue(exception.getMessage().contains("GitHub API rate limit exceeded"));
        assertTrue(exception.getMessage().contains(resetTime.toString()));
        assertEquals(403, exception.getStatus());
        assertEquals(resetTime, exception.getResetTime());
        assertEquals(remainingRequests, exception.getRemainingRequests());
    }

    @Test
    void testInheritanceFromGithubApiException() {
        // Given: RateLimitExceededException
        LocalDateTime resetTime = LocalDateTime.now().plusHours(1);
        RateLimitExceededException exception = new RateLimitExceededException(resetTime, 0);

        // When & Then: Should be instance of GithubApiException
        assertInstanceOf(GithubApiException.class, exception);
        assertInstanceOf(RuntimeException.class, exception);
    }

    @Test
    void testGettersReturnCorrectValues() {
        // Given: Exception with specific values
        LocalDateTime resetTime = LocalDateTime.of(2024, 12, 25, 15, 30, 0);
        int remainingRequests = 42;
        String message = "Test message";

        RateLimitExceededException exception = new RateLimitExceededException(message, resetTime, remainingRequests);

        // When & Then: Getters should return correct values
        assertEquals(resetTime, exception.getResetTime());
        assertEquals(remainingRequests, exception.getRemainingRequests());
        assertEquals(403, exception.getStatus());
        assertEquals(message, exception.getMessage());
    }
}
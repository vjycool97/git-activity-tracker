package com.githubrepoactivity.exception;

import java.time.LocalDateTime;

public class RateLimitExceededException extends GithubApiException {
    private final LocalDateTime resetTime;
    private final int remainingRequests;

    public RateLimitExceededException(String message, LocalDateTime resetTime, int remainingRequests) {
        super(message, 403);
        this.resetTime = resetTime;
        this.remainingRequests = remainingRequests;
    }

    public RateLimitExceededException(LocalDateTime resetTime, int remainingRequests) {
        super("GitHub API rate limit exceeded. Reset time: " + resetTime, 403);
        this.resetTime = resetTime;
        this.remainingRequests = remainingRequests;
    }

    public LocalDateTime getResetTime() {
        return resetTime;
    }

    public int getRemainingRequests() {
        return remainingRequests;
    }
}
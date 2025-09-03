package com.githubrepoactivity.exception;

public class GithubApiException extends RuntimeException {
    private final int status;

    public GithubApiException(String message, int status) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
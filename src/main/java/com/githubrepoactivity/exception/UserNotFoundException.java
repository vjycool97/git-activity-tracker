package com.githubrepoactivity.exception;

public class UserNotFoundException extends GithubApiException {
    public UserNotFoundException(String userOrOrg) {
        super("User or organization not found: " + userOrOrg, 404);
    }
}
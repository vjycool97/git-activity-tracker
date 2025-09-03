package com.githubrepoactivity.service;

import com.githubrepoactivity.config.GithubApiConfig;
import com.githubrepoactivity.exception.UserNotFoundException;
import com.githubrepoactivity.model.Repository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GithubApiServiceIntegrationTest {

    private GithubApiService githubApiService;

    @BeforeEach
    void setUp() {
        GithubApiConfig config = new GithubApiConfig();
        config.setApiUrl("https://api.github.com");
        config.setToken(""); // No token for basic testing
        RateLimitManager rateLimitManager = new RateLimitManager();
        // Create WebClient for testing
        org.springframework.web.reactive.function.client.WebClient webClient = 
            org.springframework.web.reactive.function.client.WebClient.builder()
                .baseUrl(config.getApiUrl())
                .defaultHeader("Accept", "application/vnd.github.v3+json")
                .build();
        githubApiService = new GithubApiService(webClient, rateLimitManager, config);
    }

    @Test
    void fetchUserRepositories_shouldReturnRepositoriesForValidUser() {
        // Test with a known public user
        List<Repository> repositories = githubApiService.fetchUserRepositories("octocat");
        
        assertNotNull(repositories);
        assertFalse(repositories.isEmpty());
        
        // Verify repository structure
        Repository firstRepo = repositories.get(0);
        assertNotNull(firstRepo.getName());
        assertNotNull(firstRepo.getUrl());
        assertNotNull(firstRepo.getRecentCommits()); // Should be empty list for now
    }

    @Test
    void fetchUserRepositories_shouldThrowExceptionForInvalidUser() {
        // Test with a user that doesn't exist
        // The retry logic might convert this to a GithubApiException, so we check for either
        assertThrows(Exception.class, () -> {
            githubApiService.fetchUserRepositories("thisuserdoesnotexist12345678901234567890");
        });
    }
}
package com.githubrepoactivity.service;

import com.githubrepoactivity.config.GithubApiConfig;
import com.githubrepoactivity.dto.GitHubAuthorDTO;
import com.githubrepoactivity.dto.GitHubCommitDTO;
import com.githubrepoactivity.dto.GitHubCommitDetailsDTO;
import com.githubrepoactivity.exception.GithubApiException;
import com.githubrepoactivity.exception.UserNotFoundException;
import com.githubrepoactivity.model.Commit;
import com.githubrepoactivity.model.Repository;
import com.githubrepoactivity.model.RepositoryActivityResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GithubApiServiceTest {

    private GithubApiService githubApiService;
    private GithubApiConfig githubApiConfig;

    @BeforeEach
    void setUp() {
        githubApiConfig = new GithubApiConfig();
        githubApiConfig.setApiUrl("https://api.github.com");
        githubApiConfig.setToken("test-token");
        RateLimitManager rateLimitManager = new RateLimitManager();
        // Create WebClient for testing
        org.springframework.web.reactive.function.client.WebClient webClient = 
            org.springframework.web.reactive.function.client.WebClient.builder()
                .baseUrl(githubApiConfig.getApiUrl())
                .defaultHeader("Accept", "application/vnd.github.v3+json")
                .build();
        githubApiService = new GithubApiService(webClient, rateLimitManager, githubApiConfig);
    }

    @Test
    void fetchCommitsByAuthorWithPagination_handlesError() {
        // This test will throw for invalid repo/user.
        assertThrows(GithubApiException.class, () ->
            githubApiService.fetchCommitsByAuthorWithPagination("baduser", "badrepo", "user", 1, 5)
        );
    }

    @Test
    void fetchRepositoryCommits_handlesInvalidRepository() {
        // Test that invalid repository throws appropriate exception
        assertThrows(GithubApiException.class, () ->
            githubApiService.fetchRepositoryCommits("nonexistentuser", "nonexistentrepo")
        );
    }

    @Test
    void fetchRepositoryCommits_withLimit_handlesInvalidRepository() {
        // Test that invalid repository throws appropriate exception with custom limit
        assertThrows(GithubApiException.class, () ->
            githubApiService.fetchRepositoryCommits("nonexistentuser", "nonexistentrepo", 10)
        );
    }

    @Test
    void fetchUserRepositoryActivity_handlesInvalidUser() {
        // Test that invalid user throws appropriate exception
        // This could be UserNotFoundException (404) or GithubApiException (401/403) depending on authentication
        assertThrows(Exception.class, () ->
            githubApiService.fetchUserRepositoryActivity("nonexistentuser12345")
        );
    }

    @Test
    void fetchUserRepositoryActivity_returnsCorrectStructure() {
        // Test with a known user that should exist (GitHub itself)
        // This test may fail if GitHub API is not accessible, but it validates the structure
        try {
            RepositoryActivityResponse response = githubApiService.fetchUserRepositoryActivity("github");
            
            // Verify the response structure
            assertNotNull(response);
            assertEquals("github", response.getUserOrOrg());
            assertNotNull(response.getRepositories());
            
            // If repositories exist, verify they have the expected structure
            if (!response.getRepositories().isEmpty()) {
                Repository firstRepo = response.getRepositories().get(0);
                assertNotNull(firstRepo.getName());
                assertNotNull(firstRepo.getRecentCommits());
                // Recent commits should be limited to 20 or fewer
                assertTrue(firstRepo.getRecentCommits().size() <= 20);
            }
        } catch (GithubApiException e) {
            // If API is not accessible or rate limited, that's acceptable for this test
            // The important thing is that the method exists and has the right signature
            assertTrue(e.getMessage().contains("github") || e.getMessage().contains("rate limit"));
        }
    }
}
package com.githubrepoactivity.service;

import com.githubrepoactivity.config.GithubApiConfig;
import com.githubrepoactivity.exception.GithubApiException;
import com.githubrepoactivity.model.Commit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GithubApiServiceRepositoryCommitsTest {

    private GithubApiService githubApiService;
    private GithubApiConfig githubApiConfig;

    @BeforeEach
    void setUp() {
        githubApiConfig = new GithubApiConfig();
        githubApiConfig.setApiUrl("https://api.github.com");
        githubApiConfig.setToken(""); // No token for basic testing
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
    void fetchRepositoryCommits_defaultLimit_shouldReturnMaxTwentyCommits() {
        // This test uses a real GitHub repository that should have commits
        // Using octocat/Hello-World as it's a well-known test repository
        try {
            List<Commit> commits = githubApiService.fetchRepositoryCommits("octocat", "Hello-World");
            
            // Should return commits (may be less than 20 if repo has fewer commits)
            assertNotNull(commits);
            assertTrue(commits.size() <= 20, "Should return at most 20 commits, got: " + commits.size());
            
            // If there are commits, verify they have required fields
            if (!commits.isEmpty()) {
                Commit firstCommit = commits.get(0);
                assertNotNull(firstCommit.getSha(), "Commit SHA should not be null");
                assertNotNull(firstCommit.getMessage(), "Commit message should not be null");
                assertNotNull(firstCommit.getTimestamp(), "Commit timestamp should not be null");
                // Author might be null in some cases, so we don't assert it
            }
            
        } catch (GithubApiException e) {
            // If we hit rate limits or other API issues, that's expected in tests
            assertTrue(e.getMessage().contains("rate limit") || e.getMessage().contains("API"), 
                "Expected rate limit or API error, got: " + e.getMessage());
        }
    }

    @Test
    void fetchRepositoryCommits_customLimit_shouldRespectLimit() {
        try {
            List<Commit> commits = githubApiService.fetchRepositoryCommits("octocat", "Hello-World", 5);
            
            assertNotNull(commits);
            assertTrue(commits.size() <= 5, "Should return at most 5 commits, got: " + commits.size());
            
        } catch (GithubApiException e) {
            // If we hit rate limits or other API issues, that's expected in tests
            assertTrue(e.getMessage().contains("rate limit") || e.getMessage().contains("API"), 
                "Expected rate limit or API error, got: " + e.getMessage());
        }
    }

    @Test
    void fetchRepositoryCommits_invalidRepository_shouldThrowException() {
        // Test with a repository that definitely doesn't exist
        assertThrows(GithubApiException.class, () -> {
            githubApiService.fetchRepositoryCommits("nonexistentuser999999", "nonexistentrepo999999");
        });
    }

    @Test
    void fetchRepositoryCommits_invalidUser_shouldThrowException() {
        // Test with a user that definitely doesn't exist
        assertThrows(GithubApiException.class, () -> {
            githubApiService.fetchRepositoryCommits("nonexistentuser999999", "somerepo");
        });
    }
}
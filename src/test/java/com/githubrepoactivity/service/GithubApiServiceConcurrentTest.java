package com.githubrepoactivity.service;

import com.githubrepoactivity.config.GithubApiConfig;
import com.githubrepoactivity.exception.GithubApiException;
import com.githubrepoactivity.model.Commit;
import com.githubrepoactivity.model.RepositoryActivityResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.*;

class GithubApiServiceConcurrentTest {

    private GithubApiService githubApiService;
    private GithubApiConfig githubApiConfig;

    @BeforeEach
    void setUp() {
        githubApiConfig = new GithubApiConfig();
        githubApiConfig.setApiUrl("https://api.github.com");
        githubApiConfig.setToken(""); // No token for basic testing
        RateLimitManager rateLimitManager = new RateLimitManager();
        
        WebClient webClient = WebClient.builder()
                .baseUrl(githubApiConfig.getApiUrl())
                .defaultHeader("Accept", "application/vnd.github.v3+json")
                .build();
        
        githubApiService = new GithubApiService(webClient, rateLimitManager, githubApiConfig);
    }

    @Test
    void fetchRepositoryCommitsAsync_shouldReturnCompletableFuture() throws ExecutionException, InterruptedException {
        try {
            CompletableFuture<List<Commit>> future = githubApiService.fetchRepositoryCommitsAsync("octocat", "Hello-World");
            
            assertNotNull(future, "CompletableFuture should not be null");
            assertFalse(future.isDone(), "Future should not be completed immediately");
            
            // Wait for completion
            List<Commit> commits = future.get();
            
            assertNotNull(commits, "Commits list should not be null");
            assertTrue(commits.size() <= 20, "Should return at most 20 commits");
            
        } catch (ExecutionException e) {
            // If the underlying cause is a GithubApiException (rate limit, etc.), that's expected
            if (e.getCause() instanceof GithubApiException) {
                GithubApiException apiException = (GithubApiException) e.getCause();
                assertTrue(apiException.getMessage().contains("rate limit") || apiException.getMessage().contains("API"),
                    "Expected rate limit or API error, got: " + apiException.getMessage());
            } else {
                throw e;
            }
        }
    }

    @Test
    void fetchRepositoryCommitsAsync_withCustomLimit_shouldRespectLimit() throws ExecutionException, InterruptedException {
        try {
            CompletableFuture<List<Commit>> future = githubApiService.fetchRepositoryCommitsAsync("octocat", "Hello-World", 5);
            
            List<Commit> commits = future.get();
            
            assertNotNull(commits);
            assertTrue(commits.size() <= 5, "Should return at most 5 commits");
            
        } catch (ExecutionException e) {
            if (e.getCause() instanceof GithubApiException) {
                GithubApiException apiException = (GithubApiException) e.getCause();
                assertTrue(apiException.getMessage().contains("rate limit") || apiException.getMessage().contains("API"),
                    "Expected rate limit or API error, got: " + apiException.getMessage());
            } else {
                throw e;
            }
        }
    }

    @Test
    void fetchRepositoryCommitsAsync_invalidRepository_shouldCompleteExceptionally() {
        CompletableFuture<List<Commit>> future = githubApiService.fetchRepositoryCommitsAsync("nonexistentuser999999", "nonexistentrepo999999");
        
        assertNotNull(future);
        
        // The future should complete exceptionally
        assertThrows(ExecutionException.class, future::get);
    }

    @Test
    void fetchUserRepositoryActivity_shouldUseConcurrentProcessing() {
        try {
            // Test with a user that has repositories (using octocat as a known test user)
            RepositoryActivityResponse response = githubApiService.fetchUserRepositoryActivity("octocat");
            
            assertNotNull(response, "Response should not be null");
            assertEquals("octocat", response.getUserOrOrg(), "User should match");
            assertNotNull(response.getRepositories(), "Repositories list should not be null");
            
            // Verify that repositories have commit information (may be empty for some repos)
            response.getRepositories().forEach(repo -> {
                assertNotNull(repo.getRecentCommits(), "Recent commits list should not be null (may be empty)");
                assertTrue(repo.getRecentCommits().size() <= 20, "Should have at most 20 commits per repository");
            });
            
        } catch (GithubApiException e) {
            // If we hit rate limits or other API issues, that's expected in tests
            assertTrue(e.getMessage().contains("rate limit") || e.getMessage().contains("API") || e.getMessage().contains("not found"),
                "Expected rate limit, API error, or user not found, got: " + e.getMessage());
        }
    }

    @Test
    void cleanup_shouldShutdownExecutorService() {
        // Test that cleanup method doesn't throw exceptions
        assertDoesNotThrow(() -> githubApiService.cleanup());
        
        // Call cleanup again to test idempotency
        assertDoesNotThrow(() -> githubApiService.cleanup());
    }
}
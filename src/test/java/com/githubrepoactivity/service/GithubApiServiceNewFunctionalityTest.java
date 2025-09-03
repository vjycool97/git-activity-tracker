package com.githubrepoactivity.service;

import com.githubrepoactivity.config.GithubApiConfig;
import com.githubrepoactivity.dto.GitHubAuthorDTO;
import com.githubrepoactivity.dto.GitHubCommitDTO;
import com.githubrepoactivity.dto.GitHubCommitDetailsDTO;
import com.githubrepoactivity.dto.GitHubRepositoryDTO;
import com.githubrepoactivity.exception.GithubApiException;
import com.githubrepoactivity.exception.RateLimitExceededException;
import com.githubrepoactivity.exception.UserNotFoundException;
import com.githubrepoactivity.model.Commit;
import com.githubrepoactivity.model.Repository;
import com.githubrepoactivity.model.RepositoryActivityResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive unit tests for new functionality in GithubApiService.
 * Tests
 */
@ExtendWith(MockitoExtension.class)
class GithubApiServiceNewFunctionalityTest {

    @Mock
    private WebClient mockWebClient;
    
    @Mock
    private WebClient.RequestHeadersUriSpec mockUriSpec;
    
    @Mock
    private WebClient.RequestHeadersSpec mockHeadersSpec;
    
    @Mock
    private WebClient.ResponseSpec mockResponseSpec;
    
    @Mock
    private RateLimitManager mockRateLimitManager;
    
    private GithubApiService githubApiService;
    private GithubApiConfig githubApiConfig;

    @BeforeEach
    void setUp() {
        githubApiConfig = new GithubApiConfig();
        githubApiConfig.setApiUrl("https://api.github.com");
        githubApiConfig.setToken("test-token");

        // Set up WebClient mock chain
        when(mockWebClient.get()).thenReturn(mockUriSpec);
        when(mockUriSpec.uri(any(Function.class))).thenReturn(mockHeadersSpec);
        when(mockHeadersSpec.retrieve()).thenReturn(mockResponseSpec);

        githubApiService = new GithubApiService(mockWebClient, mockRateLimitManager, githubApiConfig);
    }

    // ========== Tests for fetchUserRepositories() method ==========

    @Test
    void fetchUserRepositories_withValidUser_returnsRepositories() {
        // Arrange
        GitHubRepositoryDTO[] repositoryDTOs = createMockRepositoryDTOs();
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-RateLimit-Remaining", "4999");
        headers.add("X-RateLimit-Reset", "1640995200");
        
        ResponseEntity<GitHubRepositoryDTO[]> responseEntity = 
            ResponseEntity.ok().headers(headers).body(repositoryDTOs);

        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubRepositoryDTO[].class))
            .thenReturn(Mono.just(responseEntity));

        // Act
        List<Repository> repositories = githubApiService.fetchUserRepositories("octocat");

        // Assert
        assertNotNull(repositories);
        assertEquals(2, repositories.size());
        
        Repository firstRepo = repositories.get(0);
        assertEquals("Hello-World", firstRepo.getName());
        assertEquals("My first repository on GitHub!", firstRepo.getDescription());
        assertEquals("https://github.com/octocat/Hello-World", firstRepo.getUrl());
        assertEquals("main", firstRepo.getDefaultBranch());
        assertNotNull(firstRepo.getCreatedAt());
        assertNotNull(firstRepo.getUpdatedAt());
        assertNotNull(firstRepo.getRecentCommits());
        assertTrue(firstRepo.getRecentCommits().isEmpty()); // Should be empty initially
        
        // Verify rate limit manager was updated
        verify(mockRateLimitManager).updateFromHeaders(headers);
    }

    @Test
    void fetchUserRepositories_withPagination_returnsAllRepositories() {
        // Arrange - First page with 100 repos (full page)
        GitHubRepositoryDTO[] firstPageDTOs = new GitHubRepositoryDTO[100];
        for (int i = 0; i < 100; i++) {
            firstPageDTOs[i] = createSingleRepositoryDTO("repo" + i, "Repository " + i);
        }
        HttpHeaders firstPageHeaders = new HttpHeaders();
        firstPageHeaders.add("X-RateLimit-Remaining", "4998");
        ResponseEntity<GitHubRepositoryDTO[]> firstPageResponse = 
            ResponseEntity.ok().headers(firstPageHeaders).body(firstPageDTOs);

        // Second page with 1 repo (less than per_page, indicating end)
        GitHubRepositoryDTO[] secondPageDTOs = { createSingleRepositoryDTO("repo100", "Last repository") };
        HttpHeaders secondPageHeaders = new HttpHeaders();
        secondPageHeaders.add("X-RateLimit-Remaining", "4997");
        ResponseEntity<GitHubRepositoryDTO[]> secondPageResponse = 
            ResponseEntity.ok().headers(secondPageHeaders).body(secondPageDTOs);

        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubRepositoryDTO[].class))
            .thenReturn(Mono.just(firstPageResponse))
            .thenReturn(Mono.just(secondPageResponse));

        // Act
        List<Repository> repositories = githubApiService.fetchUserRepositories("octocat");

        // Assert
        assertNotNull(repositories);
        assertEquals(101, repositories.size()); // 100 from first page + 1 from second page
        assertEquals("repo0", repositories.get(0).getName());
        assertEquals("repo99", repositories.get(99).getName());
        assertEquals("repo100", repositories.get(100).getName());
        
        // Verify WebClient was called twice (for pagination)
        verify(mockWebClient, times(2)).get();
    }

    @Test
    void fetchUserRepositories_withEmptyResponse_returnsEmptyList() {
        // Arrange
        GitHubRepositoryDTO[] emptyArray = new GitHubRepositoryDTO[0];
        ResponseEntity<GitHubRepositoryDTO[]> responseEntity = ResponseEntity.ok(emptyArray);

        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubRepositoryDTO[].class))
            .thenReturn(Mono.just(responseEntity));

        // Act
        List<Repository> repositories = githubApiService.fetchUserRepositories("emptyuser");

        // Assert
        assertNotNull(repositories);
        assertTrue(repositories.isEmpty());
    }

    @Test
    void fetchUserRepositories_withUserNotFound_throwsUserNotFoundException() {
        // Arrange
        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubRepositoryDTO[].class))
            .thenThrow(new WebClientResponseException(404, "Not Found", null, null, null, null));

        // Act & Assert
        UserNotFoundException exception = assertThrows(UserNotFoundException.class, () ->
            githubApiService.fetchUserRepositories("nonexistentuser"));
        
        assertTrue(exception.getMessage().contains("nonexistentuser"));
    }

    @Test
    void fetchUserRepositories_withRateLimitExceeded_throwsGithubApiException() {
        // Arrange
        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubRepositoryDTO[].class))
            .thenThrow(new WebClientResponseException(403, "Forbidden", null, null, null, null));

        // Act & Assert
        GithubApiException exception = assertThrows(GithubApiException.class, () ->
            githubApiService.fetchUserRepositories("someuser"));
        
        // RetryUtil handles the exception and converts it to GithubApiException
        assertNotNull(exception);
        assertTrue(exception.getMessage().contains("GitHub API forbidden") || exception.getMessage().contains("Forbidden"));
    }

    // ========== Tests for fetchRepositoryCommits() method ==========

    @Test
    void fetchRepositoryCommits_withValidRepository_returnsCommits() {
        // Arrange
        GitHubCommitDTO[] commitDTOs = createMockCommitDTOs(5); // 5 commits
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-RateLimit-Remaining", "4999");
        ResponseEntity<GitHubCommitDTO[]> responseEntity = 
            ResponseEntity.ok().headers(headers).body(commitDTOs);

        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubCommitDTO[].class))
            .thenReturn(Mono.just(responseEntity));

        // Act
        List<Commit> commits = githubApiService.fetchRepositoryCommits("octocat", "Hello-World");

        // Assert
        assertNotNull(commits);
        assertEquals(5, commits.size());
        
        Commit firstCommit = commits.get(0);
        assertEquals("abc123", firstCommit.getSha());
        assertEquals("Initial commit", firstCommit.getMessage());
        assertEquals("octocat", firstCommit.getAuthor().getLogin());
        assertNotNull(firstCommit.getTimestamp());
        
        // Verify rate limit manager was updated
        verify(mockRateLimitManager).updateFromHeaders(headers);
    }

    @Test
    void fetchRepositoryCommits_withCustomLimit_respectsLimit() {
        // Arrange
        GitHubCommitDTO[] commitDTOs = createMockCommitDTOs(10); // 10 commits available
        ResponseEntity<GitHubCommitDTO[]> responseEntity = ResponseEntity.ok(commitDTOs);

        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubCommitDTO[].class))
            .thenReturn(Mono.just(responseEntity));

        // Act - Request only 5 commits
        List<Commit> commits = githubApiService.fetchRepositoryCommits("octocat", "Hello-World", 5);

        // Assert
        assertNotNull(commits);
        assertEquals(5, commits.size()); // Should be limited to 5 even though 10 were available
    }

    @Test
    void fetchRepositoryCommits_withFewerThanRequestedCommits_returnsAllAvailable() {
        // Arrange - Repository has only 3 commits but we request 20
        GitHubCommitDTO[] commitDTOs = createMockCommitDTOs(3);
        ResponseEntity<GitHubCommitDTO[]> responseEntity = ResponseEntity.ok(commitDTOs);

        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubCommitDTO[].class))
            .thenReturn(Mono.just(responseEntity));

        // Act
        List<Commit> commits = githubApiService.fetchRepositoryCommits("octocat", "small-repo", 20);

        // Assert
        assertNotNull(commits);
        assertEquals(3, commits.size()); // Should return all 3 available commits
    }

    @Test
    void fetchRepositoryCommits_withEmptyRepository_returnsEmptyList() {
        // Arrange - Repository has no commits
        GitHubCommitDTO[] emptyArray = new GitHubCommitDTO[0];
        ResponseEntity<GitHubCommitDTO[]> responseEntity = ResponseEntity.ok(emptyArray);

        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubCommitDTO[].class))
            .thenReturn(Mono.just(responseEntity));

        // Act
        List<Commit> commits = githubApiService.fetchRepositoryCommits("octocat", "empty-repo");

        // Assert
        assertNotNull(commits);
        assertTrue(commits.isEmpty());
    }

    @Test
    void fetchRepositoryCommits_withRepositoryNotFound_throwsGithubApiException() {
        // Arrange
        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubCommitDTO[].class))
            .thenThrow(new WebClientResponseException(404, "Not Found", null, null, null, null));

        // Act & Assert
        GithubApiException exception = assertThrows(GithubApiException.class, () ->
            githubApiService.fetchRepositoryCommits("octocat", "nonexistent-repo"));
        
        assertEquals(404, exception.getStatus());
        assertTrue(exception.getMessage().contains("Repository not found"));
    }

    @Test
    void fetchRepositoryCommits_withPagination_fetchesExactly20Commits() {
        // Arrange - First page with 20 commits, second page with 10 commits
        GitHubCommitDTO[] firstPageCommits = createMockCommitDTOs(20);
        GitHubCommitDTO[] secondPageCommits = createMockCommitDTOs(10);
        
        ResponseEntity<GitHubCommitDTO[]> firstPageResponse = ResponseEntity.ok(firstPageCommits);
        ResponseEntity<GitHubCommitDTO[]> secondPageResponse = ResponseEntity.ok(secondPageCommits);

        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubCommitDTO[].class))
            .thenReturn(Mono.just(firstPageResponse))
            .thenReturn(Mono.just(secondPageResponse));

        // Act - Request exactly 20 commits (default)
        List<Commit> commits = githubApiService.fetchRepositoryCommits("octocat", "large-repo");

        // Assert
        assertNotNull(commits);
        assertEquals(20, commits.size()); // Should return exactly 20 commits
        
        // Verify only one API call was made since first page had 20 commits
        verify(mockWebClient, times(1)).get();
    }

    // ========== Tests for fetchUserRepositoryActivity() method ==========

    @Test
    void fetchUserRepositoryActivity_withValidUser_returnsCompleteResponse() {
        // Arrange - Mock repositories
        GitHubRepositoryDTO[] repositoryDTOs = createMockRepositoryDTOs();
        ResponseEntity<GitHubRepositoryDTO[]> repoResponse = ResponseEntity.ok(repositoryDTOs);

        // Mock commits for each repository
        GitHubCommitDTO[] commitDTOs = createMockCommitDTOs(3);
        ResponseEntity<GitHubCommitDTO[]> commitResponse = ResponseEntity.ok(commitDTOs);

        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubRepositoryDTO[].class))
            .thenReturn(Mono.just(repoResponse));
        when(mockResponseSpec.toEntity(GitHubCommitDTO[].class))
            .thenReturn(Mono.just(commitResponse));

        // Act
        RepositoryActivityResponse response = githubApiService.fetchUserRepositoryActivity("octocat");

        // Assert
        assertNotNull(response);
        assertEquals("octocat", response.getUserOrOrg());
        assertNotNull(response.getRepositories());
        assertEquals(2, response.getRepositories().size());
        
        // Verify each repository has commits
        for (Repository repo : response.getRepositories()) {
            assertNotNull(repo.getRecentCommits());
            assertEquals(3, repo.getRecentCommits().size());
        }
    }

    @Test
    void fetchUserRepositoryActivity_withUserNotFound_throwsUserNotFoundException() {
        // Arrange
        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubRepositoryDTO[].class))
            .thenThrow(new WebClientResponseException(404, "Not Found", null, null, null, null));

        // Act & Assert
        UserNotFoundException exception = assertThrows(UserNotFoundException.class, () ->
            githubApiService.fetchUserRepositoryActivity("nonexistentuser"));
        
        assertTrue(exception.getMessage().contains("nonexistentuser"));
    }

    // ========== Tests for async methods ==========

    @Test
    void fetchRepositoryCommitsAsync_returnsCompletableFuture() {
        // Arrange
        GitHubCommitDTO[] commitDTOs = createMockCommitDTOs(5);
        ResponseEntity<GitHubCommitDTO[]> responseEntity = ResponseEntity.ok(commitDTOs);

        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubCommitDTO[].class))
            .thenReturn(Mono.just(responseEntity));

        // Act
        CompletableFuture<List<Commit>> future = githubApiService.fetchRepositoryCommitsAsync("octocat", "Hello-World");

        // Assert
        assertNotNull(future);
        assertFalse(future.isDone()); // Should be async
        
        // Wait for completion and verify result
        List<Commit> commits = future.join();
        assertNotNull(commits);
        assertEquals(5, commits.size());
    }

    // ========== Rate Limiting and Error Handling Tests ==========

    @Test
    void fetchUserRepositories_withRateLimitHeaders_updatesRateLimitManager() {
        // Arrange
        GitHubRepositoryDTO[] repositoryDTOs = createMockRepositoryDTOs();
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-RateLimit-Remaining", "100");
        headers.add("X-RateLimit-Reset", "1640995200");
        ResponseEntity<GitHubRepositoryDTO[]> responseEntity = 
            ResponseEntity.ok().headers(headers).body(repositoryDTOs);

        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubRepositoryDTO[].class))
            .thenReturn(Mono.just(responseEntity));

        // Act
        githubApiService.fetchUserRepositories("octocat");

        // Assert
        verify(mockRateLimitManager).updateFromHeaders(headers);
    }

    @Test
    void fetchRepositoryCommits_withUnexpectedError_throwsGithubApiException() {
        // Arrange
        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubCommitDTO[].class))
            .thenThrow(new RuntimeException("Unexpected error"));

        // Act & Assert
        GithubApiException exception = assertThrows(GithubApiException.class, () ->
            githubApiService.fetchRepositoryCommits("octocat", "Hello-World"));
        
        assertEquals(500, exception.getStatus());
        assertTrue(exception.getMessage().contains("Unexpected error"));
    }

    @Test
    void fetchUserRepositories_withAuthenticationError_throwsGithubApiException() {
        // Arrange
        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(GitHubRepositoryDTO[].class))
            .thenThrow(new WebClientResponseException(401, "Unauthorized", null, null, null, null));

        // Act & Assert
        GithubApiException exception = assertThrows(GithubApiException.class, () ->
            githubApiService.fetchUserRepositories("someuser"));
        
        // RetryUtil handles the exception and converts it to GithubApiException
        assertNotNull(exception);
        assertTrue(exception.getMessage().contains("GitHub API error") || exception.getMessage().contains("Unauthorized"));
    }

    // ========== Helper Methods ==========

    private GitHubRepositoryDTO[] createMockRepositoryDTOs() {
        GitHubRepositoryDTO repo1 = createSingleRepositoryDTO("Hello-World", "My first repository on GitHub!");
        GitHubRepositoryDTO repo2 = createSingleRepositoryDTO("Spoon-Knife", "This repo is for demonstration purposes only.");
        return new GitHubRepositoryDTO[] { repo1, repo2 };
    }

    private GitHubRepositoryDTO createSingleRepositoryDTO(String name, String description) {
        GitHubRepositoryDTO repo = new GitHubRepositoryDTO();
        repo.setName(name);
        repo.setDescription(description);
        repo.setHtml_url("https://github.com/octocat/" + name);
        repo.setDefault_branch("main");
        repo.setCreated_at("2011-01-26T19:01:12Z");
        repo.setUpdated_at("2024-09-02T10:00:00Z");
        return repo;
    }

    private GitHubCommitDTO[] createMockCommitDTOs(int count) {
        GitHubCommitDTO[] commits = new GitHubCommitDTO[count];
        for (int i = 0; i < count; i++) {
            // Use different SHA for first commit to match test expectations
            String sha = (i == 0) ? "abc123" : "abc123" + i;
            String message = (i == 0) ? "Initial commit" : "Initial commit " + i;
            commits[i] = createSingleCommitDTO(sha, message);
        }
        return commits;
    }

    private GitHubCommitDTO createSingleCommitDTO(String sha, String message) {
        GitHubAuthorDTO authorDTO = new GitHubAuthorDTO();
        authorDTO.setLogin("octocat");
        authorDTO.setName("Octo Cat");
        authorDTO.setEmail("octocat@example.com");
        authorDTO.setDate("2024-09-02T10:00:00Z");

        GitHubCommitDetailsDTO detailsDTO = new GitHubCommitDetailsDTO();
        detailsDTO.setMessage(message);
        detailsDTO.setAuthor(authorDTO);

        GitHubCommitDTO commitDTO = new GitHubCommitDTO();
        commitDTO.setSha(sha);
        commitDTO.setCommit(detailsDTO);
        commitDTO.setHtml_url("https://github.com/octocat/repo/commit/" + sha);

        return commitDTO;
    }
}
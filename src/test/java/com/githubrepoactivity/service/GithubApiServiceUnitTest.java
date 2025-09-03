package com.githubrepoactivity.service;

import com.githubrepoactivity.config.GithubApiConfig;
import com.githubrepoactivity.dto.GitHubAuthorDTO;
import com.githubrepoactivity.dto.GitHubCommitDTO;
import com.githubrepoactivity.dto.GitHubCommitDetailsDTO;
import com.githubrepoactivity.exception.GithubApiException;
import com.githubrepoactivity.model.Commit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.*;
import reactor.core.publisher.Mono;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class GithubApiServiceUnitTest {

    private GithubApiService githubApiService;
    private GithubApiConfig githubApiConfig;
    private WebClient mockWebClient;
    private WebClient.RequestHeadersUriSpec mockUriSpec;
    private WebClient.RequestHeadersSpec mockHeadersSpec;
    private WebClient.ResponseSpec mockResponseSpec;

    @BeforeEach
    void setup() {
        githubApiConfig = new GithubApiConfig();
        githubApiConfig.setApiUrl("https://api.github.com");
        githubApiConfig.setToken("test-token");

        // Mocking WebClient and its chained builders
        mockWebClient = mock(WebClient.class);
        mockUriSpec = mock(WebClient.RequestHeadersUriSpec.class);
        mockHeadersSpec = mock(WebClient.RequestHeadersSpec.class);
        mockResponseSpec = mock(WebClient.ResponseSpec.class);

        // Set up chaining
        when(mockWebClient.get()).thenReturn(mockUriSpec);
        when(mockUriSpec.uri(any(Function.class))).thenReturn(mockHeadersSpec);
        when(mockHeadersSpec.retrieve()).thenReturn(mockResponseSpec);

        // Use mocked WebClient directly
        RateLimitManager rateLimitManager = new RateLimitManager();
        githubApiService = new GithubApiService(mockWebClient, rateLimitManager, githubApiConfig);
    }

    @Test
    void fetchCommitsByAuthorWithPagination_returnsCommits() {
        // Arrange: Prepare mock commit
        GitHubAuthorDTO authorDTO = new GitHubAuthorDTO();
        authorDTO.setLogin("octocat");
        authorDTO.setName("Octo Cat");
        authorDTO.setEmail("octocat@example.com");
        authorDTO.setDate("2024-09-02T10:00:00Z");

        GitHubCommitDetailsDTO detailsDTO = new GitHubCommitDetailsDTO();
        detailsDTO.setMessage("Added README");
        detailsDTO.setAuthor(authorDTO);

        GitHubCommitDTO commitDTO = new GitHubCommitDTO();
        commitDTO.setSha("abc123");
        commitDTO.setCommit(detailsDTO);
        commitDTO.setHtml_url("https://github.com/octocat/repo/commit/abc123");

        GitHubCommitDTO[] commitArr = new GitHubCommitDTO[] { commitDTO };

        // Mock the onStatus calls and toEntity call
        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(eq(GitHubCommitDTO[].class)))
                .thenReturn(Mono.just(org.springframework.http.ResponseEntity.ok(commitArr)));

        // Act
        List<Commit> commits = githubApiService.fetchCommitsByAuthorWithPagination("octocat", "repo", "octocat", 1, 2);

        // Assert
        assertNotNull(commits);
        assertEquals(1, commits.size());
        Commit c = commits.get(0);
        assertEquals("abc123", c.getSha());
        assertEquals("Added README", c.getMessage());
        assertEquals("octocat", c.getAuthor().getLogin());
        assertEquals("Octo Cat", c.getAuthor().getName());
        assertEquals("octocat@example.com", c.getAuthor().getEmail());
        assertEquals("https://github.com/octocat/repo/commit/abc123", c.getHtmlUrl());
        assertNotNull(c.getTimestamp());
    }

    @Test
    void fetchCommitsByAuthorWithPagination_handlesEmpty() {
        // Arrange
        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(eq(GitHubCommitDTO[].class)))
                .thenReturn(Mono.just(org.springframework.http.ResponseEntity.ok(new GitHubCommitDTO[0])));

        // Act
        List<Commit> commits = githubApiService.fetchCommitsByAuthorWithPagination("octocat", "repo", "octocat", 1, 2);

        // Assert
        assertNotNull(commits);
        assertEquals(0, commits.size());
    }

    @Test
    void fetchCommitsByAuthorWithPagination_handles404() {
        // Arrange
        when(mockResponseSpec.onStatus(any(), any())).thenReturn(mockResponseSpec);
        when(mockResponseSpec.toEntity(eq(GitHubCommitDTO[].class)))
                .thenThrow(new WebClientResponseException(
                        404, "Not Found", null, null, null, null));

        // Act & Assert
        GithubApiException e = assertThrows(GithubApiException.class, () ->
            githubApiService.fetchCommitsByAuthorWithPagination("baduser", "badrepo", "user", 1, 2)
        );
        // RetryUtil converts WebClientResponseException to GithubApiException
        assertNotNull(e);
        assertTrue(e.getMessage().contains("Not Found") || e.getMessage().contains("GitHub API error"));
    }

    @Test
    void fetchCommitsByAuthorWithPagination_handles500() {
        // Arrange
        when(mockResponseSpec.toEntity(eq(GitHubCommitDTO[].class)))
                .thenThrow(new RuntimeException("Internal Error"));

        // Act & Assert
        GithubApiException e = assertThrows(GithubApiException.class, () ->
            githubApiService.fetchCommitsByAuthorWithPagination("octocat", "repo", "octocat", 1, 2)
        );
        assertEquals(500, e.getStatus());
    }
}
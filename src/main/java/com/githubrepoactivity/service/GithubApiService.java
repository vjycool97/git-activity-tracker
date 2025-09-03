package com.githubrepoactivity.service;

import com.githubrepoactivity.config.GithubApiConfig;
import com.githubrepoactivity.dto.GitHubCommitDTO;
import com.githubrepoactivity.dto.GitHubRepositoryDTO;
import com.githubrepoactivity.exception.GithubApiException;
import com.githubrepoactivity.exception.UserNotFoundException;
import com.githubrepoactivity.mapper.GitHubDtoToModelMapper;
import com.githubrepoactivity.model.Commit;
import com.githubrepoactivity.model.Repository;
import com.githubrepoactivity.model.RepositoryActivityResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import jakarta.annotation.PreDestroy;
import java.time.LocalDateTime;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.stream.Collectors;

@Service
public class GithubApiService {

    private final WebClient webClient;
    private final RateLimitManager rateLimitManager;
    private final GithubApiConfig config;
    private final ExecutorService executorService;
    private final Semaphore concurrencyLimiter;

    @Autowired
    public GithubApiService(WebClient githubWebClient, RateLimitManager rateLimitManager, GithubApiConfig config) {
        this.webClient = githubWebClient;
        this.rateLimitManager = rateLimitManager;
        this.config = config;
        // Create a fixed thread pool with controlled concurrency to respect rate limits
        this.executorService = Executors.newFixedThreadPool(5);
        // Semaphore to control concurrent API calls and respect rate limits
        this.concurrencyLimiter = new Semaphore(3);
    }

    /**
     * Fetch all public repositories for a user or organization with pagination.
     *
     */
    public List<Repository> fetchUserRepositories(String userOrOrg) {
        List<GitHubRepositoryDTO> allRepositories = new ArrayList<>();
        int page = 1;
        int perPage = 100; // GitHub's maximum per page
        
        try {
            while (true) {
                final int currentPage = page; // Make it effectively final for lambda
                
                // Use retry logic with rate limiting
                GitHubRepositoryDTO[] repositoryDTOs = RetryUtil.executeWithRetry(() -> {
                    ResponseEntity<GitHubRepositoryDTO[]> response = webClient.get()
                            .uri(uriBuilder -> uriBuilder
                                    .path("/users/{userOrOrg}/repos")
                                    .queryParam("type", "public")
                                    .queryParam("page", currentPage)
                                    .queryParam("per_page", perPage)
                                    .queryParam("sort", "updated")
                                    .queryParam("direction", "desc")
                                    .build(userOrOrg))
                            .retrieve()
                            .onStatus(status -> status.value() == 404,
                                    resp -> Mono.error(new UserNotFoundException(userOrOrg)))
                            .onStatus(status -> status.value() == 401,
                                    resp -> Mono.error(new GithubApiException(getAuthenticationErrorMessage(), 401)))
                            .onStatus(status -> status.value() == 403,
                                    resp -> Mono.error(new GithubApiException(getRateLimitErrorMessage(), 403)))
                            .toEntity(GitHubRepositoryDTO[].class)
                            .block();

                    // Update rate limit information from response headers
                    if (response != null && response.getHeaders() != null) {
                        rateLimitManager.updateFromHeaders(response.getHeaders());
                    }

                    return response != null ? response.getBody() : null;
                }, rateLimitManager);

                if (repositoryDTOs == null || repositoryDTOs.length == 0) {
                    break; // No more repositories
                }
                
                allRepositories.addAll(Arrays.asList(repositoryDTOs));
                
                // If we got fewer results than requested, we've reached the end
                if (repositoryDTOs.length < perPage) {
                    break;
                }
                
                page++;
            }
            
            // Convert DTOs to Repository models with empty commit lists for now
            return allRepositories.stream()
                    .map(dto -> GitHubDtoToModelMapper.toRepository(dto, Collections.emptyList()))
                    .collect(Collectors.toList());
                    
        } catch (UserNotFoundException ex) {
            // Re-throw UserNotFoundException as-is
            throw ex;
        } catch (WebClientResponseException ex) {
            if (ex.getRawStatusCode() == 404) {
                throw new UserNotFoundException(userOrOrg);
            }
            throw new GithubApiException(ex.getMessage(), ex.getRawStatusCode());
        } catch (Exception ex) {
            throw new GithubApiException("Unexpected error while fetching repositories for " + userOrOrg + ": " + ex.getMessage(), 500);
        }
    }

    /**
     * Fetch exactly 20 most recent commits for a repository.
     *
     */
    public List<Commit> fetchRepositoryCommits(String owner, String repo) {
        return fetchRepositoryCommits(owner, repo, 20);
    }

    /**
     * Asynchronously fetch the most recent commits for a repository.
     * Uses controlled concurrency to respect rate limits while improving performance.
     *
     */
    public CompletableFuture<List<Commit>> fetchRepositoryCommitsAsync(String owner, String repo) {
        return fetchRepositoryCommitsAsync(owner, repo, 20);
    }

    /**
     * Asynchronously fetch the most recent commits for a repository with a specified limit.
     * Uses controlled concurrency to respect rate limits while improving performance.
     *
     */
    public CompletableFuture<List<Commit>> fetchRepositoryCommitsAsync(String owner, String repo, int limit) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                // Acquire semaphore to control concurrency
                concurrencyLimiter.acquire();
                try {
                    return fetchRepositoryCommits(owner, repo, limit);
                } finally {
                    // Always release the semaphore
                    concurrencyLimiter.release();
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new GithubApiException("Thread interrupted while waiting for rate limit: " + ex.getMessage(), 500);
            } catch (Exception ex) {
                // Handle any other exceptions and wrap them appropriately
                if (ex instanceof GithubApiException) {
                    throw ex;
                }
                throw new GithubApiException("Unexpected error while fetching commits for " + owner + "/" + repo + ": " + ex.getMessage(), 500);
            }
        }, executorService);
    }

    /**
     * Fetch the most recent commits for a repository with a specified limit.
     *
     */
    public List<Commit> fetchRepositoryCommits(String owner, String repo, int limit) {
        List<GitHubCommitDTO> allCommits = new ArrayList<>();
        int page = 1;
        int perPage = Math.min(limit, 100); // GitHub's maximum per page is 100
        int remainingCommits = limit;
        
        try {
            while (remainingCommits > 0) {
                final int currentPage = page;
                final int currentPerPage = Math.min(remainingCommits, perPage);
                
                // Use retry logic with rate limiting
                GitHubCommitDTO[] commitDTOs = RetryUtil.executeWithRetry(() -> {
                    ResponseEntity<GitHubCommitDTO[]> response = webClient.get()
                            .uri(uriBuilder -> uriBuilder
                                    .path("/repos/{owner}/{repo}/commits")
                                    .queryParam("page", currentPage)
                                    .queryParam("per_page", currentPerPage)
                                    .build(owner, repo))
                            .retrieve()
                            .onStatus(status -> status.value() == 404,
                                    resp -> Mono.error(new GithubApiException("Repository not found: " + owner + "/" + repo, 404)))
                            .onStatus(status -> status.value() == 403,
                                    resp -> Mono.error(new GithubApiException(getRateLimitErrorMessage(), 403)))
                            .toEntity(GitHubCommitDTO[].class)
                            .block();

                    // Update rate limit information from response headers
                    if (response != null && response.getHeaders() != null) {
                        rateLimitManager.updateFromHeaders(response.getHeaders());
                    }

                    return response != null ? response.getBody() : null;
                }, rateLimitManager);

                // Handle case where repository has no commits (Requirement 2.4)
                if (commitDTOs == null || commitDTOs.length == 0) {
                    break; // No more commits available
                }
                
                allCommits.addAll(Arrays.asList(commitDTOs));
                remainingCommits -= commitDTOs.length;
                
                // If we got fewer results than requested, we've reached the end of commits
                if (commitDTOs.length < currentPerPage) {
                    break;
                }
                
                page++;
            }
            
            // Convert DTOs to Commit models and limit to exactly the requested number
            return allCommits.stream()
                    .limit(limit)
                    .map(GitHubDtoToModelMapper::toCommit)
                    .collect(Collectors.toList());
                    
        } catch (GithubApiException ex) {
            // Re-throw GithubApiException as-is (from onStatus handlers)
            throw ex;
        } catch (WebClientResponseException ex) {
            if (ex.getRawStatusCode() == 404) {
                throw new GithubApiException("Repository not found: " + owner + "/" + repo, 404);
            }
            throw new GithubApiException("Error fetching commits for " + owner + "/" + repo + ": " + ex.getMessage(), ex.getRawStatusCode());
        } catch (Exception ex) {
            throw new GithubApiException("Unexpected error while fetching commits for " + owner + "/" + repo + ": " + ex.getMessage(), 500);
        }
    }

    /**
     * Main orchestration method that combines repository and commit fetching for complete user repository activity.
     * Uses concurrent processing to improve performance while respecting rate limits.
     *
     */
    public RepositoryActivityResponse fetchUserRepositoryActivity(String userOrOrg) {
        try {
            // Step 1: Fetch all user repositories
            List<Repository> repositories = fetchUserRepositories(userOrOrg);
            
            // Step 2: Create async tasks for fetching commits for each repository
            List<CompletableFuture<Repository>> repositoryFutures = repositories.stream()
                    .map(repository -> {
                        // Create async task for each repository
                        return fetchRepositoryCommitsAsync(userOrOrg, repository.getName())
                                .handle((commits, throwable) -> {
                                    // Handle both success and failure cases
                                    if (throwable != null) {
                                        // If fetching commits fails for a repository, log the error and return repository with empty commits
                                        // This implements partial failure handling as per requirement 5.5
                                        System.err.println("Failed to fetch commits for repository " + repository.getName() + ": " + throwable.getMessage());
                                        commits = Collections.emptyList();
                                    }
                                    
                                    // Create a new Repository instance with the fetched commits (or empty list on failure)
                                    return Repository.builder()
                                            .name(repository.getName())
                                            .description(repository.getDescription())
                                            .url(repository.getUrl())
                                            .defaultBranch(repository.getDefaultBranch())
                                            .createdAt(repository.getCreatedAt())
                                            .updatedAt(repository.getUpdatedAt())
                                            .recentCommits(commits)
                                            .build();
                                });
                    })
                    .collect(Collectors.toList());
            
            // Step 3: Wait for all async operations to complete and collect results
            List<Repository> repositoriesWithCommits = repositoryFutures.stream()
                    .map(CompletableFuture::join)
                    .collect(Collectors.toList());
            
            // Step 4: Build and return the complete RepositoryActivityResponse
            return RepositoryActivityResponse.builder()
                    .userOrOrg(userOrOrg)
                    .repositories(repositoriesWithCommits)
                    .totalRepositories(repositoriesWithCommits.size())
                    .fetchedAt(LocalDateTime.now())
                    .build();
                    
        } catch (UserNotFoundException ex) {
            // Re-throw UserNotFoundException as-is
            throw ex;
        } catch (GithubApiException ex) {
            // If it's already a GithubApiException, check if it's a user not found case
            if (ex.getMessage().contains("404") || ex.getMessage().contains("not found")) {
                throw new UserNotFoundException(userOrOrg);
            }
            // Re-throw other GithubApiExceptions as-is
            throw ex;
        } catch (Exception ex) {
            throw new GithubApiException("Failed to fetch complete repository activity for " + userOrOrg + ": " + ex.getMessage(), 500);
        }
    }

    /**
     * Fetch commits for a specific user (author) in a repository, with pagination.
     * Enhanced with rate limiting and retry logic.
     *
     */
    public List<Commit> fetchCommitsByAuthorWithPagination(String owner, String repo, String author, int page, int perPage) {
        try {
            // Use retry logic with rate limiting
            GitHubCommitDTO[] commitDTOs = RetryUtil.executeWithRetry(() -> {
                ResponseEntity<GitHubCommitDTO[]> response = webClient.get()
                        .uri(uriBuilder -> uriBuilder
                                .path("/repos/{owner}/{repo}/commits")
                                .queryParam("author", author)
                                .queryParam("page", page)
                                .queryParam("per_page", perPage)
                                .build(owner, repo))
                        .retrieve()
                        .onStatus(status -> status.value() == 404,
                                resp -> Mono.error(new GithubApiException("Repository not found: " + owner + "/" + repo, 404)))
                        .onStatus(status -> status.value() == 403,
                                resp -> Mono.error(new GithubApiException(getRateLimitErrorMessage(), 403)))
                        .toEntity(GitHubCommitDTO[].class)
                        .block();

                // Update rate limit information from response headers
                if (response != null && response.getHeaders() != null) {
                    rateLimitManager.updateFromHeaders(response.getHeaders());
                }

                return response != null ? response.getBody() : null;
            }, rateLimitManager);

            if (commitDTOs == null) return Collections.emptyList();
            return Arrays.stream(commitDTOs)
                    .map(GitHubDtoToModelMapper::toCommit)
                    .collect(Collectors.toList());
        } catch (GithubApiException ex) {
            // Re-throw GithubApiException as-is (from onStatus handlers)
            throw ex;
        } catch (WebClientResponseException ex) {
            throw new GithubApiException(ex.getMessage(), ex.getRawStatusCode());
        } catch (Exception ex) {
            throw new GithubApiException("Unexpected error: " + ex.getMessage(), 500);
        }
    }
    
    /**
     * Provides authentication-aware error messages for 401 errors.
     *
     */
    private String getAuthenticationErrorMessage() {
        if (!config.isTokenConfigured()) {
            return "GitHub API authentication required. Please configure GITHUB_TOKEN environment variable with a valid personal access token.";
        } else if (!config.isTokenValid()) {
            return "Invalid GitHub token format. Token should start with 'ghp_', 'gho_', 'ghu_', or 'ghs_'. Please check your GITHUB_TOKEN environment variable.";
        } else {
            return "GitHub API authentication failed. Please verify your token is valid and has not expired.";
        }
    }
    
    /**
     * Provides authentication-aware error messages for 403 errors (rate limiting).
     *
     */
    private String getRateLimitErrorMessage() {
        if (!config.isAuthenticated()) {
            return String.format("GitHub API rate limit reached. Unauthenticated requests are limited to %d requests per hour. " +
                    "Configure GITHUB_TOKEN environment variable to increase rate limit to %d requests per hour.",
                    config.getExpectedRateLimit(), 5000);
        } else {
            return "GitHub API rate limit reached for authenticated requests (5000 requests per hour). Please wait for rate limit reset.";
        }
    }

    /**
     * Cleanup method to properly shutdown the executor service.
     * Ensures graceful shutdown of concurrent operations.
     */
    @PreDestroy
    public void cleanup() {
        if (executorService != null && !executorService.isShutdown()) {
            executorService.shutdown();
            try {
                // Wait for existing tasks to complete
                if (!executorService.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS)) {
                    // Force shutdown if tasks don't complete within timeout
                    executorService.shutdownNow();
                }
            } catch (InterruptedException ex) {
                // Force shutdown if interrupted
                executorService.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
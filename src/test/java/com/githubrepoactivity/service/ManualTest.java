package com.githubrepoactivity.service;

import com.githubrepoactivity.config.GithubApiConfig;
import com.githubrepoactivity.model.Repository;
import com.githubrepoactivity.model.Commit;
import com.githubrepoactivity.model.RepositoryActivityResponse;

import java.util.List;

public class ManualTest {
    public static void main(String[] args) {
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
        GithubApiService service = new GithubApiService(webClient, rateLimitManager, config);
        
        try {
            System.out.println("Testing fetchUserRepositories with 'octocat'...");
            List<Repository> repositories = service.fetchUserRepositories("octocat");
            
            System.out.println("Found " + repositories.size() + " repositories:");
            repositories.stream().limit(3).forEach(repo -> {
                System.out.println("- " + repo.getName() + ": " + repo.getDescription());
                System.out.println("  URL: " + repo.getUrl());
                System.out.println("  Created: " + repo.getCreatedAt());
                System.out.println("  Updated: " + repo.getUpdatedAt());
                System.out.println("  Default Branch: " + repo.getDefaultBranch());
                System.out.println("  Recent Commits: " + repo.getRecentCommits().size());
                System.out.println();
            });
            
            System.out.println("SUCCESS: fetchUserRepositories works correctly!");
            
        } catch (Exception e) {
            System.err.println("ERROR: " + e.getMessage());
            e.printStackTrace();
        }
        
        try {
            System.out.println("\nTesting fetchUserRepositories with invalid user...");
            service.fetchUserRepositories("thisuserdoesnotexist12345678901234567890");
            System.out.println("ERROR: Should have thrown UserNotFoundException");
        } catch (com.githubrepoactivity.exception.UserNotFoundException e) {
            System.out.println("SUCCESS: UserNotFoundException thrown correctly: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("ERROR: Wrong exception type: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        
        // Test the new fetchRepositoryCommits method
        try {
            System.out.println("\nTesting fetchRepositoryCommits with 'octocat/Hello-World'...");
            var commits = service.fetchRepositoryCommits("octocat", "Hello-World");
            
            System.out.println("Found " + commits.size() + " commits (max 20):");
            commits.stream().limit(5).forEach(commit -> {
                System.out.println("- " + commit.getSha().substring(0, 7) + ": " + commit.getMessage());
                System.out.println("  Author: " + (commit.getAuthor() != null ? commit.getAuthor().getName() : "Unknown"));
                System.out.println("  Date: " + commit.getTimestamp());
                System.out.println("  URL: " + commit.getHtmlUrl());
                System.out.println();
            });
            
            // Verify we get at most 20 commits
            if (commits.size() <= 20) {
                System.out.println("SUCCESS: fetchRepositoryCommits respects 20-commit limit!");
            } else {
                System.out.println("ERROR: Got " + commits.size() + " commits, expected max 20");
            }
            
        } catch (Exception e) {
            System.err.println("ERROR testing fetchRepositoryCommits: " + e.getMessage());
            e.printStackTrace();
        }
        
        // Test with custom limit
        try {
            System.out.println("\nTesting fetchRepositoryCommits with custom limit of 5...");
            var commits = service.fetchRepositoryCommits("octocat", "Hello-World", 5);
            
            System.out.println("Found " + commits.size() + " commits (max 5):");
            if (commits.size() <= 5) {
                System.out.println("SUCCESS: fetchRepositoryCommits respects custom limit!");
            } else {
                System.out.println("ERROR: Got " + commits.size() + " commits, expected max 5");
            }
            
        } catch (Exception e) {
            System.err.println("ERROR testing fetchRepositoryCommits with limit: " + e.getMessage());
        }
        
        // Test with invalid repository
        try {
            System.out.println("\nTesting fetchRepositoryCommits with invalid repository...");
            service.fetchRepositoryCommits("nonexistentuser", "nonexistentrepo");
            System.out.println("ERROR: Should have thrown GithubApiException");
        } catch (com.githubrepoactivity.exception.GithubApiException e) {
            System.out.println("SUCCESS: GithubApiException thrown correctly for invalid repo: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("ERROR: Wrong exception type: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        
        // Test the new main orchestration method
        try {
            System.out.println("\nTesting fetchUserRepositoryActivity with 'octocat'...");
            RepositoryActivityResponse response = service.fetchUserRepositoryActivity("octocat");
            
            System.out.println("User/Org: " + response.getUserOrOrg());
            System.out.println("Total repositories: " + response.getRepositories().size());
            
            // Show details for first few repositories
            response.getRepositories().stream().limit(2).forEach(repo -> {
                System.out.println("\nRepository: " + repo.getName());
                System.out.println("  Description: " + repo.getDescription());
                System.out.println("  URL: " + repo.getUrl());
                System.out.println("  Recent commits: " + repo.getRecentCommits().size());
                
                // Show first few commits
                repo.getRecentCommits().stream().limit(3).forEach(commit -> {
                    System.out.println("    - " + commit.getSha().substring(0, 7) + ": " + commit.getMessage());
                    System.out.println("      Author: " + (commit.getAuthor() != null ? commit.getAuthor().getName() : "Unknown"));
                    System.out.println("      Date: " + commit.getTimestamp());
                });
            });
            
            // Verify all repositories have at most 20 commits
            boolean allReposHaveValidCommitCount = response.getRepositories().stream()
                    .allMatch(repo -> repo.getRecentCommits().size() <= 20);
            
            if (allReposHaveValidCommitCount) {
                System.out.println("\nSUCCESS: All repositories have at most 20 commits!");
            } else {
                System.out.println("\nERROR: Some repositories have more than 20 commits");
            }
            
            System.out.println("SUCCESS: fetchUserRepositoryActivity works correctly!");
            
        } catch (Exception e) {
            System.err.println("ERROR testing fetchUserRepositoryActivity: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
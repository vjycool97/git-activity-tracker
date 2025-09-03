package com.githubrepoactivity.cli;

import com.githubrepoactivity.exception.GithubApiException;
import com.githubrepoactivity.exception.RateLimitExceededException;
import com.githubrepoactivity.exception.UserNotFoundException;
import com.githubrepoactivity.model.Commit;
import com.githubrepoactivity.model.Repository;
import com.githubrepoactivity.model.RepositoryActivityResponse;
import com.githubrepoactivity.service.GithubApiService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;

@Component
@RequiredArgsConstructor
public class RepoActivityCliRunner implements CommandLineRunner {
    private final GithubApiService githubApiService;
    
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String SEPARATOR = "=" .repeat(80);
    private static final String SUB_SEPARATOR = "-".repeat(60);

    @Override
    public void run(String... args) {
        if (args.length == 0) {
            printUsage();
            return;
        }
        
        String userOrOrg = args[0];
        
        // Validate input
        if (userOrOrg.trim().isEmpty()) {
            System.err.println("❌ Error: Username or organization name cannot be empty");
            printUsage();
            return;
        }
        
        System.out.println(SEPARATOR);
        System.out.println("🔍 Fetching GitHub repository activity for: " + userOrOrg);
        System.out.println(SEPARATOR);
        
        try {
            RepositoryActivityResponse response = githubApiService.fetchUserRepositoryActivity(userOrOrg);
            
            if (response == null || response.getRepositories() == null || response.getRepositories().isEmpty()) {
                System.out.println("📭 No repositories found for user/organization: " + userOrOrg);
                return;
            }
            
            printRepositoryActivity(response);
            
        } catch (UserNotFoundException ex) {
            System.err.println("❌ User or organization not found: " + userOrOrg);
            System.err.println("💡 Please check the username/organization name and try again.");
        } catch (RateLimitExceededException ex) {
            System.err.println("⏰ GitHub API rate limit exceeded");
            System.err.println("💡 Please wait until " + ex.getResetTime().format(DATE_FORMATTER) + " before trying again.");
            System.err.println("💡 Consider using a GitHub personal access token for higher rate limits.");
        } catch (GithubApiException ex) {
            System.err.println("❌ GitHub API error: " + ex.getMessage());
            System.err.println("💡 Please check your network connection and try again.");
        } catch (Exception ex) {
            System.err.println("❌ Unexpected error occurred: " + ex.getMessage());
            System.err.println("💡 Please try again or contact support if the problem persists.");
        }
    }
    
    private void printUsage() {
        System.out.println("Usage: java -jar github-repo-activity-connector.jar <user-or-org>");
        System.out.println("Example: java -jar github-repo-activity-connector.jar octocat");
    }
    
    private void printRepositoryActivity(RepositoryActivityResponse response) {
        System.out.println("📊 Repository Activity Summary");
        System.out.println("User/Organization: " + response.getUserOrOrg());
        System.out.println("Total Repositories: " + response.getRepositories().size());
        System.out.println();
        
        int repoCount = 0;
        for (Repository repo : response.getRepositories()) {
            repoCount++;
            printRepository(repo, repoCount);
        }
        
        System.out.println(SEPARATOR);
        System.out.println("✅ Successfully fetched activity for " + response.getRepositories().size() + " repositories");
        System.out.println(SEPARATOR);
    }
    
    private void printRepository(Repository repo, int repoNumber) {
        System.out.println(SUB_SEPARATOR);
        System.out.println(String.format("📁 Repository %d: %s", repoNumber, repo.getName()));
        System.out.println(SUB_SEPARATOR);
        
        if (repo.getDescription() != null && !repo.getDescription().trim().isEmpty()) {
            System.out.println("📝 Description: " + repo.getDescription());
        } else {
            System.out.println("📝 Description: No description available");
        }
        
        System.out.println("🌐 URL: " + repo.getUrl());
        System.out.println("🌿 Default Branch: " + (repo.getDefaultBranch() != null ? repo.getDefaultBranch() : "main"));
        
        if (repo.getCreatedAt() != null) {
            System.out.println("📅 Created: " + repo.getCreatedAt().format(DATE_FORMATTER));
        }
        
        if (repo.getUpdatedAt() != null) {
            System.out.println("🔄 Last Updated: " + repo.getUpdatedAt().format(DATE_FORMATTER));
        }
        
        System.out.println();
        printRecentCommits(repo);
        System.out.println();
    }
    
    private void printRecentCommits(Repository repo) {
        if (repo.getRecentCommits() == null || repo.getRecentCommits().isEmpty()) {
            System.out.println("📝 Recent Commits: No commits found");
            return;
        }
        
        System.out.println("📝 Recent Commits (up to 20 most recent):");
        System.out.println();
        
        int commitCount = 0;
        for (Commit commit : repo.getRecentCommits()) {
            commitCount++;
            printCommit(commit, commitCount);
        }
        
        System.out.println(String.format("   Total commits shown: %d", commitCount));
    }
    
    private void printCommit(Commit commit, int commitNumber) {
        String shortSha = commit.getSha() != null && commit.getSha().length() >= 7 
            ? commit.getSha().substring(0, 7) 
            : commit.getSha();
            
        System.out.println(String.format("   %2d. [%s] %s", commitNumber, shortSha, 
            truncateMessage(commit.getMessage())));
        
        if (commit.getAuthor() != null) {
            String authorInfo = commit.getAuthor().getName();
            if (commit.getAuthor().getEmail() != null && !commit.getAuthor().getEmail().trim().isEmpty()) {
                authorInfo += " <" + commit.getAuthor().getEmail() + ">";
            }
            System.out.println("       👤 Author: " + authorInfo);
        }
        
        if (commit.getTimestamp() != null) {
            System.out.println("       ⏰ Time: " + commit.getTimestamp().format(DATE_FORMATTER));
        }
        
        if (commit.getHtmlUrl() != null && !commit.getHtmlUrl().trim().isEmpty()) {
            System.out.println("       🔗 URL: " + commit.getHtmlUrl());
        }
        
        System.out.println();
    }
    
    private String truncateMessage(String message) {
        if (message == null) {
            return "No commit message";
        }
        
        // Remove newlines and extra whitespace
        String cleanMessage = message.replaceAll("\\s+", " ").trim();
        
        // Truncate if too long
        if (cleanMessage.length() > 80) {
            return cleanMessage.substring(0, 77) + "...";
        }
        
        return cleanMessage;
    }
}
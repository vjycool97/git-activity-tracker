package com.githubrepoactivity.cli;

import com.githubrepoactivity.exception.UserNotFoundException;
import com.githubrepoactivity.exception.RateLimitExceededException;
import com.githubrepoactivity.model.Author;
import com.githubrepoactivity.model.Commit;
import com.githubrepoactivity.model.Repository;
import com.githubrepoactivity.model.RepositoryActivityResponse;
import com.githubrepoactivity.service.GithubApiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RepoActivityCliRunnerTest {

    @Mock
    private GithubApiService githubApiService;

    private RepoActivityCliRunner cliRunner;
    private ByteArrayOutputStream outputStream;
    private ByteArrayOutputStream errorStream;
    private PrintStream originalOut;
    private PrintStream originalErr;

    @BeforeEach
    void setUp() {
        cliRunner = new RepoActivityCliRunner(githubApiService);
        
        // Capture console output
        outputStream = new ByteArrayOutputStream();
        errorStream = new ByteArrayOutputStream();
        originalOut = System.out;
        originalErr = System.err;
        System.setOut(new PrintStream(outputStream));
        System.setErr(new PrintStream(errorStream));
    }

    @Test
    void testRunWithNoArguments() {
        cliRunner.run();
        
        String output = outputStream.toString();
        assertTrue(output.contains("Usage: java -jar github-repo-activity-connector.jar <user-or-org>"));
        assertTrue(output.contains("Example: java -jar github-repo-activity-connector.jar octocat"));
    }

    @Test
    void testRunWithEmptyArgument() {
        cliRunner.run("");
        
        String errorOutput = errorStream.toString();
        assertTrue(errorOutput.contains("Username or organization name cannot be empty"));
    }

    @Test
    void testRunWithValidUser() {
        // Arrange
        String username = "testuser";
        Repository repo = Repository.builder()
                .name("test-repo")
                .description("Test repository")
                .url("https://github.com/testuser/test-repo")
                .defaultBranch("main")
                .createdAt(LocalDateTime.now().minusDays(30))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .recentCommits(Arrays.asList(
                        Commit.builder()
                                .sha("abc123def456")
                                .message("Initial commit")
                                .author(Author.builder()
                                        .name("Test User")
                                        .email("test@example.com")
                                        .build())
                                .timestamp(LocalDateTime.now().minusDays(1))
                                .htmlUrl("https://github.com/testuser/test-repo/commit/abc123def456")
                                .build()
                ))
                .build();

        RepositoryActivityResponse response = RepositoryActivityResponse.builder()
                .userOrOrg(username)
                .repositories(Arrays.asList(repo))
                .build();

        when(githubApiService.fetchUserRepositoryActivity(username)).thenReturn(response);

        // Act
        cliRunner.run(username);

        // Assert
        String output = outputStream.toString();
        assertTrue(output.contains("Fetching GitHub repository activity for: " + username));
        assertTrue(output.contains("Repository Activity Summary"));
        assertTrue(output.contains("test-repo"));
        assertTrue(output.contains("Test repository"));
        assertTrue(output.contains("Initial commit"));
        assertTrue(output.contains("Test User"));
        assertTrue(output.contains("Successfully fetched activity for 1 repositories"));
        
        verify(githubApiService).fetchUserRepositoryActivity(username);
    }

    @Test
    void testRunWithUserNotFound() {
        // Arrange
        String username = "nonexistentuser";
        when(githubApiService.fetchUserRepositoryActivity(username))
                .thenThrow(new UserNotFoundException(username));

        // Act
        cliRunner.run(username);

        // Assert
        String errorOutput = errorStream.toString();
        assertTrue(errorOutput.contains("User or organization not found: " + username));
        assertTrue(errorOutput.contains("Please check the username/organization name and try again"));
        
        verify(githubApiService).fetchUserRepositoryActivity(username);
    }

    @Test
    void testRunWithRateLimitExceeded() {
        // Arrange
        String username = "testuser";
        LocalDateTime resetTime = LocalDateTime.now().plusHours(1);
        when(githubApiService.fetchUserRepositoryActivity(username))
                .thenThrow(new RateLimitExceededException(resetTime, 0));

        // Act
        cliRunner.run(username);

        // Assert
        String errorOutput = errorStream.toString();
        assertTrue(errorOutput.contains("GitHub API rate limit exceeded"));
        assertTrue(errorOutput.contains("Please wait until"));
        assertTrue(errorOutput.contains("Consider using a GitHub personal access token"));
        
        verify(githubApiService).fetchUserRepositoryActivity(username);
    }

    @Test
    void testRunWithNoRepositories() {
        // Arrange
        String username = "emptyuser";
        RepositoryActivityResponse response = RepositoryActivityResponse.builder()
                .userOrOrg(username)
                .repositories(Collections.emptyList())
                .build();

        when(githubApiService.fetchUserRepositoryActivity(username)).thenReturn(response);

        // Act
        cliRunner.run(username);

        // Assert
        String output = outputStream.toString();
        assertTrue(output.contains("No repositories found for user/organization: " + username));
        
        verify(githubApiService).fetchUserRepositoryActivity(username);
    }

    @Test
    void testRunWithRepositoryWithoutCommits() {
        // Arrange
        String username = "testuser";
        Repository repo = Repository.builder()
                .name("empty-repo")
                .description("Empty repository")
                .url("https://github.com/testuser/empty-repo")
                .defaultBranch("main")
                .recentCommits(Collections.emptyList())
                .build();

        RepositoryActivityResponse response = RepositoryActivityResponse.builder()
                .userOrOrg(username)
                .repositories(Arrays.asList(repo))
                .build();

        when(githubApiService.fetchUserRepositoryActivity(username)).thenReturn(response);

        // Act
        cliRunner.run(username);

        // Assert
        String output = outputStream.toString();
        assertTrue(output.contains("empty-repo"));
        assertTrue(output.contains("No commits found"));
        
        verify(githubApiService).fetchUserRepositoryActivity(username);
    }

    @Test
    void testRunWithLongCommitMessage() {
        // Arrange
        String username = "testuser";
        String longMessage = "This is a very long commit message that should be truncated because it exceeds the maximum length limit for display purposes in the CLI output";
        
        Repository repo = Repository.builder()
                .name("test-repo")
                .description("Test repository")
                .url("https://github.com/testuser/test-repo")
                .recentCommits(Arrays.asList(
                        Commit.builder()
                                .sha("abc123def456")
                                .message(longMessage)
                                .author(Author.builder()
                                        .name("Test User")
                                        .build())
                                .timestamp(LocalDateTime.now())
                                .build()
                ))
                .build();

        RepositoryActivityResponse response = RepositoryActivityResponse.builder()
                .userOrOrg(username)
                .repositories(Arrays.asList(repo))
                .build();

        when(githubApiService.fetchUserRepositoryActivity(username)).thenReturn(response);

        // Act
        cliRunner.run(username);

        // Assert
        String output = outputStream.toString();
        assertTrue(output.contains("..."), "Long commit message should be truncated");
        
        verify(githubApiService).fetchUserRepositoryActivity(username);
    }

    void tearDown() {
        System.setOut(originalOut);
        System.setErr(originalErr);
    }
}
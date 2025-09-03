package com.githubrepoactivity.integration;

import com.githubrepoactivity.cli.RepoActivityCliRunner;
import com.githubrepoactivity.service.GithubApiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for CLI interface with real GitHub API calls.
 * These tests verify the CLI functionality works end-to-end with real API responses.
 *
 */
@SpringBootTest
@ActiveProfiles("test")
class CliIntegrationTest {

    @Autowired
    private GithubApiService githubApiService;

    private RepoActivityCliRunner cliRunner;
    private ByteArrayOutputStream outputStream;
    private ByteArrayOutputStream errorStream;
    private PrintStream originalOut;
    private PrintStream originalErr;

    private static final String TEST_USER = "octocat";
    private static final String INVALID_USER = "thisuserdoesnotexist12345678901234567890";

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

    void tearDown() {
        // Restore original streams
        System.setOut(originalOut);
        System.setErr(originalErr);
    }

    /**
     * Test CLI with valid user and GitHub token
     *
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "GITHUB_TOKEN", matches = ".*")
    void testCliWithValidUser_withToken() {
        try {
            // Run CLI with test user
            cliRunner.run(TEST_USER);
            
            String output = outputStream.toString();
            String errorOutput = errorStream.toString();
            
            // Verify successful output
            assertTrue(output.contains("Fetching GitHub repository activity for: " + TEST_USER), 
                "Should show fetching message");
            assertTrue(output.contains("Repository Activity Summary"), 
                "Should show activity summary");
            assertTrue(output.contains("Total Repositories:"), 
                "Should show repository count");
            assertTrue(output.contains("Successfully fetched activity"), 
                "Should show success message");
            
            // Should not have errors
            assertTrue(errorOutput.isEmpty() || !errorOutput.contains("❌"), 
                "Should not have error messages");
            
        } finally {
            tearDown();
        }
    }

    /**
     * Test CLI with valid user but no token (limited rate)
     *
     */
    @Test
    void testCliWithValidUser_withoutToken() {
        try {
            // Run CLI with test user
            cliRunner.run(TEST_USER);
            
            String output = outputStream.toString();
            String errorOutput = errorStream.toString();
            
            // Verify it attempts to fetch (may succeed or hit rate limits)
            assertTrue(output.contains("Fetching GitHub repository activity for: " + TEST_USER), 
                "Should show fetching message");
            
            // Check if it succeeded or hit rate limits
            if (output.contains("Successfully fetched activity")) {
                assertTrue(output.contains("Repository Activity Summary"), 
                    "Should show activity summary on success");
            } else if (errorOutput.contains("rate limit")) {
                assertTrue(errorOutput.contains("⏰"), 
                    "Should show rate limit message");
            }
            
        } finally {
            tearDown();
        }
    }

    /**
     * Test CLI with invalid user
     *
     */
    @Test
    void testCliWithInvalidUser() {
        try {
            // Run CLI with invalid user
            cliRunner.run(INVALID_USER);
            
            String output = outputStream.toString();
            String errorOutput = errorStream.toString();
            
            // Verify error handling
            assertTrue(output.contains("Fetching GitHub repository activity for: " + INVALID_USER), 
                "Should show fetching message");
            assertTrue(errorOutput.contains("❌") && errorOutput.contains("not found"), 
                "Should show user not found error");
            assertTrue(errorOutput.contains("💡"), 
                "Should show helpful suggestion");
            
        } finally {
            tearDown();
        }
    }

    /**
     * Test CLI with no arguments
     *
     */
    @Test
    void testCliWithNoArguments() {
        try {
            // Run CLI with no arguments
            cliRunner.run();
            
            String output = outputStream.toString();
            
            // Verify usage message
            assertTrue(output.contains("Usage:"), 
                "Should show usage message");
            assertTrue(output.contains("java -jar"), 
                "Should show example command");
            
        } finally {
            tearDown();
        }
    }

    /**
     * Test CLI with empty argument
     *
     */
    @Test
    void testCliWithEmptyArgument() {
        try {
            // Run CLI with empty argument
            cliRunner.run("");
            
            String output = outputStream.toString();
            String errorOutput = errorStream.toString();
            
            // Verify error handling
            assertTrue(errorOutput.contains("❌") && errorOutput.contains("cannot be empty"), 
                "Should show empty username error");
            assertTrue(output.contains("Usage:"), 
                "Should show usage message");
            
        } finally {
            tearDown();
        }
    }

    /**
     * Test CLI output formatting for repositories with commits
     *
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "GITHUB_TOKEN", matches = ".*")
    void testCliOutputFormatting() {
        try {
            // Run CLI with test user
            cliRunner.run(TEST_USER);
            
            String output = outputStream.toString();
            
            if (output.contains("Successfully fetched activity")) {
                // Verify repository formatting
                assertTrue(output.contains("📁 Repository"), 
                    "Should show repository icon and label");
                assertTrue(output.contains("📝 Description:"), 
                    "Should show description label");
                assertTrue(output.contains("🌐 URL:"), 
                    "Should show URL label");
                assertTrue(output.contains("🌿 Default Branch:"), 
                    "Should show branch label");
                
                // Verify commit formatting if commits exist
                if (output.contains("Recent Commits")) {
                    assertTrue(output.contains("👤 Author:"), 
                        "Should show author label");
                    assertTrue(output.contains("⏰ Time:"), 
                        "Should show timestamp label");
                }
            }
            
        } finally {
            tearDown();
        }
    }

    /**
     * Test CLI handles repositories with no commits
     *
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "GITHUB_TOKEN", matches = ".*")
    void testCliWithRepositoriesWithoutCommits() {
        try {
            // Run CLI with test user
            cliRunner.run(TEST_USER);
            
            String output = outputStream.toString();
            
            // Should handle empty repositories gracefully
            if (output.contains("No commits found")) {
                assertTrue(output.contains("📝 Recent Commits: No commits found"), 
                    "Should show no commits message");
            }
            
        } finally {
            tearDown();
        }
    }
}
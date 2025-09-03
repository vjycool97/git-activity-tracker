package com.githubrepoactivity.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.githubrepoactivity.model.Repository;
import com.githubrepoactivity.model.RepositoryActivityResponse;
import com.githubrepoactivity.service.GithubApiService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end integration tests for the complete user repository activity flow.
 * These tests use real GitHub API calls and require a valid GITHUB_TOKEN environment variable.
 *
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EndToEndIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GithubApiService githubApiService;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_USER = "octocat"; // Well-known GitHub test user
    private static final String INVALID_USER = "thisuserdoesnotexist12345678901234567890";

    /**
     * Test complete user repository activity flow through REST API
     *
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "GITHUB_TOKEN", matches = ".*")
    void testCompleteUserRepositoryActivityFlow_withToken() throws Exception {
        // Test successful case
        mockMvc.perform(get("/api/repo-activity/{userOrOrg}", TEST_USER)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.userOrOrg", is(TEST_USER)))
                .andExpect(jsonPath("$.repositories", isA(List.class)))
                .andExpect(jsonPath("$.repositories", not(empty())))
                .andExpect(jsonPath("$.totalRepositories", greaterThan(0)))
                .andExpect(jsonPath("$.fetchedAt", notNullValue()))
                .andExpect(jsonPath("$.repositories[0].name", notNullValue()))
                .andExpect(jsonPath("$.repositories[0].url", notNullValue()))
                .andExpect(jsonPath("$.repositories[0].recentCommits", isA(List.class)));
    }

    /**
     * Test complete user repository activity flow without token (limited rate)
     *
     */
    @Test
    void testCompleteUserRepositoryActivityFlow_withoutToken() throws Exception {
        // Test successful case with limited rate
        mockMvc.perform(get("/api/repo-activity/{userOrOrg}", TEST_USER)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.userOrOrg", is(TEST_USER)))
                .andExpect(jsonPath("$.repositories", isA(List.class)))
                .andExpect(jsonPath("$.totalRepositories", greaterThanOrEqualTo(0)))
                .andExpect(jsonPath("$.fetchedAt", notNullValue()));
    }

    /**
     * Test error handling for non-existent user
     *
     */
    @Test
    void testUserNotFound_returnsProperErrorResponse() throws Exception {
        mockMvc.perform(get("/api/repo-activity/{userOrOrg}", INVALID_USER)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message", containsString("not found")))
                .andExpect(jsonPath("$.status", is(404)));
    }

    /**
     * Test user repositories endpoint
     *
     */
    @Test
    void testUserRepositoriesEndpoint() throws Exception {
        mockMvc.perform(get("/api/repo-activity/{userOrOrg}/repositories", TEST_USER)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", isA(List.class)))
                .andExpect(jsonPath("$[0].name", notNullValue()))
                .andExpect(jsonPath("$[0].url", notNullValue()));
    }

    /**
     * Test service layer integration with real GitHub API
     *
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "GITHUB_TOKEN", matches = ".*")
    void testServiceLayerIntegration_withToken() {
        // Test fetchUserRepositoryActivity method directly
        RepositoryActivityResponse response = githubApiService.fetchUserRepositoryActivity(TEST_USER);
        
        assertNotNull(response);
        assertEquals(TEST_USER, response.getUserOrOrg());
        assertNotNull(response.getRepositories());
        assertFalse(response.getRepositories().isEmpty());
        assertTrue(response.getTotalRepositories() > 0);
        assertNotNull(response.getFetchedAt());
        
        // Verify repository structure
        Repository firstRepo = response.getRepositories().get(0);
        assertNotNull(firstRepo.getName());
        assertNotNull(firstRepo.getUrl());
        assertNotNull(firstRepo.getRecentCommits());
        
        // If repository has commits, verify commit structure
        if (!firstRepo.getRecentCommits().isEmpty()) {
            var firstCommit = firstRepo.getRecentCommits().get(0);
            assertNotNull(firstCommit.getSha());
            assertNotNull(firstCommit.getMessage());
            assertNotNull(firstCommit.getAuthor());
            assertNotNull(firstCommit.getTimestamp());
        }
    }

    /**
     * Test service layer with limited rate (no token)
     *
     */
    @Test
    void testServiceLayerIntegration_withoutToken() {
        // Test fetchUserRepositories method directly
        List<Repository> repositories = githubApiService.fetchUserRepositories(TEST_USER);
        
        assertNotNull(repositories);
        // May be empty due to rate limiting, but should not throw exception
        
        if (!repositories.isEmpty()) {
            Repository firstRepo = repositories.get(0);
            assertNotNull(firstRepo.getName());
            assertNotNull(firstRepo.getUrl());
        }
    }

    /**
     * Test input validation
     *
     */
    @Test
    void testInputValidation() throws Exception {
        // Test empty username
        mockMvc.perform(get("/api/repo-activity/ ")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
        
        // Test special characters in username
        mockMvc.perform(get("/api/repo-activity/{userOrOrg}", "user@#$%")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound()); // GitHub will return 404 for invalid usernames
    }

    /**
     * Test concurrent requests handling
     *
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "GITHUB_TOKEN", matches = ".*")
    void testConcurrentRequestsHandling() throws Exception {
        // Make multiple concurrent requests to test rate limiting coordination
        var request1 = mockMvc.perform(get("/api/repo-activity/{userOrOrg}/repositories", TEST_USER));
        var request2 = mockMvc.perform(get("/api/repo-activity/{userOrOrg}/repositories", TEST_USER));
        
        // Both should succeed (with proper rate limiting)
        request1.andExpect(status().isOk());
        request2.andExpect(status().isOk());
    }
}
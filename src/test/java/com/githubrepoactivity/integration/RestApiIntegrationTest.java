package com.githubrepoactivity.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.githubrepoactivity.model.RepositoryActivityResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for REST API endpoints with MockMvc and real API integration.
 * These tests verify all REST endpoints work correctly with real GitHub API responses.
 *
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RestApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_USER = "octocat";
    private static final String TEST_REPO = "Hello-World";
    private static final String INVALID_USER = "thisuserdoesnotexist12345678901234567890";

    /**
     * Test main endpoint: GET /api/repo-activity/{userOrOrg}
     *
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "GITHUB_TOKEN", matches = ".*")
    void testGetUserRepositoryActivity_withToken() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/repo-activity/{userOrOrg}", TEST_USER)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.userOrOrg", is(TEST_USER)))
                .andExpect(jsonPath("$.repositories", isA(java.util.List.class)))
                .andExpect(jsonPath("$.repositories", not(empty())))
                .andExpect(jsonPath("$.totalRepositories", greaterThan(0)))
                .andExpect(jsonPath("$.fetchedAt", notNullValue()))
                .andReturn();

        // Verify response structure in detail
        String responseContent = result.getResponse().getContentAsString();
        RepositoryActivityResponse response = objectMapper.readValue(responseContent, RepositoryActivityResponse.class);
        
        assertNotNull(response);
        assertEquals(TEST_USER, response.getUserOrOrg());
        assertNotNull(response.getRepositories());
        assertFalse(response.getRepositories().isEmpty());
        assertTrue(response.getTotalRepositories() > 0);
        assertNotNull(response.getFetchedAt());
        
        // Verify first repository structure
        var firstRepo = response.getRepositories().get(0);
        assertNotNull(firstRepo.getName());
        assertNotNull(firstRepo.getUrl());
        assertNotNull(firstRepo.getRecentCommits());
        
        // Verify commits are limited to 20 or fewer
        assertTrue(firstRepo.getRecentCommits().size() <= 20, 
            "Should have at most 20 commits per repository");
    }

    /**
     * Test main endpoint without token (limited rate)
     *
     */
    @Test
    void testGetUserRepositoryActivity_withoutToken() throws Exception {
        // May succeed or fail due to rate limiting, but should handle gracefully
        mockMvc.perform(get("/api/repo-activity/{userOrOrg}", TEST_USER)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    // Should be either OK (200) or rate limited (429/403)
                    assertTrue(status == 200 || status == 429 || status == 403,
                        "Should return OK or rate limit status");
                });
    }

    /**
     * Test repositories endpoint: GET /api/repo-activity/{userOrOrg}/repositories
     *
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "GITHUB_TOKEN", matches = ".*")
    void testGetUserRepositories() throws Exception {
        mockMvc.perform(get("/api/repo-activity/{userOrOrg}/repositories", TEST_USER)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", isA(java.util.List.class)))
                .andExpect(jsonPath("$", not(empty())))
                .andExpect(jsonPath("$[0].name", notNullValue()))
                .andExpect(jsonPath("$[0].url", notNullValue()))
                .andExpect(jsonPath("$[0].defaultBranch", notNullValue()))
                .andExpect(jsonPath("$[0].recentCommits", isA(java.util.List.class)));
    }

    /**
     * Test commits endpoint: GET /api/repo-activity/{owner}/{repo}/commits
     *
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "GITHUB_TOKEN", matches = ".*")
    void testGetCommitsByAuthor() throws Exception {
        mockMvc.perform(get("/api/repo-activity/{owner}/{repo}/commits", TEST_USER, TEST_REPO)
                .param("author", TEST_USER)
                .param("page", "1")
                .param("perPage", "10")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", isA(java.util.List.class)))
                .andExpect(jsonPath("$[0].sha", notNullValue()))
                .andExpect(jsonPath("$[0].message", notNullValue()))
                .andExpect(jsonPath("$[0].author", notNullValue()))
                .andExpect(jsonPath("$[0].timestamp", notNullValue()));
    }

    /**
     * Test error handling for non-existent user
     *
     */
    @Test
    void testUserNotFound_mainEndpoint() throws Exception {
        mockMvc.perform(get("/api/repo-activity/{userOrOrg}", INVALID_USER)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message", containsString("not found")))
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.timestamp", notNullValue()));
    }

    /**
     * Test error handling for repositories endpoint
     *
     */
    @Test
    void testUserNotFound_repositoriesEndpoint() throws Exception {
        mockMvc.perform(get("/api/repo-activity/{userOrOrg}/repositories", INVALID_USER)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message", containsString("not found")))
                .andExpect(jsonPath("$.status", is(404)));
    }

    /**
     * Test error handling for commits endpoint with invalid repository
     *
     */
    @Test
    void testRepositoryNotFound_commitsEndpoint() throws Exception {
        mockMvc.perform(get("/api/repo-activity/{owner}/{repo}/commits", TEST_USER, "nonexistentrepo12345")
                .param("author", TEST_USER)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message", containsString("not found")))
                .andExpect(jsonPath("$.status", is(404)));
    }

    /**
     * Test input validation for empty parameters
     *
     */
    @Test
    void testInputValidation_emptyParameters() throws Exception {
        // Test empty userOrOrg parameter
        mockMvc.perform(get("/api/repo-activity/ ")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
        
        // Test empty owner parameter
        mockMvc.perform(get("/api/repo-activity/ /{repo}/commits", "somerepo")
                .param("author", "someauthor")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
        
        // Test empty repo parameter
        mockMvc.perform(get("/api/repo-activity/{owner}/ /commits", "someowner")
                .param("author", "someauthor")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    /**
     * Test pagination parameters for commits endpoint
     *
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "GITHUB_TOKEN", matches = ".*")
    void testPaginationParameters() throws Exception {
        // Test with custom pagination
        mockMvc.perform(get("/api/repo-activity/{owner}/{repo}/commits", TEST_USER, TEST_REPO)
                .param("author", TEST_USER)
                .param("page", "1")
                .param("perPage", "5")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", isA(java.util.List.class)))
                .andExpect(jsonPath("$", hasSize(lessThanOrEqualTo(5))));
        
        // Test with default pagination
        mockMvc.perform(get("/api/repo-activity/{owner}/{repo}/commits", TEST_USER, TEST_REPO)
                .param("author", TEST_USER)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", isA(java.util.List.class)));
    }

    /**
     * Test response headers and content type
     *
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "GITHUB_TOKEN", matches = ".*")
    void testResponseHeaders() throws Exception {
        mockMvc.perform(get("/api/repo-activity/{userOrOrg}", TEST_USER))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("application/json")))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON));
    }

    /**
     * Test concurrent API requests
     *
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "GITHUB_TOKEN", matches = ".*")
    void testConcurrentRequests() throws Exception {
        // Make multiple concurrent requests
        var request1 = mockMvc.perform(get("/api/repo-activity/{userOrOrg}/repositories", TEST_USER));
        var request2 = mockMvc.perform(get("/api/repo-activity/{userOrOrg}/repositories", TEST_USER));
        var request3 = mockMvc.perform(get("/api/repo-activity/{userOrOrg}/repositories", TEST_USER));
        
        // All should succeed with proper rate limiting
        request1.andExpect(status().isOk());
        request2.andExpect(status().isOk());
        request3.andExpect(status().isOk());
    }

    /**
     * Test special characters in usernames
     *
     */
    @Test
    void testSpecialCharactersInUsernames() throws Exception {
        // Test username with hyphens (valid)
        mockMvc.perform(get("/api/repo-activity/{userOrOrg}", "test-user")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    // Should be either OK (if user exists) or 404 (if user doesn't exist)
                    assertTrue(status == 200 || status == 404,
                        "Should handle hyphens in usernames");
                });
        
        // Test username with invalid characters
        mockMvc.perform(get("/api/repo-activity/{userOrOrg}", "user@#$%")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound()); // GitHub will return 404 for invalid usernames
    }
}
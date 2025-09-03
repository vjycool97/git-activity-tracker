package com.githubrepoactivity.config;

import com.githubrepoactivity.service.GithubApiService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.reactive.function.client.WebClient;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for authentication configuration.
 *
 */
@SpringBootTest
class AuthenticationConfigurationIntegrationTest {

    @Autowired
    private GithubApiConfig githubApiConfig;

    @Autowired
    private WebClient githubWebClient;

    @Autowired
    private GithubApiService githubApiService;

    @Test
    void contextLoads() {
        // Verify that all beans are properly configured and injected
        assertNotNull(githubApiConfig);
        assertNotNull(githubWebClient);
        assertNotNull(githubApiService);
    }

    @Test
    void githubApiConfig_hasDefaultValues() {
        // Verify default configuration
        assertNotNull(githubApiConfig.getApiUrl());
        assertEquals("https://api.github.com", githubApiConfig.getApiUrl());
        
        // Token may be null or empty in test environment
        // The important thing is that the config handles this gracefully
        assertFalse(githubApiConfig.isAuthenticated()); // Should be false without valid token
        assertEquals(60, githubApiConfig.getExpectedRateLimit()); // Unauthenticated rate limit
    }

    @Test
    void webClient_isProperlyConfigured() {
        // Verify WebClient is created and configured
        assertNotNull(githubWebClient);
        // WebClient configuration details are internal, but we can verify it exists
    }

    @SpringBootTest
    @TestPropertySource(properties = {
        "github.token=ghp_test1234567890abcdef"
    })
    static class WithValidTokenTest {

        @Autowired
        private GithubApiConfig githubApiConfig;

        @Test
        void githubApiConfig_withValidToken_isAuthenticated() {
            assertTrue(githubApiConfig.isTokenConfigured());
            assertTrue(githubApiConfig.isTokenValid());
            assertTrue(githubApiConfig.isAuthenticated());
            assertEquals(5000, githubApiConfig.getExpectedRateLimit());
        }
    }

    @SpringBootTest
    @TestPropertySource(properties = {
        "github.token=invalid_token_format"
    })
    static class WithInvalidTokenTest {

        @Autowired
        private GithubApiConfig githubApiConfig;

        @Test
        void githubApiConfig_withInvalidToken_isNotAuthenticated() {
            assertTrue(githubApiConfig.isTokenConfigured());
            assertFalse(githubApiConfig.isTokenValid());
            assertFalse(githubApiConfig.isAuthenticated());
            assertEquals(60, githubApiConfig.getExpectedRateLimit());
        }
    }
}
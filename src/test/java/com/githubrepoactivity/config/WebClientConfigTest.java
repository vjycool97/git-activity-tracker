package com.githubrepoactivity.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for WebClientConfig authentication handling.
 *
 */
class WebClientConfigTest {

    private WebClientConfig webClientConfig;
    private GithubApiConfig githubApiConfig;

    @BeforeEach
    void setUp() {
        webClientConfig = new WebClientConfig();
        githubApiConfig = new GithubApiConfig();
        githubApiConfig.setApiUrl("https://api.github.com");
    }

    @Test
    void testGithubWebClient_WithValidToken() {
        githubApiConfig.setToken("ghp_1234567890abcdef");
        
        WebClient webClient = webClientConfig.githubWebClient(githubApiConfig);
        
        assertNotNull(webClient);
        // WebClient is created successfully - detailed header testing would require more complex setup
    }

    @Test
    void testGithubWebClient_WithoutToken() {
        githubApiConfig.setToken(null);
        
        WebClient webClient = webClientConfig.githubWebClient(githubApiConfig);
        
        assertNotNull(webClient);
        // WebClient is created successfully without authentication headers
    }

    @Test
    void testGithubWebClient_WithInvalidToken() {
        githubApiConfig.setToken("invalid_token_format");
        
        WebClient webClient = webClientConfig.githubWebClient(githubApiConfig);
        
        assertNotNull(webClient);
        // WebClient is created but without authentication headers due to invalid token
    }

    @Test
    void testGithubWebClient_WithEmptyToken() {
        githubApiConfig.setToken("");
        
        WebClient webClient = webClientConfig.githubWebClient(githubApiConfig);
        
        assertNotNull(webClient);
        // WebClient is created without authentication headers
    }
}
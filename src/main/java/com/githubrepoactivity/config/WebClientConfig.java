package com.githubrepoactivity.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Configuration class for WebClient with GitHub API authentication.
 * Handles token validation and fallback behavior for unauthenticated requests.
 *
 */
@Configuration
public class WebClientConfig {
    
    private static final Logger logger = LoggerFactory.getLogger(WebClientConfig.class);
    
    @Bean
    public WebClient githubWebClient(GithubApiConfig config) {
        WebClient.Builder builder = WebClient.builder()
                .baseUrl(config.getApiUrl())
                .defaultHeader("Accept", "application/vnd.github.v3+json")
                .defaultHeader("User-Agent", "GitHub-Repo-Activity-Connector/1.0");
        
        // Validate and configure authentication
        if (isTokenValid(config.getToken())) {
            builder.defaultHeader("Authorization", "token " + config.getToken());
            logger.info("GitHub API configured with authentication token - higher rate limits available (5000 req/hour)");
        } else {
            logger.warn("GitHub API configured without authentication token - lower rate limits apply (60 req/hour)");
            if (config.getToken() != null && !config.getToken().trim().isEmpty()) {
                logger.warn("Invalid GitHub token format detected. Token should start with 'ghp_', 'gho_', 'ghu_', or 'ghs_'");
            }
        }
        
        return builder.build();
    }
    
    /**
     * Validates GitHub token format and presence.
     *
     */
    private boolean isTokenValid(String token) {
        if (token == null || token.trim().isEmpty()) {
            return false;
        }
        
        String trimmedToken = token.trim();
        
        // GitHub personal access tokens have specific prefixes
        // ghp_ - Personal access tokens
        // gho_ - OAuth tokens  
        // ghu_ - User-to-server tokens
        // ghs_ - Server-to-server tokens
        return trimmedToken.startsWith("ghp_") || 
               trimmedToken.startsWith("gho_") || 
               trimmedToken.startsWith("ghu_") || 
               trimmedToken.startsWith("ghs_");
    }
}
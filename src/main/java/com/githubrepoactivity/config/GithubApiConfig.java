package com.githubrepoactivity.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;

/**
 * Configuration class for GitHub API settings with token validation.
 *
 */
@Configuration
@ConfigurationProperties(prefix = "github")
public class GithubApiConfig {
    
    private static final Logger logger = LoggerFactory.getLogger(GithubApiConfig.class);
    
    private String apiUrl;
    private String token;

    public String getApiUrl() {
        return apiUrl;
    }
    
    public void setApiUrl(String apiUrl) {
        this.apiUrl = apiUrl;
    }
    
    public String getToken() {
        return token;
    }
    
    public void setToken(String token) {
        this.token = token;
    }
    
    /**
     * Validates configuration after properties are loaded.
     *
     */
    @PostConstruct
    public void validateConfiguration() {
        if (apiUrl == null || apiUrl.trim().isEmpty()) {
            logger.warn("GitHub API URL not configured, using default: https://api.github.com");
            this.apiUrl = "https://api.github.com";
        }
        
        if (!isTokenConfigured()) {
            logger.warn("GitHub token not configured. Application will use unauthenticated requests with lower rate limits (60 requests/hour)");
            logger.info("To configure authentication, set the GITHUB_TOKEN environment variable with a valid GitHub personal access token");
        } else if (!isTokenValid()) {
            logger.error("Invalid GitHub token format detected. Token should start with 'ghp_', 'gho_', 'ghu_', or 'ghs_'");
            logger.info("Please check your GITHUB_TOKEN environment variable and ensure it contains a valid GitHub personal access token");
        } else {
            logger.info("GitHub token configured successfully. Higher rate limits available (5000 requests/hour)");
        }
    }
    
    /**
     * Checks if a token is configured (not null or empty).
     *
     */
    public boolean isTokenConfigured() {
        return token != null && !token.trim().isEmpty();
    }
    
    /**
     * Validates GitHub token format.
     *
     */
    public boolean isTokenValid() {
        if (!isTokenConfigured()) {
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
    
    /**
     * Returns whether the application is running in authenticated mode.
     *
     */
    public boolean isAuthenticated() {
        return isTokenConfigured() && isTokenValid();
    }
    
    /**
     * Gets the expected rate limit based on authentication status.
     *
     */
    public int getExpectedRateLimit() {
        return isAuthenticated() ? 5000 : 60;
    }
}
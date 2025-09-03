package com.githubrepoactivity.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for GithubApiConfig authentication validation.
 *
 */
class GithubApiConfigTest {

    private GithubApiConfig config;

    @BeforeEach
    void setUp() {
        config = new GithubApiConfig();
        config.setApiUrl("https://api.github.com");
    }

    @Test
    void testIsTokenConfigured_WithValidToken() {
        config.setToken("ghp_1234567890abcdef");
        assertTrue(config.isTokenConfigured());
    }

    @Test
    void testIsTokenConfigured_WithNullToken() {
        config.setToken(null);
        assertFalse(config.isTokenConfigured());
    }

    @Test
    void testIsTokenConfigured_WithEmptyToken() {
        config.setToken("");
        assertFalse(config.isTokenConfigured());
    }

    @Test
    void testIsTokenConfigured_WithWhitespaceToken() {
        config.setToken("   ");
        assertFalse(config.isTokenConfigured());
    }

    @Test
    void testIsTokenValid_WithValidPersonalAccessToken() {
        config.setToken("ghp_1234567890abcdef");
        assertTrue(config.isTokenValid());
    }

    @Test
    void testIsTokenValid_WithValidOAuthToken() {
        config.setToken("gho_1234567890abcdef");
        assertTrue(config.isTokenValid());
    }

    @Test
    void testIsTokenValid_WithValidUserToServerToken() {
        config.setToken("ghu_1234567890abcdef");
        assertTrue(config.isTokenValid());
    }

    @Test
    void testIsTokenValid_WithValidServerToServerToken() {
        config.setToken("ghs_1234567890abcdef");
        assertTrue(config.isTokenValid());
    }

    @Test
    void testIsTokenValid_WithInvalidPrefix() {
        config.setToken("invalid_1234567890abcdef");
        assertFalse(config.isTokenValid());
    }

    @Test
    void testIsTokenValid_WithNoToken() {
        config.setToken(null);
        assertFalse(config.isTokenValid());
    }

    @Test
    void testIsAuthenticated_WithValidToken() {
        config.setToken("ghp_1234567890abcdef");
        assertTrue(config.isAuthenticated());
    }

    @Test
    void testIsAuthenticated_WithInvalidToken() {
        config.setToken("invalid_token");
        assertFalse(config.isAuthenticated());
    }

    @Test
    void testIsAuthenticated_WithNoToken() {
        config.setToken(null);
        assertFalse(config.isAuthenticated());
    }

    @Test
    void testGetExpectedRateLimit_WithAuthentication() {
        config.setToken("ghp_1234567890abcdef");
        assertEquals(5000, config.getExpectedRateLimit());
    }

    @Test
    void testGetExpectedRateLimit_WithoutAuthentication() {
        config.setToken(null);
        assertEquals(60, config.getExpectedRateLimit());
    }

    @Test
    void testGetExpectedRateLimit_WithInvalidToken() {
        config.setToken("invalid_token");
        assertEquals(60, config.getExpectedRateLimit());
    }
}
package com.githubrepoactivity.integration;

import org.junit.platform.suite.api.SelectClasses;
import org.junit.platform.suite.api.Suite;

/**
 * Integration test suite that runs all end-to-end integration tests.
 * This suite covers all requirements for task 11:
 * - Complete user repository activity flow integration tests
 * - CLI interface tests with real GitHub API calls
 * - REST API endpoint tests with MockMvc and real API integration
 *
 * 
 * To run with GitHub token for full functionality:
 * export GITHUB_TOKEN=your_token_here
 * ./gradlew test --tests "com.githubrepoactivity.integration.IntegrationTestSuite"
 * 
 * To run without token (limited functionality):
 * ./gradlew test --tests "com.githubrepoactivity.integration.IntegrationTestSuite"
 */
@Suite
@SelectClasses({
    EndToEndIntegrationTest.class,
    CliIntegrationTest.class,
    RestApiIntegrationTest.class
})
public class IntegrationTestSuite {
    // This class serves as a test suite runner
    // Individual test classes contain the actual test implementations
}
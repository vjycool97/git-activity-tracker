# Integration Tests

This directory contains comprehensive integration tests for the GitHub Repository Activity Connector application. These tests verify end-to-end functionality with real GitHub API calls.

## Test Coverage

### Requirements Tested
- **7.1**: CLI interface functionality
- **7.2**: REST API endpoints
- **7.3**: Service layer integration
- **7.4**: Error handling and validation
- **7.5**: HTTP status codes and JSON responses

### Test Classes

#### EndToEndIntegrationTest
- Tests complete user repository activity flow through REST API
- Verifies service layer integration with real GitHub API
- Tests error handling for various scenarios
- Validates concurrent request handling

#### CliIntegrationTest
- Tests CLI interface with real GitHub API calls
- Verifies output formatting and error messages
- Tests various CLI scenarios (valid user, invalid user, no args, etc.)
- Validates user-friendly error handling

#### RestApiIntegrationTest
- Tests all REST API endpoints with MockMvc
- Verifies JSON response structure and content
- Tests input validation and error responses
- Validates HTTP status codes and headers

## Running the Tests

### With GitHub Token (Recommended)
For full functionality and higher rate limits:

```bash
export GITHUB_TOKEN=your_github_token_here
./gradlew test --tests "com.githubrepoactivity.integration.*"
```

### Without GitHub Token
Limited functionality due to rate limits:

```bash
./gradlew test --tests "com.githubrepoactivity.integration.*"
```

### Running Individual Test Classes

```bash
# End-to-end integration tests
./gradlew test --tests "com.githubrepoactivity.integration.EndToEndIntegrationTest"

# CLI integration tests
./gradlew test --tests "com.githubrepoactivity.integration.CliIntegrationTest"

# REST API integration tests
./gradlew test --tests "com.githubrepoactivity.integration.RestApiIntegrationTest"

# Run complete test suite
./gradlew test --tests "com.githubrepoactivity.integration.IntegrationTestSuite"
```

## Test Configuration

### Environment Variables
- `GITHUB_TOKEN`: Optional GitHub personal access token for higher rate limits
- Tests marked with `@EnabledIfEnvironmentVariable` only run when token is provided

### Test Profiles
- Tests use the `test` profile with configuration from `application-test.yml`
- Logging is set to DEBUG level for detailed test output

### Test Data
- Uses `octocat` as the primary test user (well-known GitHub test account)
- Uses `Hello-World` as the test repository
- Uses predictable invalid usernames for error testing

## Expected Behavior

### With GitHub Token
- All tests should pass
- Full repository and commit data retrieval
- Proper rate limiting coordination
- Detailed error handling verification

### Without GitHub Token
- Some tests may be skipped or show limited results due to rate limits
- Basic functionality tests should still pass
- Rate limiting error handling can be verified

## Troubleshooting

### Rate Limiting Issues
If you encounter rate limiting errors:
1. Set a valid `GITHUB_TOKEN` environment variable
2. Wait for the rate limit reset time
3. Run tests individually to reduce API calls

### Network Issues
If tests fail due to network connectivity:
1. Check internet connection
2. Verify GitHub API is accessible
3. Check for firewall or proxy issues

### Test Failures
If specific tests fail:
1. Check the test output for detailed error messages
2. Verify the test user (`octocat`) and repository (`Hello-World`) still exist
3. Check if GitHub API responses have changed structure

## Maintenance

### Updating Test Data
If test users or repositories become unavailable:
1. Update the constants in test classes
2. Ensure new test data has predictable structure
3. Update expected assertions accordingly

### Adding New Tests
When adding new integration tests:
1. Follow the existing naming conventions
2. Add appropriate requirement comments
3. Include both token and no-token scenarios where applicable
4. Update this README with new test descriptions
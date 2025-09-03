# GitHub Repo Activity Connector

A Spring Boot application and CLI to fetch and display comprehensive repository activity for any GitHub user or organization. The application retrieves all public repositories and fetches the 20 most recent commits for each repository, providing detailed insights into development activity.

## Features

- **Complete Repository Activity**: Fetch all public repositories for a user/organization with their 20 most recent commits
- **REST API Endpoints**: 
  - `/api/repo-activity/{userOrOrg}` - Complete repository activity
  - `/api/repo-activity/{userOrOrg}/repositories` - Just repositories
  - `/api/repo-activity/{owner}/{repo}/commits` - Commits by author with pagination
- **CLI Interface**: Interactive command-line tool for repository analysis
- **GitHub Authentication**: Support for personal access tokens with automatic rate limit management
- **Intelligent Rate Limiting**: Proactive rate limit handling with exponential backoff
- **Concurrent Processing**: Parallel commit fetching for improved performance
- **Comprehensive Error Handling**: Clear error messages for all failure scenarios
- **Docker Support**: Ready-to-deploy containerized application

## Getting Started

### Prerequisites

- **Java 17+**: Required for running the application
- **GitHub Personal Access Token**: Highly recommended for production use
  - Without token: 60 requests/hour (very limited)
  - With token: 5,000 requests/hour (recommended for any real usage)

### Quick Start

1. **Clone and Build**
   ```bash
   git clone <repository-url>
   cd github-repo-activity-connector
   ./gradlew build
   ```

2. **Set up GitHub Token** (Recommended)
   ```bash
   export GITHUB_TOKEN=ghp_your_token_here
   ```

3. **Run the Application**
   ```bash
   # As REST API server
   java -jar build/libs/github-repo-activity-connector.jar
   
   # As CLI tool
   java -jar build/libs/github-repo-activity-connector.jar <username-or-org>
   ```

## API Endpoints

### 1. Complete Repository Activity
**GET** `/api/repo-activity/{userOrOrg}`

Fetches all public repositories for a user/organization and their 20 most recent commits.

**Example Request:**
```bash
curl http://localhost:8080/api/repo-activity/octocat
```

**Example Response:**
```json
{
  "userOrOrg": "octocat",
  "repositories": [
    {
      "name": "Hello-World",
      "description": "My first repository on GitHub!",
      "url": "https://github.com/octocat/Hello-World",
      "defaultBranch": "main",
      "createdAt": "2011-01-26T19:01:12Z",
      "updatedAt": "2024-01-15T10:30:00Z",
      "recentCommits": [
        {
          "sha": "7fd1a60b01f91b314f59955a4e4d4e80d8edf11d",
          "message": "Update README.md",
          "author": {
            "name": "The Octocat",
            "email": "octocat@github.com"
          },
          "timestamp": "2024-01-15T10:30:00Z",
          "htmlUrl": "https://github.com/octocat/Hello-World/commit/7fd1a60b01f91b314f59955a4e4d4e80d8edf11d"
        }
      ]
    }
  ],
  "totalRepositories": 8,
  "fetchedAt": "2024-01-15T15:45:30Z"
}
```

### 2. User Repositories Only
**GET** `/api/repo-activity/{userOrOrg}/repositories`

Fetches only the repository list without commits.

**Example Request:**
```bash
curl http://localhost:8080/api/repo-activity/octocat/repositories
```

### 3. Repository Commits by Author
**GET** `/api/repo-activity/{owner}/{repo}/commits?author={author}&page={page}&perPage={perPage}`

Fetches commits by a specific author with pagination support.

**Parameters:**
- `author` (required): GitHub username to filter commits
- `page` (optional, default: 1): Page number for pagination
- `perPage` (optional, default: 30): Number of commits per page

**Example Request:**
```bash
curl "http://localhost:8080/api/repo-activity/octocat/Hello-World/commits?author=octocat&page=1&perPage=10"
```

## CLI Usage

The CLI provides an interactive way to analyze repository activity:

```bash
# Basic usage
java -jar build/libs/github-repo-activity-connector.jar octocat

# With environment variables
GITHUB_TOKEN=ghp_your_token java -jar build/libs/github-repo-activity-connector.jar microsoft
```

**CLI Output Example:**
```
Fetching repository activity for user: octocat
Found 8 repositories

Repository: Hello-World
Description: My first repository on GitHub!
URL: https://github.com/octocat/Hello-World
Created: 2011-01-26, Updated: 2024-01-15
Recent Commits (20):
  - 7fd1a60: Update README.md (The Octocat, 2024-01-15)
  - abc123d: Initial commit (The Octocat, 2011-01-26)

Repository: Spoon-Knife
Description: This repo is for demonstration purposes only.
...
```

## Configuration

### GitHub Token Setup

#### Creating a Personal Access Token

1. Go to GitHub Settings → Developer settings → Personal access tokens → Tokens (classic)
2. Click "Generate new token (classic)"
3. Select scopes:
   - `public_repo` (for accessing public repositories)
   - `read:user` (for reading user information)
4. Copy the generated token (starts with `ghp_`)

#### Setting the Token

**Environment Variable (Recommended):**
```bash
export GITHUB_TOKEN=ghp_your_personal_access_token_here
```

**Application Configuration:**
```yaml
github:
  token: ghp_your_personal_access_token_here
```

**Docker Environment:**
```bash
docker run -e GITHUB_TOKEN=ghp_your_token github-repo-activity-connector
```

### Application Configuration

The application can be configured via `src/main/resources/application.yml`:

```yaml
github:
  api-url: https://api.github.com  # GitHub API base URL
  token: ${GITHUB_TOKEN:}          # Personal access token (from env var)

server:
  port: 8080                       # Server port

spring:
  main:
    banner-mode: console           # Spring Boot banner display
```

### Environment Variables

| Variable | Description | Default | Required |
|----------|-------------|---------|----------|
| `GITHUB_TOKEN` | GitHub Personal Access Token | None | Recommended |
| `SERVER_PORT` | Application server port | 8080 | No |
| `GITHUB_API_URL` | GitHub API base URL | https://api.github.com | No |

## Rate Limiting & Best Practices

### GitHub API Rate Limits

- **Without Authentication**: 60 requests per hour per IP
- **With Personal Access Token**: 5,000 requests per hour per token
- **Enterprise**: Up to 15,000 requests per hour

### Rate Limiting Behavior

The application implements intelligent rate limiting:

1. **Proactive Monitoring**: Tracks remaining requests via response headers
2. **Exponential Backoff**: Automatically retries with increasing delays
3. **Concurrent Control**: Limits parallel requests to respect rate limits
4. **Graceful Degradation**: Continues processing successful requests even if some fail

### Best Practices

1. **Always Use Authentication**: Set `GITHUB_TOKEN` for production use
2. **Monitor Rate Limits**: Check application logs for rate limit warnings
3. **Batch Processing**: For large organizations, consider processing in smaller batches
4. **Caching**: Results are timestamped; implement caching for repeated requests
5. **Error Handling**: Always check response status and handle errors appropriately

### Rate Limit Headers

The application monitors these GitHub API headers:
- `X-RateLimit-Limit`: Total rate limit
- `X-RateLimit-Remaining`: Remaining requests
- `X-RateLimit-Reset`: Reset time (Unix timestamp)
- `X-RateLimit-Used`: Used requests

## Docker Deployment

### Basic Docker Usage

```bash
# Build the image
docker build -t github-repo-activity-connector .

# Run with token
docker run -p 8080:8080 \
  -e GITHUB_TOKEN=ghp_your_token \
  github-repo-activity-connector

# Run as CLI
docker run --rm \
  -e GITHUB_TOKEN=ghp_your_token \
  github-repo-activity-connector \
  octocat
```

### Docker Compose

1. **Create `.env` file:**
   ```env
   GITHUB_TOKEN=ghp_your_personal_access_token_here
   SERVER_PORT=8080
   ```

2. **Run with Docker Compose:**
   ```bash
   docker-compose up --build
   ```

3. **Access the API:**
   ```bash
   curl http://localhost:8080/api/repo-activity/octocat
   ```

## Error Handling

### Common Error Scenarios

| HTTP Status | Error Type | Description | Solution |
|-------------|------------|-------------|----------|
| 404 | User Not Found | GitHub user/organization doesn't exist | Verify username spelling |
| 403 | Rate Limited | API rate limit exceeded | Wait for reset or use token |
| 403 | Forbidden | Invalid or expired token | Check token permissions |
| 401 | Unauthorized | Authentication failed | Verify token format |
| 500 | Server Error | Internal application error | Check logs for details |

### Error Response Format

```json
{
  "timestamp": "2024-01-15T15:45:30Z",
  "status": 404,
  "error": "Not Found",
  "message": "GitHub user 'nonexistentuser' not found",
  "path": "/api/repo-activity/nonexistentuser"
}
```

## Testing

### Run All Tests
```bash
./gradlew test
```

### Test Categories
```bash
# Unit tests only
./gradlew test --tests "*Test"

# Integration tests only  
./gradlew test --tests "*IntegrationTest"

# Specific test class
./gradlew test --tests "GithubApiServiceTest"
```

### Test Configuration

For integration tests, set up a test token:
```bash
export GITHUB_TEST_TOKEN=ghp_your_test_token
./gradlew test
```

## Troubleshooting

### Common Issues

**1. Rate Limit Exceeded**
```
Error: Rate limit exceeded. Try again in X minutes.
```
- **Solution**: Set `GITHUB_TOKEN` environment variable or wait for rate limit reset

**2. User Not Found**
```
Error: GitHub user 'username' not found
```
- **Solution**: Verify the username exists on GitHub and is spelled correctly

**3. Token Authentication Failed**
```
Error: Bad credentials
```
- **Solution**: Check that your token is valid and has correct permissions

**4. Empty Repository List**
```
No repositories found for user 'username'
```
- **Possible Causes**: User has no public repositories or all repositories are private

**5. Connection Timeout**
```
Error: Connection timeout
```
- **Solution**: Check internet connection and GitHub API status

### Debug Mode

Enable debug logging by setting:
```bash
export LOGGING_LEVEL_COM_GITHUBREPOACTIVITY=DEBUG
```

### Performance Tips

- **Large Organizations**: May take several minutes to process all repositories
- **Concurrent Processing**: The application automatically optimizes concurrent requests
- **Memory Usage**: Large organizations may require increased JVM heap size:
  ```bash
  java -Xmx2g -jar github-repo-activity-connector.jar
  ```

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests for new functionality
5. Run the test suite: `./gradlew test`
6. Submit a pull request

## License

MIT License - see LICENSE file for details
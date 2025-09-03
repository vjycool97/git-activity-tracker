# GitHub Repository Activity Connector - Setup Guide

This guide provides detailed instructions for setting up and configuring the GitHub Repository Activity Connector.

## Prerequisites

### System Requirements
- **Java 17 or higher**: Required for running the application
- **Git**: For cloning the repository
- **Internet connection**: For accessing GitHub API

### GitHub Requirements
- **GitHub Account**: For creating personal access tokens
- **Personal Access Token**: Highly recommended for production use

## Step-by-Step Setup

### 1. Clone and Build

```bash
# Clone the repository
git clone <repository-url>
cd github-repo-activity-connector

# Build the application
./gradlew build

# Verify build success
ls build/libs/github-repo-activity-connector*.jar
```

### 2. GitHub Token Setup (Recommended)

#### Creating a Personal Access Token

1. **Navigate to GitHub Settings**
   - Go to https://github.com/settings/tokens
   - Or: GitHub Profile → Settings → Developer settings → Personal access tokens → Tokens (classic)

2. **Generate New Token**
   - Click "Generate new token (classic)"
   - Give it a descriptive name (e.g., "Repo Activity Connector")
   - Set expiration (recommend 90 days for security)

3. **Select Required Scopes**
   - ✅ `public_repo` - Access public repositories
   - ✅ `read:user` - Read user profile information
   - ❌ Do NOT select private repository access unless needed

4. **Generate and Copy Token**
   - Click "Generate token"
   - **IMPORTANT**: Copy the token immediately (starts with `ghp_`)
   - Store it securely (you won't be able to see it again)

#### Setting the Token

**Option 1: Environment Variable (Recommended)**
```bash
# Linux/macOS
export GITHUB_TOKEN=ghp_your_token_here

# Windows Command Prompt
set GITHUB_TOKEN=ghp_your_token_here

# Windows PowerShell
$env:GITHUB_TOKEN="ghp_your_token_here"

# Make permanent (Linux/macOS)
echo 'export GITHUB_TOKEN=ghp_your_token_here' >> ~/.bashrc
source ~/.bashrc
```

**Option 2: Configuration File**
```yaml
# src/main/resources/application.yml
github:
  token: ghp_your_token_here
```

**Option 3: Docker Environment**
```bash
docker run -e GITHUB_TOKEN=ghp_your_token_here github-repo-activity-connector
```

### 3. Configuration

#### Basic Configuration

Copy the example configuration:
```bash
cp application-example.yml src/main/resources/application.yml
```

Edit `src/main/resources/application.yml`:
```yaml
github:
  token: ${GITHUB_TOKEN:}  # Uses environment variable

server:
  port: 8080  # Change if needed

app:
  rate-limit:
    max-concurrent-requests: 5  # Adjust based on your needs
```

#### Advanced Configuration

For production environments, consider:

```yaml
app:
  rate-limit:
    max-concurrent-requests: 10    # Higher for better performance
    max-retries: 5                 # More retries for reliability
    initial-delay-ms: 500          # Faster initial retry
    max-delay-ms: 60000           # Longer max delay

  timeout:
    connection-timeout-ms: 15000   # Longer connection timeout
    read-timeout-ms: 60000        # Longer read timeout

logging:
  level:
    com.githubrepoactivity: WARN  # Less verbose logging
```

### 4. Testing the Setup

#### Verify Token Setup
```bash
# Check if token is set
echo $GITHUB_TOKEN

# Should show: ghp_... (your token)
```

#### Test CLI Mode
```bash
# Test with a known user
java -jar build/libs/github-repo-activity-connector.jar octocat

# Expected output: Repository list with commits
```

#### Test REST API Mode
```bash
# Start the server
java -jar build/libs/github-repo-activity-connector.jar

# In another terminal, test the API
curl http://localhost:8080/api/repo-activity/octocat

# Expected: JSON response with repositories and commits
```

### 5. Verification Checklist

- [ ] Java 17+ installed (`java -version`)
- [ ] Application builds successfully (`./gradlew build`)
- [ ] GitHub token created and set
- [ ] CLI mode works with test user
- [ ] REST API responds correctly
- [ ] No rate limit errors in logs

## Environment-Specific Setup

### Development Environment

```bash
# Set development profile
export SPRING_PROFILES_ACTIVE=dev

# Enable debug logging
export LOGGING_LEVEL_COM_GITHUBREPOACTIVITY=DEBUG

# Use development configuration
cp application-example.yml src/main/resources/application-dev.yml
```

### Production Environment

```bash
# Set production profile
export SPRING_PROFILES_ACTIVE=prod

# Set production token
export GITHUB_TOKEN=ghp_production_token_here

# Configure for production
export SERVER_PORT=8080
export APP_RATE_LIMIT_MAX_CONCURRENT_REQUESTS=10
```

### Docker Environment

```bash
# Create .env file for Docker Compose
cat > .env << EOF
GITHUB_TOKEN=ghp_your_token_here
SERVER_PORT=8080
SPRING_PROFILES_ACTIVE=prod
EOF

# Run with Docker Compose
docker-compose up --build
```

## Troubleshooting Setup Issues

### Common Problems

**1. "Bad credentials" error**
- Check token format (should start with `ghp_`)
- Verify token hasn't expired
- Ensure token has correct scopes

**2. "Rate limit exceeded" immediately**
- Token not being used (check environment variable)
- Token is invalid or expired
- Multiple applications using same token

**3. Build failures**
- Check Java version (`java -version`)
- Ensure internet connection for dependencies
- Try `./gradlew clean build`

**4. Connection timeouts**
- Check internet connection
- Verify GitHub API is accessible
- Consider increasing timeout values

### Debug Commands

```bash
# Check environment variables
env | grep GITHUB

# Test GitHub API access
curl -H "Authorization: token $GITHUB_TOKEN" https://api.github.com/user

# Check application logs
java -jar build/libs/github-repo-activity-connector.jar --debug

# Test with verbose logging
LOGGING_LEVEL_COM_GITHUBREPOACTIVITY=DEBUG java -jar build/libs/github-repo-activity-connector.jar octocat
```

## Security Best Practices

### Token Security
- **Never commit tokens to version control**
- **Use environment variables in production**
- **Rotate tokens regularly (every 90 days)**
- **Use minimal required scopes**
- **Monitor token usage in GitHub settings**

### Application Security
- **Run with minimal privileges**
- **Keep dependencies updated**
- **Use HTTPS in production**
- **Monitor application logs**
- **Implement proper error handling**

## Performance Optimization

### Rate Limit Optimization
```yaml
app:
  rate-limit:
    max-concurrent-requests: 8  # Optimal for most use cases
    max-retries: 3              # Balance between reliability and speed
```

### Memory Optimization
```bash
# For large organizations (1000+ repos)
java -Xmx2g -jar github-repo-activity-connector.jar

# For small to medium use (default)
java -Xmx512m -jar github-repo-activity-connector.jar
```

### Network Optimization
```yaml
app:
  timeout:
    connection-timeout-ms: 5000   # Faster failure detection
    read-timeout-ms: 30000        # Adequate for large responses
```

## Next Steps

After successful setup:

1. **Read the API Documentation** in README.md
2. **Run the Test Suite**: `./gradlew test`
3. **Try Different Users/Organizations**
4. **Integrate with Your Workflow**
5. **Monitor Performance and Rate Limits**

For additional help, check the troubleshooting section in README.md or review the application logs.
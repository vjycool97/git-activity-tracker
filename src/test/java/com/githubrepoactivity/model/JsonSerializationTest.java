package com.githubrepoactivity.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class JsonSerializationTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    void testRepositoryJsonSerialization() throws Exception {
        // Arrange
        Author author = Author.builder()
                .login("testuser")
                .name("Test User")
                .email("test@example.com")
                .build();

        Commit commit = Commit.builder()
                .sha("abc123")
                .message("Test commit")
                .author(author)
                .timestamp(LocalDateTime.of(2023, 1, 1, 12, 0, 0))
                .htmlUrl("https://github.com/test/repo/commit/abc123")
                .build();

        Repository repository = Repository.builder()
                .name("test-repo")
                .description("Test repository")
                .url("https://github.com/test/repo")
                .defaultBranch("main")
                .createdAt(LocalDateTime.of(2020, 1, 1, 12, 0, 0))
                .updatedAt(LocalDateTime.of(2023, 1, 1, 12, 0, 0))
                .totalCommits(42)
                .recentCommits(Collections.singletonList(commit))
                .build();

        // Act
        String json = objectMapper.writeValueAsString(repository);
        Repository deserializedRepo = objectMapper.readValue(json, Repository.class);

        // Assert
        assertNotNull(json);
        assertTrue(json.contains("\"name\":\"test-repo\""));
        assertTrue(json.contains("\"totalCommits\":42"));
        assertTrue(json.contains("\"createdAt\":\"2020-01-01T12:00:00\""));
        
        assertEquals(repository.getName(), deserializedRepo.getName());
        assertEquals(repository.getTotalCommits(), deserializedRepo.getTotalCommits());
        assertEquals(repository.getCreatedAt(), deserializedRepo.getCreatedAt());
    }

    @Test
    void testRepositoryActivityResponseJsonSerialization() throws Exception {
        // Arrange
        Repository repo1 = Repository.builder()
                .name("repo1")
                .description("First repo")
                .url("https://github.com/test/repo1")
                .totalCommits(10)
                .recentCommits(Collections.emptyList())
                .build();

        Repository repo2 = Repository.builder()
                .name("repo2")
                .description("Second repo")
                .url("https://github.com/test/repo2")
                .totalCommits(20)
                .recentCommits(Collections.emptyList())
                .build();

        RepositoryActivityResponse response = RepositoryActivityResponse.builder()
                .userOrOrg("testuser")
                .repositories(Arrays.asList(repo1, repo2))
                .totalRepositories(2)
                .fetchedAt(LocalDateTime.of(2023, 1, 1, 12, 0, 0))
                .build();

        // Act
        String json = objectMapper.writeValueAsString(response);
        RepositoryActivityResponse deserializedResponse = objectMapper.readValue(json, RepositoryActivityResponse.class);

        // Assert
        assertNotNull(json);
        assertTrue(json.contains("\"userOrOrg\":\"testuser\""));
        assertTrue(json.contains("\"totalRepositories\":2"));
        assertTrue(json.contains("\"fetchedAt\":\"2023-01-01T12:00:00\""));
        
        assertEquals(response.getUserOrOrg(), deserializedResponse.getUserOrOrg());
        assertEquals(response.getTotalRepositories(), deserializedResponse.getTotalRepositories());
        assertEquals(response.getFetchedAt(), deserializedResponse.getFetchedAt());
        assertEquals(2, deserializedResponse.getRepositories().size());
    }
}
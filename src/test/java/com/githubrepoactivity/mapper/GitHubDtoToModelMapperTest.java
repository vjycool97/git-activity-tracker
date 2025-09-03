package com.githubrepoactivity.mapper;

import com.githubrepoactivity.dto.*;
import com.githubrepoactivity.model.*;
import org.junit.jupiter.api.Test;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class GitHubDtoToModelMapperTest {

    @Test
    void testToAuthor() {
        GitHubAuthorDTO dto = new GitHubAuthorDTO();
        dto.setLogin("testuser");
        dto.setName("Test User");
        dto.setEmail("test@example.com");
        Author author = GitHubDtoToModelMapper.toAuthor(dto);
        assertEquals("testuser", author.getLogin());
        assertEquals("Test User", author.getName());
        assertEquals("test@example.com", author.getEmail());
    }

    @Test
    void testToCommit() {
        GitHubAuthorDTO authorDTO = new GitHubAuthorDTO();
        authorDTO.setLogin("testuser");
        authorDTO.setName("Test User");
        authorDTO.setEmail("test@example.com");
        authorDTO.setDate("2020-01-01T12:00:00Z");

        GitHubCommitDetailsDTO commitDetails = new GitHubCommitDetailsDTO();
        commitDetails.setMessage("Initial commit");
        commitDetails.setAuthor(authorDTO);

        GitHubCommitDTO commitDTO = new GitHubCommitDTO();
        commitDTO.setSha("abc123");
        commitDTO.setCommit(commitDetails);
        commitDTO.setHtml_url("http://github.com/commiturl");

        Commit commit = GitHubDtoToModelMapper.toCommit(commitDTO);
        assertEquals("abc123", commit.getSha());
        assertEquals("Initial commit", commit.getMessage());
        assertEquals("testuser", commit.getAuthor().getLogin());
        assertNotNull(commit.getTimestamp());
    }

    @Test
    void testToRepository() {
        GitHubRepositoryDTO repoDTO = new GitHubRepositoryDTO();
        repoDTO.setName("sample-repo");
        repoDTO.setDescription("desc");
        repoDTO.setHtml_url("http://github.com/repo");
        repoDTO.setDefault_branch("main");
        repoDTO.setCreated_at("2020-01-01T12:00:00Z");
        repoDTO.setUpdated_at("2023-01-01T12:00:00Z");

        Repository repo = GitHubDtoToModelMapper.toRepository(repoDTO, Collections.emptyList());
        assertEquals("sample-repo", repo.getName());
        assertEquals("desc", repo.getDescription());
        assertEquals("http://github.com/repo", repo.getUrl());
        assertEquals("main", repo.getDefaultBranch());
        assertNotNull(repo.getCreatedAt());
        assertNotNull(repo.getUpdatedAt());
        assertNull(repo.getTotalCommits()); // Should be null when not provided
        assertNotNull(repo.getRecentCommits());
    }

    @Test
    void testToRepositoryWithTotalCommits() {
        GitHubRepositoryDTO repoDTO = new GitHubRepositoryDTO();
        repoDTO.setName("sample-repo");
        repoDTO.setDescription("desc");
        repoDTO.setHtml_url("http://github.com/repo");
        repoDTO.setDefault_branch("main");
        repoDTO.setCreated_at("2020-01-01T12:00:00Z");
        repoDTO.setUpdated_at("2023-01-01T12:00:00Z");

        Repository repo = GitHubDtoToModelMapper.toRepository(repoDTO, Collections.emptyList(), 42);
        assertEquals("sample-repo", repo.getName());
        assertEquals("desc", repo.getDescription());
        assertEquals("http://github.com/repo", repo.getUrl());
        assertEquals("main", repo.getDefaultBranch());
        assertNotNull(repo.getCreatedAt());
        assertNotNull(repo.getUpdatedAt());
        assertEquals(42, repo.getTotalCommits());
        assertNotNull(repo.getRecentCommits());
    }

    @Test
    void testToRepositoryActivityResponse() {
        Repository repo1 = Repository.builder()
                .name("repo1")
                .description("First repo")
                .url("http://github.com/repo1")
                .recentCommits(Collections.emptyList())
                .build();

        Repository repo2 = Repository.builder()
                .name("repo2")
                .description("Second repo")
                .url("http://github.com/repo2")
                .recentCommits(Collections.emptyList())
                .build();

        RepositoryActivityResponse response = GitHubDtoToModelMapper.toRepositoryActivityResponse(
                "testuser", 
                java.util.Arrays.asList(repo1, repo2)
        );

        assertEquals("testuser", response.getUserOrOrg());
        assertEquals(2, response.getRepositories().size());
        assertEquals(2, response.getTotalRepositories());
        assertNotNull(response.getFetchedAt());
    }
}
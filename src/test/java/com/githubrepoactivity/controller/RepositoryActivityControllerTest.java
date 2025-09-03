package com.githubrepoactivity.controller;

import com.githubrepoactivity.model.Author;
import com.githubrepoactivity.model.Commit;
import com.githubrepoactivity.model.Repository;
import com.githubrepoactivity.model.RepositoryActivityResponse;
import com.githubrepoactivity.service.GithubApiService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RepositoryActivityController.class)
class RepositoryActivityControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private GithubApiService githubApiService;

    @Test
    void getCommitsByAuthorWithPagination_success() throws Exception {
        Commit commit = Commit.builder()
                .sha("abc123")
                .message("Initial commit")
                .author(Author.builder().login("testuser").name("Test User").email("test@example.com").build())
                .timestamp(LocalDateTime.parse("2023-01-01T12:00:00"))
                .htmlUrl("http://github.com/repo/commit/abc123")
                .build();

        Mockito.when(githubApiService.fetchCommitsByAuthorWithPagination(
                eq("octocat"), eq("Hello-World"), eq("octocat"), eq(1), eq(2)
        )).thenReturn(Arrays.asList(commit));

        mockMvc.perform(get("/api/repo-activity/octocat/Hello-World/commits")
                        .param("author", "octocat")
                        .param("page", "1")
                        .param("perPage", "2")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].sha", is("abc123")))
                .andExpect(jsonPath("$[0].message", is("Initial commit")))
                .andExpect(jsonPath("$[0].author.login", is("testuser")));
    }

    @Test
    void getCommitsByAuthorWithPagination_empty() throws Exception {
        Mockito.when(githubApiService.fetchCommitsByAuthorWithPagination(
                eq("octocat"), eq("Hello-World"), eq("otheruser"), eq(1), eq(2)
        )).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/repo-activity/octocat/Hello-World/commits")
                        .param("author", "otheruser")
                        .param("page", "1")
                        .param("perPage", "2")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void getCommitsByAuthorWithPagination_error() throws Exception {
        Mockito.when(githubApiService.fetchCommitsByAuthorWithPagination(
                anyString(), anyString(), anyString(), anyInt(), anyInt()
        )).thenThrow(new RuntimeException("GitHub API error"));

        mockMvc.perform(get("/api/repo-activity/octocat/Hello-World/commits")
                        .param("author", "octocat")
                        .param("page", "1")
                        .param("perPage", "2")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error", containsString("Internal Server Error")))
                .andExpect(jsonPath("$.message", containsString("GitHub API error")));
    }

    @Test
    void getUserRepositoryActivity_success() throws Exception {
        // Create test data
        Commit commit = Commit.builder()
                .sha("abc123")
                .message("Test commit")
                .author(Author.builder().login("testuser").name("Test User").email("test@example.com").build())
                .timestamp(LocalDateTime.parse("2023-01-01T12:00:00"))
                .htmlUrl("http://github.com/repo/commit/abc123")
                .build();

        Repository repository = Repository.builder()
                .name("test-repo")
                .description("A test repository")
                .url("https://github.com/octocat/test-repo")
                .defaultBranch("main")
                .recentCommits(Arrays.asList(commit))
                .build();

        RepositoryActivityResponse response = RepositoryActivityResponse.builder()
                .userOrOrg("octocat")
                .repositories(Arrays.asList(repository))
                .build();

        Mockito.when(githubApiService.fetchUserRepositoryActivity("octocat"))
                .thenReturn(response);

        mockMvc.perform(get("/api/repo-activity/octocat")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userOrOrg", is("octocat")))
                .andExpect(jsonPath("$.repositories", hasSize(1)))
                .andExpect(jsonPath("$.repositories[0].name", is("test-repo")))
                .andExpect(jsonPath("$.repositories[0].description", is("A test repository")))
                .andExpect(jsonPath("$.repositories[0].recentCommits", hasSize(1)))
                .andExpect(jsonPath("$.repositories[0].recentCommits[0].sha", is("abc123")));
    }

    @Test
    void getUserRepositoryActivity_emptyRepositories() throws Exception {
        RepositoryActivityResponse response = RepositoryActivityResponse.builder()
                .userOrOrg("emptyuser")
                .repositories(Collections.emptyList())
                .build();

        Mockito.when(githubApiService.fetchUserRepositoryActivity("emptyuser"))
                .thenReturn(response);

        mockMvc.perform(get("/api/repo-activity/emptyuser")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userOrOrg", is("emptyuser")))
                .andExpect(jsonPath("$.repositories", hasSize(0)));
    }
}
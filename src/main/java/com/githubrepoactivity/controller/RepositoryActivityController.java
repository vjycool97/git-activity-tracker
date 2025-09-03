package com.githubrepoactivity.controller;

import com.githubrepoactivity.model.Commit;
import com.githubrepoactivity.model.Repository;
import com.githubrepoactivity.model.RepositoryActivityResponse;
import com.githubrepoactivity.service.GithubApiService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/repo-activity")
public class RepositoryActivityController {

    private final GithubApiService githubApiService;

    @Autowired
    public RepositoryActivityController(GithubApiService githubApiService) {
        this.githubApiService = githubApiService;
    }

    /**
     * Get complete user repository activity including all repositories and their 20 most recent commits.
     *
     */
    @GetMapping("/{userOrOrg}")
    public ResponseEntity<RepositoryActivityResponse> getUserRepositoryActivity(
            @PathVariable @NotBlank String userOrOrg) {
        RepositoryActivityResponse response = githubApiService.fetchUserRepositoryActivity(userOrOrg);
        return ResponseEntity.ok(response);
    }

    /**
     * Get commits by username in a repository, with pagination.
     */
    @GetMapping("/{owner}/{repo}/commits")
    public ResponseEntity<List<Commit>> getCommitsByAuthorWithPagination(
            @PathVariable @NotBlank String owner,
            @PathVariable @NotBlank String repo,
            @RequestParam @NotBlank String author,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "30") int perPage
    ) {
        List<Commit> commits = githubApiService.fetchCommitsByAuthorWithPagination(owner, repo, author, page, perPage);
        return ResponseEntity.ok(commits);
    }

    /**
     * Get all public repositories for a user or organization.
     */
    @GetMapping("/{userOrOrg}/repositories")
    public ResponseEntity<List<Repository>> getUserRepositories(@PathVariable @NotBlank String userOrOrg) {
        List<Repository> repositories = githubApiService.fetchUserRepositories(userOrOrg);
        return ResponseEntity.ok(repositories);
    }
}
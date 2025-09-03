package com.githubrepoactivity.mapper;

import com.githubrepoactivity.dto.*;
import com.githubrepoactivity.model.*;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.stream.Collectors;

public class GitHubDtoToModelMapper {
    public static Author toAuthor(GitHubAuthorDTO dto) {
        if (dto == null) return null;
        return Author.builder()
                .login(dto.getLogin())
                .name(dto.getName())
                .email(dto.getEmail())
                .build();
    }

    public static Commit toCommit(GitHubCommitDTO dto) {
        if (dto == null || dto.getCommit() == null) return null;
        LocalDateTime commitTime = null;
        String timestamp = null;
        if (dto.getCommit().getAuthor() != null) {
            timestamp = dto.getCommit().getAuthor().getDate();
        }
        if (timestamp != null) {
            try {
                commitTime = ZonedDateTime.parse(timestamp).toLocalDateTime();
            } catch (DateTimeParseException e) {
                // fallback or leave as null
            }
        }
        return Commit.builder()
                .sha(dto.getSha())
                .message(dto.getCommit().getMessage())
                .author(toAuthor(dto.getCommit().getAuthor()))
                .timestamp(commitTime)
                .htmlUrl(dto.getHtml_url())
                .build();
    }

    public static Repository toRepository(GitHubRepositoryDTO dto, List<Commit> recentCommits) {
        if (dto == null) return null;
        
        LocalDateTime createdAt = null;
        LocalDateTime updatedAt = null;
        
        if (dto.getCreated_at() != null) {
            try {
                createdAt = ZonedDateTime.parse(dto.getCreated_at()).toLocalDateTime();
            } catch (DateTimeParseException e) {
                // fallback or leave as null
            }
        }
        
        if (dto.getUpdated_at() != null) {
            try {
                updatedAt = ZonedDateTime.parse(dto.getUpdated_at()).toLocalDateTime();
            } catch (DateTimeParseException e) {
                // fallback or leave as null
            }
        }
        
        return Repository.builder()
                .name(dto.getName())
                .description(dto.getDescription())
                .url(dto.getHtml_url())
                .defaultBranch(dto.getDefault_branch())
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .totalCommits(null) // Will be set by the service layer when available
                .recentCommits(recentCommits)
                .build();
    }

    public static Repository toRepository(GitHubRepositoryDTO dto, List<Commit> recentCommits, Integer totalCommits) {
        Repository repository = toRepository(dto, recentCommits);
        if (repository != null) {
            repository.setTotalCommits(totalCommits);
        }
        return repository;
    }

    public static RepositoryActivityResponse toRepositoryActivityResponse(String userOrOrg, List<Repository> repositories) {
        return RepositoryActivityResponse.builder()
                .userOrOrg(userOrOrg)
                .repositories(repositories)
                .totalRepositories(repositories != null ? repositories.size() : 0)
                .fetchedAt(LocalDateTime.now())
                .build();
    }
}
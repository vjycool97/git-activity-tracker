package com.githubrepoactivity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class GitHubRepositoryDTO {
    @JsonProperty("name")
    private String name;

    @JsonProperty("description")
    private String description;

    @JsonProperty("html_url")
    private String html_url;

    @JsonProperty("default_branch")
    private String default_branch;

    @JsonProperty("created_at")
    private String created_at;

    @JsonProperty("updated_at")
    private String updated_at;

    @JsonProperty("size")
    private Integer size; // Repository size in KB

    @JsonProperty("stargazers_count")
    private Integer stargazers_count;

    @JsonProperty("watchers_count")
    private Integer watchers_count;

    @JsonProperty("forks_count")
    private Integer forks_count;

    @JsonProperty("open_issues_count")
    private Integer open_issues_count;
}
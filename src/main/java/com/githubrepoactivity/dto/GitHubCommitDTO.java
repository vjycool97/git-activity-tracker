package com.githubrepoactivity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class GitHubCommitDTO {
    @JsonProperty("sha")
    private String sha;

    @JsonProperty("commit")
    private GitHubCommitDetailsDTO commit;

    @JsonProperty("html_url")
    private String html_url;
}
package com.githubrepoactivity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class GitHubCommitDetailsDTO {
    @JsonProperty("message")
    private String message;

    @JsonProperty("author")
    private GitHubAuthorDTO author;
}
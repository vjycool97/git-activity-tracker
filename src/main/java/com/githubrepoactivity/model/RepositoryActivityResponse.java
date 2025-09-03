package com.githubrepoactivity.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RepositoryActivityResponse implements Serializable {
    @NotBlank
    @JsonProperty("userOrOrg")
    private String userOrOrg;

    @NotNull
    @JsonProperty("repositories")
    private List<Repository> repositories;

    @PositiveOrZero
    @JsonProperty("totalRepositories")
    private Integer totalRepositories;

    @NotNull
    @JsonProperty("fetchedAt")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fetchedAt;
}
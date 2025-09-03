package com.githubrepoactivity.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Commit implements Serializable {
    @NotBlank
    @JsonProperty("sha")
    private String sha;

    @NotBlank
    @JsonProperty("message")
    private String message;

    @NotNull
    @JsonProperty("author")
    private Author author;

    @NotNull
    @JsonProperty("timestamp")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime timestamp;

    @JsonProperty("htmlUrl")
    private String htmlUrl;
}
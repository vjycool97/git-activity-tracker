package com.githubrepoactivity.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Author implements Serializable {
    @NotBlank
    @JsonProperty("login")
    private String login;

    @NotBlank
    @JsonProperty("name")
    private String name;

    @Email
    @JsonProperty("email")
    private String email;
}
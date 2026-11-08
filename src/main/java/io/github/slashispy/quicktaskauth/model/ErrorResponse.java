package io.github.slashispy.quicktaskauth.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** OAuth2-style error body. */
public record ErrorResponse(
        @JsonProperty("error") String error,
        @JsonProperty("error_description") String description) {
}

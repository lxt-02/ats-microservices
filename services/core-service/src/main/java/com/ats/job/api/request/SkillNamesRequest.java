package com.ats.job.api.request;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Replaces all alternative names of a skill. */
public record SkillNamesRequest(@NotNull(message = "This field is required.") List<String> names) {
}

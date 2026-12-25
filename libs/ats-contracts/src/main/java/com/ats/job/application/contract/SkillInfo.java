package com.ats.job.application.contract;

import java.util.List;

/** {@code alternativeNames}: other spellings kept by an admin, e.g. ReactJS for React. */
public record SkillInfo(Long id, String name, String category, List<String> alternativeNames) {
}

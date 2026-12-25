package com.ats.privacy.application.contract;

import java.util.Map;

/** Part of an export: {@code data} becomes a section of the JSON document, {@code files} are added by name. */
public record PersonalData(String section, Object data, Map<String, byte[]> files) {
}

package com.ats.job.application.command;

/** {@code expectedVersion}: the version the user was editing; null skips the check. */
public record UpdateJobCommand(Long id, Integer expectedVersion, JobFormCommand form) {
}

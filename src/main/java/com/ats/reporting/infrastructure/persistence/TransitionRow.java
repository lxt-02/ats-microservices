package com.ats.reporting.infrastructure.persistence;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
public class TransitionRow {

    private Long applicationId;
    private String toStatus;
    private Instant movedAt;
}

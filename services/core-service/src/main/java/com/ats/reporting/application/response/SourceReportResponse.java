package com.ats.reporting.application.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * UC-03.6 Sourcing UTM metrics: conversion funnel per source / medium / campaign. Costs are known per source only, so
 * {@code cost} and {@code costPerHire} are null for the other two.
 */
public record SourceReportResponse(String groupBy, List<Row> rows) {

    public record Row(String source, long applications, long cvPassed, long interviewed, long offered, long hired,
                      BigDecimal cvPassRate, BigDecimal hireRate, BigDecimal cost, BigDecimal costPerHire) {
    }
}

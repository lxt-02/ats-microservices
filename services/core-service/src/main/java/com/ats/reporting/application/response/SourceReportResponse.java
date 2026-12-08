package com.ats.reporting.application.response;

import java.math.BigDecimal;
import java.util.List;

/** UC-03.6 Sourcing UTM metrics: conversion funnel per source / medium / campaign. */
public record SourceReportResponse(String groupBy, List<Row> rows) {

    public record Row(String source, long applications, long cvPassed, long interviewed, long offered, long hired,
                      BigDecimal cvPassRate, BigDecimal hireRate) {
    }
}

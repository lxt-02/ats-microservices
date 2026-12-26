package com.ats.reporting.application.port.out;

import com.ats.reporting.application.response.PipelineReportResponse;
import com.ats.reporting.application.response.SourceReportResponse;

/** Writes a report file for the HR Director (non-UI function 18). */
public interface ReportExporter {

    byte[] xlsx(PipelineReportResponse pipeline, SourceReportResponse sources);

    byte[] pdf(PipelineReportResponse pipeline, SourceReportResponse sources);

    byte[] csv(PipelineReportResponse pipeline, SourceReportResponse sources);
}

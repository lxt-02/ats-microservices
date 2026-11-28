package com.ats.reporting.application.port.out;

import com.ats.reporting.application.query.ReportFilter;
import com.ats.reporting.domain.valueobject.ApplicationFact;

import java.util.List;

public interface ReportingReadQuery {

    /** Applications matching the filter, with the pipeline states each one has reached. */
    List<ApplicationFact> facts(ReportFilter filter);
}

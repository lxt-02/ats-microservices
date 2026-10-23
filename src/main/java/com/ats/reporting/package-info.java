/**
 * Dashboard analytics (UC-03.5, UC-03.6, non-UI functions 16-18): pipeline funnel and conversion rates, team
 * assignment distribution, UTM source effectiveness, CSV / Excel export. Read-only: it queries the applications,
 * stage transitions and jobs tables (a reporting read model) and owns no table.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Reporting")
package com.ats.reporting;

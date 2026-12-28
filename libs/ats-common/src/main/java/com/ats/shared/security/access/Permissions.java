package com.ats.shared.security.access;

/**
 * Permission codes, the same as in the table {@code permissions} of identity-service. Which role holds which permission is
 * data ({@code role_permissions}); a new code needs a migration there.
 */
public final class Permissions {

    // Core service: jobs
    public static final String JOB_VIEW = "JOB_VIEW";
    public static final String JOB_MANAGE = "JOB_MANAGE";
    public static final String JOB_APPROVE = "JOB_APPROVE";
    public static final String SKILL_VIEW = "SKILL_VIEW";
    public static final String SKILL_MANAGE = "SKILL_MANAGE";
    public static final String MATCHING_VIEW = "MATCHING_VIEW";
    public static final String JOB_INVITATION_SEND = "JOB_INVITATION_SEND";

    // Core service: candidates and applications
    public static final String CANDIDATE_SEARCH = "CANDIDATE_SEARCH";
    public static final String CANDIDATE_VIEW = "CANDIDATE_VIEW";
    public static final String CANDIDATE_MANAGE = "CANDIDATE_MANAGE";
    public static final String APPLICATION_VIEW = "APPLICATION_VIEW";
    public static final String APPLICATION_NOTE_ADD = "APPLICATION_NOTE_ADD";
    public static final String APPLICATION_MANAGE = "APPLICATION_MANAGE";
    public static final String APPLICATION_HM_DECIDE = "APPLICATION_HM_DECIDE";
    public static final String MY_APPLICATION_VIEW = "MY_APPLICATION_VIEW";
    public static final String PIPELINE_VIEW = "PIPELINE_VIEW";
    public static final String PIPELINE_CONFIGURE = "PIPELINE_CONFIGURE";
    public static final String OVERDUE_APPLICATION_VIEW = "OVERDUE_APPLICATION_VIEW";
    public static final String STAGE_TIME_LIMIT_MANAGE = "STAGE_TIME_LIMIT_MANAGE";

    // Core service: interviews
    public static final String INTERVIEW_VIEW = "INTERVIEW_VIEW";
    public static final String INTERVIEW_MANAGE = "INTERVIEW_MANAGE";
    public static final String INTERVIEW_TEMPLATE_VIEW = "INTERVIEW_TEMPLATE_VIEW";
    public static final String INTERVIEW_TEMPLATE_MANAGE = "INTERVIEW_TEMPLATE_MANAGE";

    // Core service: offers
    public static final String OFFER_VIEW = "OFFER_VIEW";
    public static final String OFFER_MANAGE = "OFFER_MANAGE";
    public static final String OFFER_APPROVE = "OFFER_APPROVE";
    public static final String OFFER_POLICY_MANAGE = "OFFER_POLICY_MANAGE";

    // Core service: reports and administration
    public static final String REPORT_VIEW = "REPORT_VIEW";
    public static final String RECRUITMENT_COST_MANAGE = "RECRUITMENT_COST_MANAGE";
    public static final String AUDIT_LOG_VIEW = "AUDIT_LOG_VIEW";
    public static final String FAILED_EVENT_MANAGE = "FAILED_EVENT_MANAGE";
    public static final String PRIVACY_MANAGE = "PRIVACY_MANAGE";

    // Identity service
    public static final String USER_LIST = "USER_LIST";
    public static final String USER_VIEW = "USER_VIEW";
    public static final String USER_MANAGE = "USER_MANAGE";
    public static final String DEPARTMENT_VIEW = "DEPARTMENT_VIEW";
    public static final String DEPARTMENT_MANAGE = "DEPARTMENT_MANAGE";
    public static final String SSO_CONFIGURATION_MANAGE = "SSO_CONFIGURATION_MANAGE";
    public static final String EMAIL_VERIFICATION_RESEND = "EMAIL_VERIFICATION_RESEND";

    // Notification service
    public static final String NOTIFICATION_VIEW = "NOTIFICATION_VIEW";
    public static final String CANDIDATE_EMAIL_SEND = "CANDIDATE_EMAIL_SEND";
    public static final String EMAIL_LOG_VIEW = "EMAIL_LOG_VIEW";
    public static final String EMAIL_LOG_MANAGE = "EMAIL_LOG_MANAGE";
    public static final String EMAIL_TEMPLATE_VIEW = "EMAIL_TEMPLATE_VIEW";
    public static final String EMAIL_TEMPLATE_MANAGE = "EMAIL_TEMPLATE_MANAGE";

    private Permissions() {
    }
}

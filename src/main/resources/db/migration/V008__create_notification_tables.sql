-- Notification module: email templates (UC-04.4), email audit log with retries (BRULE-07, BRULE-15) and
-- one-time tokens of actionable emails to hiring managers (UC-03.1).

CREATE TABLE email_templates (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    template_type VARCHAR(50) NOT NULL,
    template_name VARCHAR(255) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    body_html TEXT NOT NULL,
    version INTEGER NOT NULL DEFAULT 1,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),

    CONSTRAINT uq_email_templates_type UNIQUE (template_type)
);

-- Kept at least 12 months (BRULE-07). Bodies of emails with one-time links are stored with the links removed.
CREATE TABLE email_logs (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email_type VARCHAR(50) NOT NULL,
    template_version INTEGER NOT NULL,
    recipient VARCHAR(255),
    subject VARCHAR(500),
    body_html TEXT,
    application_id BIGINT,
    interview_id BIGINT,
    attachments VARCHAR(500),
    status VARCHAR(20) NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error VARCHAR(1000),
    next_attempt_at TIMESTAMPTZ,
    sent_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),

    CONSTRAINT fk_email_logs_application FOREIGN KEY (application_id) REFERENCES applications (id),
    CONSTRAINT fk_email_logs_interview FOREIGN KEY (interview_id) REFERENCES interviews (id)
);

CREATE INDEX idx_email_logs_due ON email_logs (status, next_attempt_at);
CREATE INDEX idx_email_logs_application ON email_logs (application_id, email_type);
CREATE INDEX idx_email_logs_created_at ON email_logs (created_at);

CREATE TABLE actionable_email_tokens (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    token_hash VARCHAR(64) NOT NULL,
    application_id BIGINT NOT NULL,
    hiring_manager_id BIGINT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    decision VARCHAR(20),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_actionable_email_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_actionable_tokens_application FOREIGN KEY (application_id) REFERENCES applications (id),
    CONSTRAINT fk_actionable_tokens_manager FOREIGN KEY (hiring_manager_id) REFERENCES users (id)
);

-- Default templates; admins edit them in System Settings (UC-04.4)

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('AUTO_REPLY', 'Application auto-reply',
        '✓ Application Received – {{jobTitle}} at {{companyName}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{candidateName}},</p><p>Thank you for your interest in the <b>{{jobTitle}}</b> position at {{companyName}}. We have received your application and our team is currently reviewing it.</p><table style="width:100%;border-collapse:collapse;background:#f9fafb;border-radius:8px;margin:16px 0"><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Position</td><td style="padding:8px 12px;font-weight:bold">{{jobTitle}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Department</td><td style="padding:8px 12px;font-weight:bold">{{departmentName}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Application ID</td><td style="padding:8px 12px;font-weight:bold">{{applicationCode}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Submitted</td><td style="padding:8px 12px;font-weight:bold">{{submittedAt}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Status</td><td style="padding:8px 12px;font-weight:bold"><span style="background:#fef3c7;color:#b45309;padding:2px 8px;border-radius:10px">Under Review</span></td></tr></table><p><b>Next steps</b></p><ol><li>Our recruiting team will review your application</li><li>You will receive an update within 5-7 business days</li><li>If shortlisted, we will contact you for the next steps</li></ol><p style="text-align:center"><a href="{{trackUrl}}" style="display:inline-block;background:#4f46e5;color:#ffffff;padding:12px 20px;border-radius:6px;text-decoration:none;font-weight:bold;margin:4px 8px 4px 0">Track Your Application</a></p><p>We appreciate your interest in joining {{companyName}}.<br>Best regards,<br>{{companyName}} Recruitment Team</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team. Please do not share the links in this email.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('INTERVIEW_INVITATION', 'Interview invitation (candidate)',
        '{{updatePrefix}}Interview Invitation – {{jobTitle}} at {{companyName}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{candidateName}},</p><p><i>{{updateNotice}}</i></p><p>We are pleased to invite you to the <b>{{roundName}}</b> for the <b>{{jobTitle}}</b> position (application {{applicationCode}}).</p><table style="width:100%;border-collapse:collapse;background:#f9fafb;border-radius:8px;margin:16px 0"><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Round</td><td style="padding:8px 12px;font-weight:bold">{{roundName}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Date</td><td style="padding:8px 12px;font-weight:bold">{{interviewDate}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Time</td><td style="padding:8px 12px;font-weight:bold">{{interviewTime}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Duration</td><td style="padding:8px 12px;font-weight:bold">{{duration}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Location / link</td><td style="padding:8px 12px;font-weight:bold">{{location}}</td></tr></table><p>Please reply to this email to confirm your attendance, or let us know if you need another time.</p><p>Best regards,<br>{{companyName}} Recruitment Team</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team. Please do not share the links in this email.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('INTERVIEWER_INVITATION', 'Interview request (technical interviewer)',
        '{{updatePrefix}}Interview request: {{candidateName}} – {{jobTitle}} ({{interviewDate}})',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{interviewerName}},</p><p><i>{{updateNotice}}</i></p><p>Please interview <b>{{candidateName}}</b> ({{candidateEmail}}) for the <b>{{jobTitle}}</b> position.</p><table style="width:100%;border-collapse:collapse;background:#f9fafb;border-radius:8px;margin:16px 0"><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Round</td><td style="padding:8px 12px;font-weight:bold">{{roundName}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Date</td><td style="padding:8px 12px;font-weight:bold">{{interviewDate}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Time</td><td style="padding:8px 12px;font-weight:bold">{{interviewTime}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Duration</td><td style="padding:8px 12px;font-weight:bold">{{duration}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Location / link</td><td style="padding:8px 12px;font-weight:bold">{{location}}</td></tr></table><p>The candidate''s CV and the standard Interview Notes template are attached.</p><p>After the interview, please fill in the template — Interviewer Name, Interview Date, Result (Pass/Fail), Evaluation Score (1-10) and Comments — without changing its layout, and reply to this email with the completed file. Reference: <b>{{applicationCode}}</b>.</p><p>Thank you,<br>{{companyName}} Recruitment Team</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team. Please do not share the links in this email.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('HM_INTERVIEW_INVITATION', 'Interview invitation (hiring manager)',
        '{{updatePrefix}}Hiring Manager Interview: {{candidateName}} – {{jobTitle}} ({{interviewDate}})',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{hiringManagerName}},</p><p><i>{{updateNotice}}</i></p><p><b>{{candidateName}}</b> passed the Technical Interview for <b>{{jobTitle}}</b>. Your interview is scheduled as follows:</p><table style="width:100%;border-collapse:collapse;background:#f9fafb;border-radius:8px;margin:16px 0"><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Round</td><td style="padding:8px 12px;font-weight:bold">{{roundName}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Date</td><td style="padding:8px 12px;font-weight:bold">{{interviewDate}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Time</td><td style="padding:8px 12px;font-weight:bold">{{interviewTime}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Duration</td><td style="padding:8px 12px;font-weight:bold">{{duration}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Location / link</td><td style="padding:8px 12px;font-weight:bold">{{location}}</td></tr></table><table style="width:100%;border-collapse:collapse;background:#f9fafb;border-radius:8px;margin:16px 0"><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Skills</td><td style="padding:8px 12px;font-weight:bold">{{candidateSkills}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Application</td><td style="padding:8px 12px;font-weight:bold">{{applicationCode}}</td></tr></table><p>The CV is attached. After the interview, approve the candidate and choose the team, or reject them, in the portal:</p><p><a href="{{portalUrl}}" style="display:inline-block;background:#4f46e5;color:#ffffff;padding:12px 20px;border-radius:6px;text-decoration:none;font-weight:bold;margin:4px 8px 4px 0">Open candidate profile</a></p><p>{{companyName}} Recruitment Team</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team. Please do not share the links in this email.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('INTERVIEW_CANCELLED', 'Interview cancelled',
        'Interview cancelled – {{jobTitle}} ({{interviewDate}})',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{recipientName}},</p><p>The {{roundName}} for the <b>{{jobTitle}}</b> position with {{candidateName}}, planned on {{interviewDate}} at {{interviewTime}}, has been cancelled.</p><p>Reason: {{reason}}</p><p>We apologise for any inconvenience.<br>{{companyName}} Recruitment Team</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team. Please do not share the links in this email.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('INTERVIEW_RESULT_PASS', 'Interview result: pass',
        'Interview Result – {{jobTitle}} at {{companyName}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{candidateName}},</p><p>Congratulations! You have <b>passed</b> the {{roundName}} for the <b>{{jobTitle}}</b> position.</p><p><b>Next step:</b> an interview with the Hiring Manager (Round 3). We will contact you shortly with the date and time.</p><p>Best regards,<br>{{companyName}} Recruitment Team</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team. Please do not share the links in this email.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('INTERVIEW_RESULT_FAIL', 'Interview result: not passed',
        'Interview Result – {{jobTitle}} at {{companyName}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{candidateName}},</p><p>Thank you for taking part in the {{roundName}} for the <b>{{jobTitle}}</b> position. After careful consideration, we will not be moving forward with your application at this time.</p><p>We appreciate the time you invested and encourage you to apply for future openings at {{companyName}}.</p><p>Best regards,<br>{{companyName}} Recruitment Team</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team. Please do not share the links in this email.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('REJECTION', 'Rejection letter',
        'Update on your application – {{jobTitle}} at {{companyName}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{candidateName}},</p><p>Thank you for your interest in the <b>{{jobTitle}}</b> position at {{companyName}} and for the time you spent on your application ({{applicationCode}}).</p><p>After careful review, we have decided not to move forward with your application for this role. This decision applies to this position only; we will keep your profile and may contact you about other opportunities.</p><p>We wish you every success in your job search.<br>Best regards,<br>{{companyName}} Recruitment Team</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team. Please do not share the links in this email.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('PROGRESSION', 'Application progress update',
        'Update on your application – {{jobTitle}} at {{companyName}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{candidateName}},</p><p>Good news: your application for <b>{{jobTitle}}</b> ({{applicationCode}}) is moving forward.</p><table style="width:100%;border-collapse:collapse;background:#f9fafb;border-radius:8px;margin:16px 0"><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Current stage</td><td style="padding:8px 12px;font-weight:bold">{{stageName}}</td></tr></table><p>{{message}}</p><p>We will be in touch about the next steps.<br>Best regards,<br>{{companyName}} Recruitment Team</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team. Please do not share the links in this email.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('HM_PROFILE_SHARE', 'Candidate profile for the hiring manager (actionable)',
        'Candidate for review: {{candidateName}} – {{jobTitle}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{hiringManagerName}},</p><p>Please review this candidate for <b>{{jobTitle}}</b>.</p><p>{{message}}</p><table style="width:100%;border-collapse:collapse;background:#f9fafb;border-radius:8px;margin:16px 0"><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Candidate</td><td style="padding:8px 12px;font-weight:bold">{{candidateName}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Email</td><td style="padding:8px 12px;font-weight:bold">{{candidateEmail}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Phone</td><td style="padding:8px 12px;font-weight:bold">{{candidatePhone}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Skills</td><td style="padding:8px 12px;font-weight:bold">{{candidateSkills}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Experience</td><td style="padding:8px 12px;font-weight:bold">{{candidateExperience}}</td></tr><tr><td style="padding:8px 12px;color:#6b7280;width:140px">Application</td><td style="padding:8px 12px;font-weight:bold">{{applicationCode}}</td></tr></table><p><a href="{{approveUrl}}" style="display:inline-block;background:#059669;color:#ffffff;padding:12px 20px;border-radius:6px;text-decoration:none;font-weight:bold;margin:4px 8px 4px 0">Approve for Interview</a><a href="{{rejectUrl}}" style="display:inline-block;background:#dc2626;color:#ffffff;padding:12px 20px;border-radius:6px;text-decoration:none;font-weight:bold;margin:4px 8px 4px 0">Reject</a></p><p>These links can be used once and expire on {{expiresAt}}. A comment is required to reject.</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team. Please do not share the links in this email.</div></div>',
        'system', 'system');

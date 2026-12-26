-- Emails of Phase 3, notifications in the portal (entity 17), and the event that asked for an email: with it an email can
-- be prepared anew when it is sent again.

ALTER TABLE email_logs ADD COLUMN event_id VARCHAR(36);

CREATE TABLE user_notifications (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL,
    notification_type VARCHAR(50) NOT NULL,
    title VARCHAR(255) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    link VARCHAR(255),
    application_id BIGINT,
    created_at TIMESTAMPTZ NOT NULL,
    read_at TIMESTAMPTZ
);

CREATE INDEX idx_user_notifications_user ON user_notifications (user_id, created_at);
CREATE INDEX idx_user_notifications_application ON user_notifications (application_id);

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('OFFER', 'Offer to the candidate',
        'Your offer for {{jobTitle}} at {{companyName}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{candidateName}},</p><p>We are pleased to offer you the position of <strong>{{jobTitle}}</strong> at {{companyName}}.</p><p>Team: {{teamName}}<br>Base salary: {{baseSalary}}<br>Start date: {{startDate}}</p><p style="white-space:pre-line">{{candidateNotes}}</p><p>Please read the offer and give us your answer by <strong>{{expiresAt}} (GMT+7)</strong>.</p><p style="text-align:center"><a href="{{offerUrl}}" style="display:inline-block;background:#4f46e5;color:#ffffff;padding:12px 20px;border-radius:6px;text-decoration:none;font-weight:bold;margin:4px 8px 4px 0">View Offer</a></p><p>The link is personal. Please do not forward this email.</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('OFFER_CLOSED', 'Offer closed (candidate)',
        'Update on your offer for {{jobTitle}} at {{companyName}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{candidateName}},</p><p>{{message}}</p><p>Best regards,<br>{{companyName}} Recruitment Team</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('OFFER_APPROVAL', 'Offer approval request',
        '{{reminderPrefix}}Offer approval: {{candidateName}} for {{jobTitle}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{approverName}},</p><p>An offer is waiting for your decision.</p><p>Candidate: {{candidateName}}<br>Position: {{jobTitle}}<br>Team: {{teamName}}<br>Base salary: {{baseSalary}}<br>Salary range of the job: {{jobSalary}}<br>Start date: {{startDate}}</p><p>Why your approval is needed: {{reason}}</p><p style="white-space:pre-line">{{internalNotes}}</p><p style="text-align:center"><a href="{{reviewUrl}}" style="display:inline-block;background:#4f46e5;color:#ffffff;padding:12px 20px;border-radius:6px;text-decoration:none;font-weight:bold;margin:4px 8px 4px 0">Review Offer</a></p><p>The link is personal. Please do not forward this email.</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('INTERVIEW_BOOKING', 'Interview booking invitation',
        'Choose your interview time: {{jobTitle}} at {{companyName}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{candidateName}},</p><p>We would like to invite you to the {{roundName}} for <strong>{{jobTitle}}</strong>. Please choose the time that suits you best.</p><p style="text-align:center"><a href="{{bookingUrl}}" style="display:inline-block;background:#4f46e5;color:#ffffff;padding:12px 20px;border-radius:6px;text-decoration:none;font-weight:bold;margin:4px 8px 4px 0">Choose a Time</a></p><p>The link works until {{expiresAt}} (GMT+7). If none of the times suits you, you can tell us on the same page.</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('INTERVIEW_REMINDER', 'Interview reminder',
        'Reminder: {{roundName}} for {{jobTitle}} in {{startsIn}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{recipientName}},</p><p>This is a reminder of the {{roundName}} for <strong>{{jobTitle}}</strong> with {{candidateName}}.</p><p>Date: {{interviewDate}}<br>Time: {{interviewTime}}<br>Duration: {{duration}}<br>Location: {{location}}</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('JOB_INVITATION', 'Invitation to apply (past candidate)',
        '{{jobTitle}}: a new opportunity at {{companyName}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{candidateName}},</p><p>You applied to {{companyName}} before, and we think that our open position <strong>{{jobTitle}}</strong> may suit you.</p><p style="text-align:center"><a href="{{jobUrl}}" style="display:inline-block;background:#4f46e5;color:#ffffff;padding:12px 20px;border-radius:6px;text-decoration:none;font-weight:bold;margin:4px 8px 4px 0">View Job</a></p><p>If you are interested, you can apply on our Career Site.</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('PRIVACY_LINK', 'Personal data link',
        'Your personal data at {{companyName}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Hello,</p><p>You asked to see the personal data that {{companyName}} keeps about you. On this page you can view it, download it, change your consent or ask us to remove it.</p><p style="text-align:center"><a href="{{dataUrl}}" style="display:inline-block;background:#4f46e5;color:#ffffff;padding:12px 20px;border-radius:6px;text-decoration:none;font-weight:bold;margin:4px 8px 4px 0">Open My Personal Data</a></p><p>The link works until {{expiresAt}} (GMT+7). If you did not ask for it, you can ignore this email.</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('PRIVACY_ANSWER', 'Answer to an erasure request',
        'Your request about your personal data',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Hello,</p><p>{{message}}</p><p>{{companyName}}</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('STAFF_NOTICE', 'Notice to staff',
        '{{title}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{recipientName}},</p><p>{{message}}</p><p style="text-align:center"><a href="{{openUrl}}" style="display:inline-block;background:#4f46e5;color:#ffffff;padding:12px 20px;border-radius:6px;text-decoration:none;font-weight:bold;margin:4px 8px 4px 0">Open in ATS</a></p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team.</div></div>',
        'system', 'system');

-- MSG-EMAIL-003, unless an admin has changed the template
UPDATE email_templates SET subject = 'Application Update – {{jobTitle}} at {{companyName}}'
 WHERE template_type = 'REJECTION' AND version = 1;

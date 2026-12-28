-- Career Site "Get Notified When Jobs Open"
INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('JOB_ALERT_CONFIRMATION', 'Job alert: confirm the email address',
        'Please confirm your job alert at {{companyName}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Hello,</p><p>You asked us to tell you when a job opens for: <strong>{{criteria}}</strong>.</p><p style="text-align:center"><a href="{{confirmUrl}}" style="display:inline-block;background:#4f46e5;color:#ffffff;padding:12px 20px;border-radius:6px;text-decoration:none;font-weight:bold;margin:4px 8px 4px 0">Confirm</a></p><p>If this was not you, please ignore this email. The request is deleted after 48 hours.</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('JOB_ALERT', 'Job alert: new jobs',
        'New jobs at {{companyName}}',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Hello,</p><p>New jobs are open for your job alert ({{criteria}}):</p><p style="white-space:pre-line">{{jobList}}</p><p style="font-size:12px"><a href="{{manageUrl}}">View or stop this job alert</a></p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team.</div></div>',
        'system', 'system');

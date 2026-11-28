-- Notification templates for candidate accounts: password reset (UC-01.10) and email verification (UC-01.7).

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('PASSWORD_RESET', 'Password reset link',
        'Reset your {{companyName}} Careers password',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{candidateName}},</p><p>We received a request to reset the password of your {{companyName}} Careers account.</p><p style="text-align:center"><a href="{{resetUrl}}" style="display:inline-block;background:#4f46e5;color:#ffffff;padding:12px 20px;border-radius:6px;text-decoration:none;font-weight:bold;margin:4px 8px 4px 0">Reset Password</a></p><p>This link can be used once and expires on {{expiresAt}}. If you did not ask for it, you can ignore this email; your password stays the same.</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team. Please do not share the links in this email.</div></div>',
        'system', 'system');

INSERT INTO email_templates (template_type, template_name, subject, body_html, created_by, updated_by)
VALUES ('EMAIL_VERIFICATION', 'Email verification link',
        'Verify your email – {{companyName}} Careers',
        '<div style="max-width:600px;margin:0 auto;font-family:Arial,Helvetica,sans-serif;color:#1f2937;line-height:1.5"><div style="background:linear-gradient(90deg,#4338ca,#6d28d9);color:#ffffff;padding:20px 24px;font-size:20px;font-weight:bold">{{companyName}}</div><div style="padding:24px"><p>Dear {{candidateName}},</p><p>Welcome to {{companyName}} Careers! Please confirm that this is your email address so you can follow your applications.</p><p style="text-align:center"><a href="{{verifyUrl}}" style="display:inline-block;background:#059669;color:#ffffff;padding:12px 20px;border-radius:6px;text-decoration:none;font-weight:bold;margin:4px 8px 4px 0">Verify Email</a></p><p>The link expires on {{expiresAt}}.</p></div><div style="padding:16px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb">This is an automated message from the {{companyName}} recruitment team. Please do not share the links in this email.</div></div>',
        'system', 'system');

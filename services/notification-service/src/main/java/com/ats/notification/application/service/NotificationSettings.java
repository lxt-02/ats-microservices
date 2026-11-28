package com.ats.notification.application.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** {@code ats.notification.*}: sender, links used in emails and switches. */
@Component
@ConfigurationProperties(prefix = "ats.notification")
public class NotificationSettings {

    /** false: emails are rendered and logged as SKIPPED but not sent (no SMTP server). */
    private boolean enabled = false;
    private String companyName = "ATS";
    private String fromAddress = "careers@ats.local";
    private String fromName;
    /** Public Career Site, e.g. https://careers.example.com (track links: /applications/{id}). */
    private String careerSiteUrl = "http://localhost:3000";
    /** Internal portal, e.g. https://ats.example.com (HM actionable links: /hm-actions/{token}). */
    private String portalUrl = "http://localhost:3000";
    /** UC-01.5: send the rejection letter as soon as an application is rejected. */
    private boolean autoRejectionLetter = true;
    private Duration actionLinkTtl = Duration.ofHours(48);

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getFromAddress() { return fromAddress; }
    public void setFromAddress(String fromAddress) { this.fromAddress = fromAddress; }
    public String getFromName() { return fromName == null || fromName.isBlank() ? companyName + " Careers" : fromName; }
    public void setFromName(String fromName) { this.fromName = fromName; }
    public String getCareerSiteUrl() { return trim(careerSiteUrl); }
    public void setCareerSiteUrl(String careerSiteUrl) { this.careerSiteUrl = careerSiteUrl; }
    public String getPortalUrl() { return trim(portalUrl); }
    public void setPortalUrl(String portalUrl) { this.portalUrl = portalUrl; }
    public boolean isAutoRejectionLetter() { return autoRejectionLetter; }
    public void setAutoRejectionLetter(boolean autoRejectionLetter) { this.autoRejectionLetter = autoRejectionLetter; }
    public Duration getActionLinkTtl() { return actionLinkTtl; }
    public void setActionLinkTtl(Duration actionLinkTtl) { this.actionLinkTtl = actionLinkTtl; }

    private static String trim(String url) {
        return url == null ? "" : url.replaceAll("/+$", "");
    }
}

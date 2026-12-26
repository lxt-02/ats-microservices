package com.ats.shared.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings {@code ats.files.*}.
 *
 * @param encryptionKey any long random text; files written with another key cannot be read
 * @param clamavHost    ClamAV server that scans uploads; blank: no scan
 */
@ConfigurationProperties("ats.files")
public record FileProtectionProperties(String encryptionKey, String clamavHost, int clamavPort) {

    public FileProtectionProperties {
        if (encryptionKey == null || encryptionKey.length() < 32) {
            throw new IllegalArgumentException("ats.files.encryption-key must have at least 32 characters");
        }
        clamavHost = clamavHost == null ? "" : clamavHost.trim();
        clamavPort = clamavPort == 0 ? 3310 : clamavPort;
    }
}

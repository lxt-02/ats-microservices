package com.ats.auth.infrastructure.persistence.record;

import com.ats.shared.persistence.SoftDeletableRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of table {@code sso_configurations}. {@code scopes} is a comma-separated list. */
@Getter
@Setter
@NoArgsConstructor
public class SsoConfigurationRecord extends SoftDeletableRecord {

    private String providerType;
    private String clientId;
    private String clientSecretRef;
    private String issuerUri;
    private String redirectUri;
    private String scopes;
    private boolean active;
}

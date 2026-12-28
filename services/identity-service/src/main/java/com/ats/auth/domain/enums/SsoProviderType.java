package com.ats.auth.domain.enums;

/** All speak OpenID Connect. Keycloak also signs in people of an LDAP or Active Directory (user federation). */
public enum SsoProviderType {
    KEYCLOAK,
    AZURE_AD,
    GOOGLE
}

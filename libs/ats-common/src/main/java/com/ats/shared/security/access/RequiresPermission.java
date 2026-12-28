package com.ats.shared.security.access;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Screen-level authorization of a controller class or method: the caller must hold this {@link Permissions permission},
 * otherwise 403. A method annotation replaces the class annotation. Data-level rules (e.g. "only the recruiter of this
 * job") stay in the use cases.
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresPermission {

    String value();
}

package com.ats.offer.application.contract;

import java.util.Optional;

/** The HR director has no account: an admin keeps the address in the offer approval policy (UC-04.7). */
public interface HrDirector {

    Optional<String> findEmail();
}

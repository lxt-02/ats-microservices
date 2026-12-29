package com.ats.shared.feign;

import com.ats.shared.exception.ResourceNotFoundException;

import java.util.Optional;
import java.util.function.Supplier;

/** Turns "404 or no content" of another service into an empty answer. */
public final class Found {

    private Found() {
    }

    public static <T> Optional<T> in(Supplier<T> call) {
        try {
            return Optional.ofNullable(call.get());
        } catch (ResourceNotFoundException ex) {
            return Optional.empty();
        }
    }
}

package com.gremlinkitchen.backend.model;

import java.util.Objects;

/**
 * Free-text craving of the moment (feature 008): an immutable value that is either absent or carries
 * non-blank, stripped text. The content is never sanitized: it is plain data, escaped only when
 * written into the prompt.
 *
 * <p>The length limit is counted in Unicode code points, like the contract's {@code maxLength}. A
 * composite emoji (e.g. a family, joined by zero-width joiners) therefore counts for several code
 * points, not for one visible character.
 */
public final class Craving {

    /** Maximum length in Unicode code points; equals {@code maxLength} of the contract's {@code craving}. */
    public static final int MAX_LENGTH = 200;

    private static final Craving NONE = new Craving(null);

    private final String text;

    private Craving(String text) {
        this.text = text;
    }

    /** Absent or blank raw values give {@link #none()}; any other value is stripped. */
    public static Craving of(String raw) {
        if (raw == null || raw.isBlank()) {
            return NONE;
        }
        return new Craving(raw.strip());
    }

    public static Craving none() {
        return NONE;
    }

    /** True when the raw value (not stripped) exceeds {@link #MAX_LENGTH} code points. */
    public static boolean isTooLong(String raw) {
        return raw != null && raw.codePointCount(0, raw.length()) > MAX_LENGTH;
    }

    public boolean isPresent() {
        return text != null;
    }

    /** The stripped text; only to be called when {@link #isPresent()}. */
    public String text() {
        if (text == null) {
            throw new IllegalStateException("No craving: check isPresent() first");
        }
        return text;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Craving craving && Objects.equals(text, craving.text);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(text);
    }

    /** Deliberately omits the text so that it can never leak through logging (FR-012). */
    @Override
    public String toString() {
        return isPresent() ? "Craving[present]" : "Craving[none]";
    }
}

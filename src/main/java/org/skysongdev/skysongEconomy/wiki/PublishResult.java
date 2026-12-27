package org.skysongdev.skysongEconomy.wiki;

import java.util.Objects;

/**
 * How a publish went, for the log and {@code /skyeco wiki publish}.
 *
 * @param outcome  what happened
 * @param sent     how many files were written
 * @param upToDate how many files already had the right content
 * @param problem  what went wrong when {@link Outcome#FAILED}; empty otherwise
 */
public record PublishResult(Outcome outcome, int sent, int upToDate, String problem) {
    /** What a publish did. */
    public enum Outcome {
        /** At least one file was written. */
        PUBLISHED,
        /** Every file already had the right content: nothing was written. */
        UP_TO_DATE,
        /** There were no prices, so nothing was published rather than wipe the wiki. */
        NO_PRICES,
        /** Listing or writing failed; {@link #problem()} says why. Some files may have been written. */
        FAILED
    }

    public PublishResult {
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(problem, "problem");
    }

    /** @return nothing published, because there are no prices */
    public static PublishResult noPrices() {
        return new PublishResult(Outcome.NO_PRICES, 0, 0, "");
    }

    /** @return {@link Outcome#PUBLISHED} when anything was sent, otherwise {@link Outcome#UP_TO_DATE} */
    public static PublishResult done(int sent, int upToDate) {
        return new PublishResult(sent > 0 ? Outcome.PUBLISHED : Outcome.UP_TO_DATE, sent, upToDate, "");
    }

    /** @return a failed publish, after {@code sent} files were written */
    public static PublishResult failed(int sent, String problem) {
        return new PublishResult(Outcome.FAILED, sent, 0, problem);
    }

    /** @return a one-line summary for the log */
    public String describe() {
        return switch (outcome) {
            case PUBLISHED -> sent + " file(s) sent, " + upToDate + " already up to date";
            case UP_TO_DATE -> "already up to date (" + upToDate + " file(s))";
            case NO_PRICES -> "not published: there are no base values";
            case FAILED -> "failed after " + sent + " file(s) sent: " + problem;
        };
    }
}

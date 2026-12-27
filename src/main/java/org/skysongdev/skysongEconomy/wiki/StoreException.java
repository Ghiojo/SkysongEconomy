package org.skysongdev.skysongEconomy.wiki;

/**
 * A {@link PriceFileStore} call failed. The message says what the other side answered, and never
 * holds the token or the request's headers, so it can be logged and shown to staff.
 */
public final class StoreException extends Exception {
    private static final long serialVersionUID = 1L;

    private final boolean outdated;

    /**
     * @param message  what went wrong, such as {@code GitHub answered 401 (Bad credentials)}
     * @param outdated whether the file changed since it was listed, so listing again may fix it
     */
    public StoreException(String message, boolean outdated) {
        super(message);
        this.outdated = outdated;
    }

    /** @return whether the file changed since it was listed, so listing again may fix it */
    public boolean outdated() {
        return outdated;
    }
}

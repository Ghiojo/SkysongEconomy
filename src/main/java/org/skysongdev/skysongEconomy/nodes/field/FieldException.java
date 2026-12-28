package org.skysongdev.skysongEconomy.nodes.field;

import org.skysongdev.skysongEconomy.messaging.RefusedException;

import java.util.Map;

/**
 * A field action was refused, for example declaring a field in a region that doesn't exist. It
 * carries the {@code messages.yml} key that explains why, and the values for its placeholders.
 */
public final class FieldException extends RefusedException {
    private static final long serialVersionUID = 1L;

    public FieldException(String messageKey, Map<String, String> placeholders) {
        super(messageKey, placeholders);
    }
}

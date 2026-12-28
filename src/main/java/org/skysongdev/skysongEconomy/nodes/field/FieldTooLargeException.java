package org.skysongdev.skysongEconomy.nodes.field;

/** A field's region or floor is larger than the {@link FieldLimits} allow. */
public final class FieldTooLargeException extends RuntimeException {
    private final Kind kind;
    private final long found;
    private final long allowed;

    /** What was too large. */
    public enum Kind {
        /** The region's bounding box holds too many blocks. */
        REGION,
        /** The region has too many usable cells. */
        CELLS
    }

    public FieldTooLargeException(Kind kind, long found, long allowed) {
        super(kind + ": " + found + " is more than " + allowed);
        this.kind = kind;
        this.found = found;
        this.allowed = allowed;
    }

    public Kind kind() {
        return kind;
    }

    /** @return how many there were; for cells, the count when the scan gave up */
    public long found() {
        return found;
    }

    public long allowed() {
        return allowed;
    }
}

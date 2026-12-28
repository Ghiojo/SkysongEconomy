package org.skysongdev.skysongEconomy.nodes.field.animal;

/** One spawned field animal, as the herd rules see it. The server's implementation wraps the entity. */
public interface AnimalBody {
    /** @return whether it is still in the world: not dead, not removed, and its chunk still loaded */
    boolean isAlive();

    /** @return where its feet are, east */
    double x();

    /** @return where its feet are, up */
    double y();

    /** @return where its feet are, south */
    double z();

    /** Puts it there at once, standing still. */
    void moveTo(double x, double y, double z);

    /** Takes it out of the world for good. */
    void remove();
}

package org.skysongdev.skysongEconomy.nodes.field;

import java.util.function.Supplier;

/**
 * A field's region as the {@link FieldScanner} reads it: the region's bounds, the field's base
 * blocks and the blocks {@code nodes/fields/settings.yml} counts as empty, looked up in the world.
 */
final class RegionSpace implements FieldSpace {
    private final Field field;
    private final FieldRegions.Region region;
    private final FieldWorld world;
    private final Supplier<FieldSettings> settings;

    RegionSpace(Field field, FieldRegions.Region region, FieldWorld world, Supplier<FieldSettings> settings) {
        this.field = field;
        this.region = region;
        this.world = world;
        this.settings = settings;
    }

    @Override
    public Corner lowest() {
        return region.lowest();
    }

    @Override
    public Corner highest() {
        return region.highest();
    }

    @Override
    public boolean inRegion(int x, int y, int z) {
        return region.contains(x, y, z);
    }

    @Override
    public boolean isBase(int x, int y, int z) {
        return field.isBase(world.blockAt(field.world(), x, y, z));
    }

    @Override
    public boolean isFree(int x, int y, int z) {
        return settings.get().isEmpty(world.blockAt(field.world(), x, y, z));
    }
}

package org.skysongdev.skysongEconomy.integration.skysongcrafting;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.skysongdev.skysongCrafting.api.CraftRollEvent;
import org.skysongdev.skysongCrafting.api.CraftYieldEvent;
import org.skysongdev.skysongCrafting.api.RecipesReloadEvent;
import org.skysongdev.skysongCrafting.api.ResultFilter;
import org.skysongdev.skysongCrafting.api.SkysongCraftingApi;
import org.skysongdev.skysongCrafting.api.WorkstationInfo;
import org.skysongdev.skysongCrafting.api.YieldSource;
import org.skysongdev.skysongEconomy.business.craftyield.CraftYieldService;
import org.skysongdev.skysongEconomy.business.craftyield.YieldRequest;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Passes a business's craft yield bonuses to SkysongCrafting: on {@link CraftYieldEvent} as yield
 * modifiers and on {@link CraftRollEvent} as roll modifiers, each with SkysongEconomy as its source and
 * the business as its label. Only lookups, so previews of the craft button are safe.
 */
public final class CraftYieldListener implements Listener {
    /** The plugin name SkysongCrafting records as the source of these changes. */
    public static final String SOURCE = "SkysongEconomy";

    private final CraftYieldService yields;
    private final Consumer<String> warnings;

    /**
     * @param yields   which bonuses a craft gets
     * @param warnings told about rule tags SkysongCrafting doesn't know, after its recipes reload
     */
    public CraftYieldListener(CraftYieldService yields, Consumer<String> warnings) {
        this.yields = yields;
        this.warnings = warnings;
    }

    @EventHandler(ignoreCancelled = true)
    public void onYield(CraftYieldEvent event) {
        if (event.isLocked()) {
            // SkysongCrafting would ignore amount changes; leave the craft button plain.
            return;
        }
        craft(event.getWorkstation(), event.getPlayer().getUniqueId(), event.getRecipe().tags())
                .flatMap(yields::yields)
                .ifPresent(bonuses -> bonuses.requests().forEach(request -> {
                    YieldSource source = new YieldSource(SOURCE, yields.label(bonuses.business(), request));
                    ResultFilter filter = request.rule().outputTags().isEmpty()
                            ? ResultFilter.all()
                            : ResultFilter.withOutputTag(request.rule().outputTags());
                    switch (request.effect()) {
                        case YIELD_PERCENT -> event.percent(source, filter, request.value());
                        case YIELD_FLAT -> event.flat(source, filter, request.value());
                        case YIELD_MULTIPLY -> event.multiply(source, filter, request.value());
                        case WEIGHT_FACTOR, ROLLS -> throw new IllegalStateException("Not a yield change: " + request);
                    }
                }));
    }

    @EventHandler
    public void onRoll(CraftRollEvent event) {
        craft(event.getWorkstation(), event.getPlayer().getUniqueId(), event.getRecipe().tags())
                .flatMap(yields::rolls)
                .ifPresent(bonuses -> bonuses.requests().forEach(request -> roll(event,
                        new YieldSource(SOURCE, yields.label(bonuses.business(), request)), request)));
    }

    private static void roll(CraftRollEvent event, YieldSource source, YieldRequest request) {
        switch (request.effect()) {
            case WEIGHT_FACTOR -> event.weight(source, request.rule().outputTags(), request.value());
            case ROLLS -> {
                int rolls = (int) request.value();
                event.rolls(source, rolls, rolls);
            }
            case YIELD_PERCENT, YIELD_FLAT, YIELD_MULTIPLY -> throw new IllegalStateException("Not a roll change: " + request);
        }
    }

    /** SkysongCrafting read its recipes again: their tags may have changed. */
    @EventHandler
    public void onRecipesReload(RecipesReloadEvent event) {
        warnUnknownTags(yields, warnings);
    }

    /** Warns about every rule tag the installed SkysongCrafting doesn't know. */
    public static void warnUnknownTags(CraftYieldService yields, Consumer<String> warnings) {
        yields.unknownTags(SkysongCraftingApi.get().recipeTags().known()).forEach(warnings);
    }

    private static Optional<CraftYieldService.Craft> craft(Optional<WorkstationInfo> workstation, UUID player,
                                                           Set<String> recipeTags) {
        return workstation.map(bench -> new CraftYieldService.Craft(SkysongCraftingBenches.position(bench),
                bench.typeId(), player, recipeTags));
    }
}

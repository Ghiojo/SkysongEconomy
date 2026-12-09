package org.skysongdev.skysongEconomy.business.module;

import org.skysongdev.skysongEconomy.business.Business;
import org.skysongdev.skysongEconomy.business.craftyield.CraftYieldRule;
import org.skysongdev.skysongEconomy.business.module.effect.ModuleEffect;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * The craft yield rules a business gets from its modules: one rule per {@code craft-yield} effect of
 * each module it picked, following the skill it picked the module for. A module picked twice gives
 * its rules twice.
 */
public final class ModuleCraftYields implements Function<Business, List<CraftYieldRule>> {
    private final BusinessModules modules;

    /** @param modules the businesses' module picks */
    public ModuleCraftYields(BusinessModules modules) {
        this.modules = Objects.requireNonNull(modules, "modules");
    }

    /** @return the business's craft yield rules from modules, in pick order; empty when it has none */
    @Override
    public List<CraftYieldRule> apply(Business business) {
        List<CraftYieldRule> rules = new ArrayList<>();
        for (ModulePick pick : modules.of(business)) {
            modules.module(pick.moduleId()).ifPresent(module -> module.effects(ModuleEffect.CraftYield.class)
                    .forEach(effect -> rules.add(effect.rule(module.id(), pick.skill()))));
        }
        return rules;
    }
}

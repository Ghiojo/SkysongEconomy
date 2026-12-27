package org.skysongdev.skysongEconomy.commands.business;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.skysongdev.skysongEconomy.business.Business;
import org.skysongdev.skysongEconomy.business.craftyield.CraftYieldService;
import org.skysongdev.skysongEconomy.business.craftyield.RuleText;
import org.skysongdev.skysongEconomy.business.craftyield.YieldEffect;
import org.skysongdev.skysongEconomy.character.SkillCatalog;
import org.skysongdev.skysongEconomy.messaging.Messenger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.parsed;
import static net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed;

/**
 * Shows staff a business's craft yield bonuses as they stand now: under {@code /skyeco business bench
 * info}, one line per rule with its skill tier and what it gives.
 *
 * @param messenger sends the lines from {@code messages.yml}
 * @param yields    the craft yield bonuses
 * @param skills    skill names
 */
record BenchYieldText(Messenger messenger, CraftYieldService yields, SkillCatalog skills) {

    /** Sends the business's bonuses, or says they are off or that none apply. */
    void send(CommandSender sender, Business business) {
        if (!yields.settings().enabled()) {
            messenger.send(sender, "business.bench.yields.disabled");
            return;
        }
        List<CraftYieldService.RuleNow> rules = yields.now(business);
        if (rules.isEmpty()) {
            messenger.send(sender, "business.bench.yields.none", unparsed("business", business.displayName()));
            return;
        }
        messenger.send(sender, "business.bench.yields.header", unparsed("business", business.displayName()));
        rules.forEach(rule -> messenger.send(sender, rule.values().isEmpty()
                        ? "business.bench.yields.rule-nothing-yet" : "business.bench.yields.rule",
                unparsed("rule", rule.rule().id()),
                parsed("skill", skills.displayName(rule.rule().skill())),
                unparsed("skill-tier", Integer.toString(rule.skillTier())),
                unparsed("tags", RuleText.tags(rule.rule())),
                Placeholder.component("effects", effects(rule)),
                Placeholder.component("crafter", rule.followsCrafter()
                        ? messenger.render("business.bench.yields.follows-crafter") : Component.empty())));
    }

    private Component effects(CraftYieldService.RuleNow rule) {
        List<Component> parts = new ArrayList<>();
        for (Map.Entry<YieldEffect, Double> entry : rule.values().entrySet()) {
            parts.add(messenger.render("business.bench.yields.effect." + entry.getKey().key(),
                    unparsed("value", RuleText.number(entry.getKey(), entry.getValue()))));
        }
        return Component.join(JoinConfiguration.separator(
                messenger.render("business.bench.yields.separator")), parts);
    }
}

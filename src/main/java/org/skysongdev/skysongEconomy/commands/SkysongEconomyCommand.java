package org.skysongdev.skysongEconomy.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.jetbrains.annotations.NotNull;
import org.skysongdev.skysongEconomy.commands.good.GoodCommand;
import org.skysongdev.skysongEconomy.commands.ledger.LedgerCommand;
import org.skysongdev.skysongEconomy.data.database.CachedGoodTypes;
import org.skysongdev.skysongEconomy.items.MaterialIdResolver;
import org.skysongdev.skysongEconomy.messaging.Messenger;
import org.skysongdev.skysongEconomy.prices.PriceDatabase;
import org.skysongdev.skysongEconomy.prices.PriceSettings;

import java.util.List;
import java.util.logging.Logger;

/** The /skyeco command. Bukkit entry point that hands every call to the command tree. */
public final class SkysongEconomyCommand implements TabExecutor {
    /**
     * The main command, as named in {@code plugin.yml}. This is the only place in the code that names it: texts
     * show it through {@code <command>} (see {@link Messenger}) and usage lines only hold what comes after it.
     */
    public static final String NAME = "skyeco";

    private final CommandGroup root;

    public SkysongEconomyCommand(PriceDatabase prices, PriceSettings priceSettings, CachedGoodTypes goodTypes,
                                 MaterialIdResolver materialIds, Messenger messenger, Logger logger) {
        this.root = new CommandGroup(NAME, null, messenger)
                .register(new LedgerCommand(prices, priceSettings, materialIds, messenger, logger))
                .register(new GoodCommand(goodTypes, materialIds, messenger, logger));
    }

    /** Adds a feature's command, such as {@code /skyeco business}, under {@code /skyeco}. */
    public void register(SubCommand feature) {
        root.register(feature);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        root.execute(sender, args);
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        return root.tabComplete(sender, args);
    }
}
